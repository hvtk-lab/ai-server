package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.AdjustRelationMetricsCommand
import io.github.hvtklab.heroai.contract.bridge.command.ShowNotificationCommand
import io.github.hvtklab.heroai.contract.bridge.event.DayTickEvent
import io.github.hvtklab.heroai.contract.bridge.event.HeroSnapshot
import io.github.hvtklab.heroai.contract.bridge.event.HeroStats
import io.github.hvtklab.heroai.contract.common.GameDate
import io.github.hvtklab.heroai.contract.common.HeroPair
import io.github.hvtklab.heroai.contract.common.id.CommandId
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.contract.common.id.ProvinceId
import io.github.hvtklab.heroai.server.domain.memory.MemoryCategory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DailySocialConflictTest {
    @Test
    fun triggersConflictWhenTotalCompatIsNegativeAndReducesFavorAndSocialCompat() {
        // Seed chosen so random.nextInt(100) < 40 triggers conflict reliably
        val clashingSeed = (0..200).first { seed ->
            val r = Random(seed)
            r.nextInt(2) // swapIdx
            r.nextDouble() // roll
            r.nextInt(100) < 40
        }
        var seq = 0
        val processor = DailySocialProcessor(
            random = Random(clashingSeed),
            nextCommandId = { CommandId("cmd-${++seq}") },
        )

        val prov = ProvinceId("prov_xu")
        // Tier 4 vs Tier 1 (-14) + WineClash (-12) + MutualPride (-10) + Jealous (-10) = -46 compat
        val a = HeroSnapshot(
            heroId = HeroId("hero_a"),
            name = "Hero A",
            provinceId = prov,
            stats = HeroStats(valor = 90),
            traits = listOf("LikeWine", "Proud"),
        )
        val b = HeroSnapshot(
            heroId = HeroId("hero_b"),
            name = "Hero B",
            provinceId = prov,
            stats = HeroStats(valor = 40),
            traits = listOf("HateWine", "Proud", "Jealous"),
        )
        val pair = HeroPair.of(a.heroId, b.heroId)
        val existing = mapOf(
            pair to SocialPairState(pair = pair, affinityScore = 50, socialCompat = -9),
        )

        val outcomes = processor.process(
            event = DayTickEvent(GameDate(190, 4, 15), listOf(a, b)),
            existingPairs = existing,
            playerHeroId = a.heroId,
        )

        assertEquals(1, outcomes.size)
        val outcome = outcomes.single()
        assertEquals(SocialInteractionKind.CONFLICT, outcome.kind)
        assertEquals(-15, outcome.favorDelta)
        assertEquals(35, outcome.newAffinityScore)
        assertEquals(-10, outcome.newSocialCompat) // clamped at -10 floor
        assertEquals(MemoryCategory.CONFLICT, outcome.memoryCategory)

        val adj = outcome.commands.filterIsInstance<AdjustRelationMetricsCommand>().single()
        assertEquals(-15, adj.favorDelta)
        val note = outcome.commands.filterIsInstance<ShowNotificationCommand>().single()
        assertEquals("social.conflict.title", note.title.templateKey)
        assertTrue(note.subjectHeroId == b.heroId)
    }
}
