package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.event.HeroSnapshot
import io.github.hvtklab.heroai.contract.common.id.CityId
import io.github.hvtklab.heroai.contract.common.id.FactionId
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.contract.common.id.ProvinceId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CompatibilityCalculatorTest {
    @Test
    fun scoresSharedFactionCityAndTraitsPositively() {
        val liuBei = HeroSnapshot(
            heroId = HeroId("hero_liubei"),
            name = "Liu Bei",
            factionId = FactionId("faction_shu"),
            cityId = CityId("city_xiapi"),
            provinceId = ProvinceId("prov_xu"),
            traits = listOf("Righteous", "Loyal", "Humble"),
        )
        val guanYu = HeroSnapshot(
            heroId = HeroId("hero_guanyu"),
            name = "Guan Yu",
            factionId = FactionId("faction_shu"),
            cityId = CityId("city_xiapi"),
            provinceId = ProvinceId("prov_xu"),
            traits = listOf("righteous", "loyal", "brave"),
        )

        // +20 faction + 15 city + 24 (2 shared traits) = 59
        assertEquals(59, CompatibilityCalculator.score(liuBei, guanYu))
    }

    @Test
    fun scoresProvinceWithoutCityAndCapsSharedAndOpposingTraits() {
        val heroA = HeroSnapshot(
            heroId = HeroId("hero_a"),
            name = "Hero A",
            provinceId = ProvinceId("prov_ji"),
            traits = listOf("Righteous", "Loyal", "Brave", "Humble", "Generous"),
        )
        val heroB = HeroSnapshot(
            heroId = HeroId("hero_b"),
            name = "Hero B",
            provinceId = ProvinceId("prov_ji"),
            traits = listOf("ruthless", "treacherous", "cowardly", "arrogant"),
        )

        // +8 province - 45 capped opposing traits (4 pairs * 15 = 60 -> 45) = -37
        assertEquals(-37, CompatibilityCalculator.score(heroA, heroB))
    }

    @Test
    fun socialPairKeyOrdersHeroesCanonically() {
        val key1 = SocialPairKey.of(HeroId("hero_zhao"), HeroId("hero_cao"))
        val key2 = SocialPairKey.of(HeroId("hero_cao"), HeroId("hero_zhao"))

        assertEquals(key1, key2)
        assertTrue(key1.heroA.value < key1.heroB.value)
    }
}
