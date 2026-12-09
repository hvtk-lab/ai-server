package io.github.hvtklab.heroai.server

import io.github.hvtklab.heroai.contract.ContractJson
import io.github.hvtklab.heroai.contract.bridge.session.SessionSyncRequest
import io.github.hvtklab.heroai.server.campaign.SessionService
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing

fun Application.heroAiModule(sessionService: SessionService) {
    install(ContentNegotiation) {
        json(ContractJson)
    }

    routing {
        get("/health") {
            call.respond(mapOf("status" to "ok"))
        }

        post("/api/v1/session/sync") {
            val request = call.receive<SessionSyncRequest>()
            call.respond(sessionService.syncSession(request))
        }

        get("/api/v1/status") {
            call.respond(sessionService.getServerStatus())
        }
    }
}
