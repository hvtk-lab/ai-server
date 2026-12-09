package io.github.hvtklab.heroai.server.domain.campaign

import io.github.hvtklab.heroai.contract.common.CampaignRef
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.contract.common.id.ScenarioId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class CampaignKeyHasherTest {
    @Test
    fun producesDeterministicHashForSameCampaign() {
        val ref = CampaignRef(
            playerId = HeroId("hero_caocao"),
            scenarioId = ScenarioId("scenario_190"),
            playerName = "Cao Cao",
            birthYear = 155,
        )

        assertEquals(CampaignKeyHasher.hash(ref), CampaignKeyHasher.hash(ref))
        assertEquals(64, CampaignKeyHasher.hash(ref).value.length)
    }

    @Test
    fun separatesSameHeroAcrossDifferentScenarios() {
        val campaign184 = CampaignRef(HeroId("hero_caocao"), ScenarioId("scenario_184"), "Cao Cao", 155)
        val campaign200 = CampaignRef(HeroId("hero_caocao"), ScenarioId("scenario_200"), "Cao Cao", 155)

        assertNotEquals(CampaignKeyHasher.hash(campaign184), CampaignKeyHasher.hash(campaign200))
    }

    @Test
    fun separatesCustomHeroesSharingIdAndScenarioByNameBirthYearAndBranch() {
        val customA = CampaignRef(HeroId("custom_0"), ScenarioId("scenario_190"), "Alpha", 168)
        val customB = CampaignRef(HeroId("custom_0"), ScenarioId("scenario_190"), "Beta", 168)
        val customBranch = CampaignRef(HeroId("custom_0"), ScenarioId("scenario_190"), "Alpha", 168, branchId = "run-2")

        assertNotEquals(CampaignKeyHasher.hash(customA), CampaignKeyHasher.hash(customB))
        assertNotEquals(CampaignKeyHasher.hash(customA), CampaignKeyHasher.hash(customBranch))
    }
}
