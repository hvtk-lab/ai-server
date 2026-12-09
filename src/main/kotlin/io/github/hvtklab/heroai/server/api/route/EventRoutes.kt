package io.github.hvtklab.heroai.server.api.route

import io.github.hvtklab.heroai.contract.bridge.event.EventBatchRequest
import io.github.hvtklab.heroai.server.service.EventIngestionResult
import io.github.hvtklab.heroai.server.service.EventIngestionService
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable

@Serializable
data class EventBatchAckDto(
    val accepted: Boolean,
    val processedEvents: Int,
    val queuedCommands: Int,
)

fun Route.eventRoutes(eventIngestionService: EventIngestionService) {
    post("/api/v1/events/batch") {
        val request = call.receive<EventBatchRequest>()
        when (val result = eventIngestionService.ingest(request)) {
            is EventIngestionResult.Accepted -> call.respond(
                HttpStatusCode.Accepted,
                EventBatchAckDto(
                    accepted = true,
                    processedEvents = result.processedEvents,
                    queuedCommands = result.queuedCommands,
                ),
            )

            EventIngestionResult.UnknownCampaign -> call.respond(
                HttpStatusCode.NotFound,
                mapOf("error" to "unknown_campaign"),
            )
        }
    }
}
