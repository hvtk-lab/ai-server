package io.github.hvtklab.heroai.server.domain.social

data class PairCompatibility(
    val base: CompatibilityEvaluation,
    val dynamic: ModCompatibilityState,
) {
    val origin: MetricOrigin
        get() = MetricOrigin.MOD_OWNED

    val total: Int
        get() = base.score + dynamic.totalDynamic
}
