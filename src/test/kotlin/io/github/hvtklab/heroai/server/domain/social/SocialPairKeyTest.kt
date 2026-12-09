package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.common.id.HeroId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SocialPairKeyTest {
    @Test
    fun ordersHeroIdsCanonicallyRegardlessOfArgumentOrder() {
        val key1 = SocialPairKey.of(HeroId("hero_zhao"), HeroId("hero_cao"))
        val key2 = SocialPairKey.of(HeroId("hero_cao"), HeroId("hero_zhao"))

        assertEquals(key1, key2)
        assertTrue(key1.heroA.value < key1.heroB.value)
    }

    @Test
    fun rejectsSelfPairing() {
        assertFailsWith<IllegalArgumentException> {
            SocialPairKey.of(HeroId("hero_caocao"), HeroId("hero_caocao"))
        }
    }
}
