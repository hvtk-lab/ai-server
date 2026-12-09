package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.AdjustRelationMetricsCommand
import io.github.hvtklab.heroai.contract.bridge.command.ShowNotificationCommand
import io.github.hvtklab.heroai.contract.bridge.event.DayTickEvent
import io.github.hvtklab.heroai.contract.bridge.event.HeroSnapshot
import io.github.hvtklab.heroai.contract.bridge.event.HeroStats
import io.github.hvtklab.heroai.contract.common.GameDate
import io.github.hvtklab.heroai.contract.common.HeroPair
import io.github.hvtklab.heroai.contract.common.HeroRelationType
import io.github.hvtklab.heroai.contract.common.id.CommandId
import io.github.hvtklab.heroai.contract.common.id.FactionId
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
        val clashingSeed = (0..200).first { seed ->
            val r = Random(seed)
            r.nextInt(2) // swapIdx
            r.nextDouble() // fog of war
            r.nextDouble() // weighted roll
            r.nextInt(100) < 50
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
            pair to SocialPairState(
                pair = pair,
                gameRelation = GameRelationState(estimatedPoints = 50),
                modCompat = ModCompatibilityState(socialCompat = -9),
            ),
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
        assertEquals(-15, adj.deltas.favor)
        val note = outcome.commands.filterIsInstance<ShowNotificationCommand>().single()
        assertEquals("social.conflict.title", note.title.templateKey)
        assertTrue(note.subjectHeroId == b.heroId)
    }

    @Test
    fun enforcesFivePercentFloorAndCombinesCompatRelationAndTraits() {
        val processor = DailySocialProcessor(random = Random(1))
        val pair = HeroPair.of(HeroId("hero_a"), HeroId("hero_b"))

        val calmA = HeroSnapshot(heroId = HeroId("hero_a"), name = "A", traits = listOf("Calm"))
        val calmB = HeroSnapshot(heroId = HeroId("hero_b"), name = "B", traits = listOf("Humble"))
        val swornState = SocialPairState(
            pair = pair,
            gameRelation = GameRelationState(estimatedPoints = 1500, relationType = HeroRelationType.SWORN_SIBLING),
        )

        // Base 5% + sworn (-3%) + calm (-2%) + humble (-2%) = -2% -> clamped to 5% floor!
        assertEquals(
            5,
            processor.computeArgueChance(calmA, calmB, swornState, totalCompat = 40),
        )

        val proudA = HeroSnapshot(heroId = HeroId("hero_a"), name = "A", traits = listOf("Proud"))
        val hotB = HeroSnapshot(heroId = HeroId("hero_b"), name = "B", traits = listOf("HotTempered"))
        val neutralState = SocialPairState(pair = pair)

        // Base 8% (totalCompat=15) + stranger (0%) + proud (+4%) + hotTempered (+4%) = 16%
        assertEquals(
            16,
            processor.computeArgueChance(proudA, hotB, neutralState, totalCompat = 15),
        )

        // Rival (+15%) + proud (+4%) + hotTempered (+4%) + low compat (-10 -> base 26%) = 49%
        val rivalState = SocialPairState(
            pair = pair,
            gameRelation = GameRelationState(relationType = HeroRelationType.RIVAL),
        )
        assertEquals(
            49,
            processor.computeArgueChance(proudA, hotB, rivalState, totalCompat = -10),
        )

        // Rival (+15%) + very low compat (-20 -> base 46%) -> clamped at 50% cap
        assertEquals(
            50,
            processor.computeArgueChance(proudA, hotB, rivalState, totalCompat = -20),
        )
    }

    @Test
    fun simulationConfirmsBestCompatibleSwornPairStillArguesAroundFivePercent() {
        val processor = DailySocialProcessor(random = Random(2026))
        val prov = ProvinceId("prov_xu")
        val faction = FactionId("shu")

        val a = HeroSnapshot(
            heroId = HeroId("hero_liubei"),
            name = "Liu Bei",
            factionId = faction,
            provinceId = prov,
            stats = HeroStats(leadership = 85, charm = 95),
            traits = listOf("Calm", "LikeWine"),
        )
        val b = HeroSnapshot(
            heroId = HeroId("hero_guanyu"),
            name = "Guan Yu",
            factionId = faction,
            provinceId = prov,
            stats = HeroStats(valor = 97),
            traits = listOf("Humble", "LikeWine"),
        )
        val pair = HeroPair.of(a.heroId, b.heroId)
        val existing = mapOf(
            pair to SocialPairState(
                pair = pair,
                gameRelation = GameRelationState(
                    estimatedPoints = 1500,
                    relationType = HeroRelationType.SWORN_SIBLING,
                ),
                modCompat = ModCompatibilityState(battleCompat = 15, socialCompat = 6),
            ),
        )

        val trials = 1_000
        var conflicts = 0
        repeat(trials) { idx ->
            val outcome = processor.process(
                event = DayTickEvent(GameDate(190, 1, (idx % 30) + 1), listOf(a, b)),
                existingPairs = existing,
            ).single()
            if (outcome.kind == SocialInteractionKind.CONFLICT) conflicts++
        }

        // Expected ~50 conflicts out of 1000 (5% floor); allow statistical band [25, 80]
        assertTrue(conflicts in 25..80, "Expected ~5% conflicts (25..80/1000), got $conflicts")
    }
}
