package io.github.hvtklab.heroai.server.domain.social

data class ModCompatibilityState(
    val battleCompat: Int = 0,
    val socialCompat: Int = 0,
) {
    val origin: MetricOrigin
        get() = MetricOrigin.MOD_OWNED

    val totalDynamic: Int
        get() = battleCompat + socialCompat
}
