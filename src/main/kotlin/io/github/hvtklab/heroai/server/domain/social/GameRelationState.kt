package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.common.HeroRelationType

data class GameRelationState(
    val estimatedPoints: Int = 0,
    val relationType: HeroRelationType = HeroRelationType.STRANGER,
) {
    val origin: MetricOrigin
        get() = MetricOrigin.GAME_NATIVE
}
