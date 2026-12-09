package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.AdjustRelationMetricsCommand
import io.github.hvtklab.heroai.contract.bridge.command.ShowNotificationCommand
import io.github.hvtklab.heroai.contract.bridge.event.DayTickEvent
import io.github.hvtklab.heroai.contract.bridge.event.HeroSnapshot
import io.github.hvtklab.heroai.contract.bridge.event.HeroStats
import io.github.hvtklab.heroai.contract.common.GameDate
import io.github.hvtklab.heroai.contract.common.HeroPair
import io.github.hvtklab.heroai.contract.common.HeroRelationType
import io.github.hvtklab.heroai.contract.common.id.FactionId
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.contract.common.id.ProvinceId
import io.github.hvtklab.heroai.server.domain.memory.MemoryCategory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DailySocialHarmonyTest {
    @Test
    fun increasesAffinityAndSocialCompatOnCompatiblePairAndCapsFriendAt1400() {
        val processor = DailySocialProcessor(random = Random(42))
        val prov = ProvinceId("prov_xu")
        val faction = FactionId("shu")

        val a = HeroSnapshot(
            heroId = HeroId("hero_a"),
            name = "Hero A",
            factionId = faction,
            provinceId = prov,
            stats = HeroStats(valor = 90),
            traits = listOf("LikeWine"),
        )
        val b = HeroSnapshot(
            heroId = HeroId("hero_b"),
            name = "Hero B",
            factionId = faction,
            provinceId = prov,
            stats = HeroStats(valor = 90),
            traits = listOf("LikeWine"),
        )
        val pair = HeroPair.of(a.heroId, b.heroId)
        val existing = mapOf(
            pair to SocialPairState(
                pair = pair,
                affinityScore = 1390,
                socialCompat = 5,
                relationType = HeroRelationType.CLOSE_FRIEND,
            ),
        )

        val outcomes = processor.process(
            event = DayTickEvent(GameDate(190, 5, 8), listOf(a, b)),
            existingPairs = existing,
            playerHeroId = null,
        )

        assertEquals(1, outcomes.size)
        val outcome = outcomes.single()
        assertEquals(SocialInteractionKind.HARMONY, outcome.kind)
        assertTrue(outcome.favorDelta >= 6)
        assertEquals(1400, outcome.newAffinityScore)
        assertEquals(6, outcome.newSocialCompat) // capped at 6
        assertEquals(MemoryCategory.SOCIAL, outcome.memoryCategory)
        assertTrue(outcome.commands.none { it is ShowNotificationCommand })
        assertEquals(1, outcome.commands.filterIsInstance<AdjustRelationMetricsCommand>().size)
    }

    @Test
    fun allowsCourtingLoverAbove1400UpTo1800() {
        val processor = DailySocialProcessor(random = Random(42))
        val prov = ProvinceId("prov_xu")
        val a = HeroSnapshot(heroId = HeroId("hero_a"), name = "A", provinceId = prov)
        val b = HeroSnapshot(heroId = HeroId("hero_b"), name = "B", provinceId = prov)
        val pair = HeroPair.of(a.heroId, b.heroId)
        val existing = mapOf(
            pair to SocialPairState(
                pair = pair,
                affinityScore = 1790,
                relationType = HeroRelationType.LOVER,
            ),
        )

        val outcomes = processor.process(
            event = DayTickEvent(GameDate(190, 5, 8), listOf(a, b)),
            existingPairs = existing,
        )

        assertEquals(1800, outcomes.single().newAffinityScore)
    }
}
