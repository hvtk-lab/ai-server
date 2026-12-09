package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.AdjustRelationMetricsCommand
import io.github.hvtklab.heroai.contract.common.HeroPair
import io.github.hvtklab.heroai.contract.common.HeroRelationType
import io.github.hvtklab.heroai.contract.common.RelationMetrics
import io.github.hvtklab.heroai.contract.common.id.HeroId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MonthlyDecayProcessorTest {
    @Test
    fun decaysInactiveFriendsAndLoversAfter360Days() {
        val processor = MonthlyDecayProcessor()
        val friendPair = HeroPair.of(HeroId("a"), HeroId("b"))
        val loverPair = HeroPair.of(HeroId("a"), HeroId("c"))
        val recentPair = HeroPair.of(HeroId("a"), HeroId("d"))

        val outcomes = processor.process(
            currentGameDay = 1_000,
            relationships = listOf(
                Relationship(
                    pair = friendPair,
                    type = HeroRelationType.CLOSE_FRIEND,
                    metrics = RelationMetrics(favor = 1_200), // 1200 * 0.05 / 12 = 5
                    lastInteractionDay = 600,
                ),
                Relationship(
                    pair = loverPair,
                    type = HeroRelationType.LOVER,
                    metrics = RelationMetrics(favor = 100), // min 3
                    lastInteractionDay = 600,
                ),
                Relationship(
                    pair = recentPair,
                    type = HeroRelationType.FRIEND,
                    metrics = RelationMetrics(favor = 500),
                    lastInteractionDay = 700, // 300 days <= 360 -> no decay
                ),
            ),
        )

        assertEquals(2, outcomes.size)
        val friendDecay = outcomes[0]
        assertEquals(friendPair, friendDecay.updated.pair)
        assertEquals(1_195, friendDecay.updated.metrics.total)
        assertEquals(-5, (friendDecay.command as AdjustRelationMetricsCommand).delta.favor)

        val loverDecay = outcomes[1]
        assertEquals(loverPair, loverDecay.updated.pair)
        assertEquals(97, loverDecay.updated.metrics.total)
        assertEquals(-3, (loverDecay.command as AdjustRelationMetricsCommand).delta.favor)
    }

    @Test
    fun exemptsSwornSiblingsSpousesAndBloodRelatives() {
        val processor = MonthlyDecayProcessor()
        val protectedTypes = listOf(
            HeroRelationType.SWORN_SIBLING,
            HeroRelationType.SPOUSE,
            HeroRelationType.PARENT,
            HeroRelationType.CHILD,
            HeroRelationType.SIBLING,
        )
        val relationships = protectedTypes.mapIndexed { idx, rel ->
            Relationship(
                pair = HeroPair.of(HeroId("a"), HeroId("p_$idx")),
                type = rel,
                metrics = RelationMetrics(favor = 1_200),
                lastInteractionDay = 100,
            )
        }

        val outcomes = processor.process(currentGameDay = 1_000, relationships = relationships)
        assertTrue(outcomes.isEmpty())
    }
}
