package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.AdjustRelationMetricsCommand
import io.github.hvtklab.heroai.contract.common.HeroPair
import io.github.hvtklab.heroai.contract.common.HeroRelationType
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
            pairs = listOf(
                SocialPairState(
                    pair = friendPair,
                    gameRelation = GameRelationState(
                        estimatedPoints = 1_200, // 1200 * 0.05 / 12 = 5
                        relationType = HeroRelationType.CLOSE_FRIEND,
                    ),
                    lastInteractionDay = 600,
                ),
                SocialPairState(
                    pair = loverPair,
                    gameRelation = GameRelationState(
                        estimatedPoints = 100, // min 3
                        relationType = HeroRelationType.LOVER,
                    ),
                    lastInteractionDay = 600,
                ),
                SocialPairState(
                    pair = recentPair,
                    gameRelation = GameRelationState(
                        estimatedPoints = 500,
                        relationType = HeroRelationType.FRIEND,
                    ),
                    lastInteractionDay = 700, // 300 days <= 360 -> no decay
                ),
            ),
        )

        assertEquals(2, outcomes.size)
        val friendDecay = outcomes[0]
        assertEquals(friendPair, friendDecay.pair)
        assertEquals(1_195, friendDecay.newAffinityScore)
        assertEquals(-5, (friendDecay.command as AdjustRelationMetricsCommand).deltas.favor)

        val loverDecay = outcomes[1]
        assertEquals(loverPair, loverDecay.pair)
        assertEquals(97, loverDecay.newAffinityScore)
        assertEquals(-3, (loverDecay.command as AdjustRelationMetricsCommand).deltas.favor)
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
        val pairs = protectedTypes.mapIndexed { idx, rel ->
            SocialPairState(
                pair = HeroPair.of(HeroId("a"), HeroId("p_$idx")),
                gameRelation = GameRelationState(
                    estimatedPoints = 1_200,
                    relationType = rel,
                ),
                lastInteractionDay = 100,
            )
        }

        val outcomes = processor.process(currentGameDay = 1_000, pairs = pairs)
        assertTrue(outcomes.isEmpty())
    }
}
