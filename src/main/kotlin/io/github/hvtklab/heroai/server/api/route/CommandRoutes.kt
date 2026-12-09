package io.github.hvtklab.heroai.server.api.route

import io.github.hvtklab.heroai.contract.common.id.CampaignKey
import io.github.hvtklab.heroai.server.service.CommandQueueService
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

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

        val batch = commandQueueService.drain(CampaignKey(campaignKey))
        call.respond(HttpStatusCode.OK, batch)
    }
}
