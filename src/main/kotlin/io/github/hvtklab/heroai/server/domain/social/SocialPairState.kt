package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.common.HeroPair
import io.github.hvtklab.heroai.contract.common.HeroRelationType

data class SocialPairState(
    val pair: HeroPair,
    val affinityScore: Int = 0,
    val battleCompat: Int = 0,
    val socialCompat: Int = 0,
    val relationType: HeroRelationType = HeroRelationType.STRANGER,
    val lastInteractionDay: Int = 0,
) {
    fun totalDynamicCompat(): Int = battleCompat + socialCompat
}
