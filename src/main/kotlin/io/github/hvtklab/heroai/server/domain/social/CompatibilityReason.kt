package io.github.hvtklab.heroai.server.domain.social

data class CompatibilityReason(
    val code: CompatibilityReasonCode,
    val delta: Int,
    val detail: String? = null,
)
