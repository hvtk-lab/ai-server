package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.event.HeroSnapshot
import io.github.hvtklab.heroai.contract.bridge.event.HeroStats
import io.github.hvtklab.heroai.contract.common.id.FactionId
import io.github.hvtklab.heroai.contract.common.id.HeroId
import kotlin.test.Test
import kotlin.test.assertEquals

class CompatibilityFactionAndClampTest {
    @Test
    fun addsSameFactionBonusAndRespectsCustomWeightsAndClamp() {
        val a = HeroSnapshot(
            heroId = HeroId("a"),
            name = "A",
            factionId = FactionId("shu"),
            stats = HeroStats(force = 90),
            traits = listOf("LikeWine", "LikeBook", "LikeHorse"),
        )
        val b = HeroSnapshot(
            heroId = HeroId("b"),
            name = "B",
            factionId = FactionId("shu"),
            stats = HeroStats(force = 90),
            traits = listOf("likewine", "likebook", "likehorse"),
        )

        // Default weights: +12 same track + 18 hobbies + 10 faction = 40
        val defaultEval = CompatibilityCalculator.evaluate(a, b)
        assertEquals(40, defaultEval.score)
        assertEquals(
            CompatibilityReasonCode.SAME_FACTION,
            defaultEval.reasons.last().code,
        )

        // Clamped custom weights
        val clamped = CompatibilityCalculator.evaluate(
            heroA = a,
            heroB = b,
            weights = CompatibilityWeights(sameFactionBonus = 200, maxScore = 50),
        )
        assertEquals(50, clamped.score)
    }
}
