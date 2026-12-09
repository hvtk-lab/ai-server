package io.github.hvtklab.heroai.server.domain.social

data class DynamicCompatibility(
    val battle: Int = 0,
    val social: Int = 0,
) {
    val total: Int
        get() = battle + social
}
