package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.common.HeroPair
import io.github.hvtklab.heroai.contract.common.HeroRelationType

data class SocialPairState(
    val pair: HeroPair,
    val gameRelation: GameRelationState = GameRelationState(),
    val modCompat: ModCompatibilityState = ModCompatibilityState(),
    val lastInteractionDay: Int = 0,
) {
    val affinityScore: Int
        get() = gameRelation.estimatedPoints

    val relationType: HeroRelationType
        get() = gameRelation.relationType

    fun totalDynamicCompat(): Int = modCompat.totalDynamic
}
