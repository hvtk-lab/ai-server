package io.github.hvtklab.heroai.server.api.route

import io.github.hvtklab.heroai.contract.bridge.command.BridgeCommandAckRequest
import io.github.hvtklab.heroai.contract.common.id.CampaignKey
import io.github.hvtklab.heroai.server.service.CommandQueueService
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

fun Route.commandRoutes(commandQueueService: CommandQueueService) {
    get("/api/v1/commands") {
        val campaignKey = call.request.queryParameters["campaignKey"]?.trim()
        if (campaignKey.isNullOrEmpty()) {
            call.respond(
                HttpStatusCode.BadRequest,
                mapOf("error" to "missing_campaign_key"),
            )
            return@get
        }

        val batch = commandQueueService.poll(CampaignKey(campaignKey))
        call.respond(HttpStatusCode.OK, batch)
    }

    post("/api/v1/commands/ack") {
        val request = call.receive<BridgeCommandAckRequest>()
        val ackedCount = commandQueueService.ack(request)
        call.respond(HttpStatusCode.OK, mapOf("acked" to ackedCount))
    }
}
