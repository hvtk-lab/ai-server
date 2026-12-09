package io.github.hvtklab.heroai.server.service

sealed interface EventIngestionResult {
    data class Accepted(
        val processedEvents: Int,
        val queuedCommands: Int,
    ) : EventIngestionResult

    data object UnknownCampaign : EventIngestionResult
}
