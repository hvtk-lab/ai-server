package io.github.hvtklab.heroai.server.api.route

import io.github.hvtklab.heroai.server.service.SessionService
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

fun Route.statusRoutes(sessionService: SessionService) {
    get("/api/v1/status") {
        call.respond(sessionService.getServerStatus())
    }
}
