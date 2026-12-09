package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.common.id.HeroId

data class SocialPairKey(
    val heroA: HeroId,
    val heroB: HeroId,
) {
    init {
        require(heroA != heroB) { "A hero cannot form a social pair with themselves" }
    }

    companion object {
        fun of(first: HeroId, second: HeroId): SocialPairKey =
            if (first.value <= second.value) {
                SocialPairKey(heroA = first, heroB = second)
            } else {
                SocialPairKey(heroA = second, heroB = first)
            }
    }
}
