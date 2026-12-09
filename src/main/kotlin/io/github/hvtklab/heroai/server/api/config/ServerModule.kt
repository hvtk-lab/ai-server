package io.github.hvtklab.heroai.server.api.config

import io.github.hvtklab.heroai.contract.ContractJson
import io.github.hvtklab.heroai.server.api.route.healthRoutes
import io.github.hvtklab.heroai.server.api.route.sessionRoutes
import io.github.hvtklab.heroai.server.api.route.statusRoutes
import io.github.hvtklab.heroai.server.service.SessionService
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing

fun Application.heroAiModule(sessionService: SessionService) {
    install(ContentNegotiation) {
        json(ContractJson)
    }

    routing {
        healthRoutes()
        sessionRoutes(sessionService)
        statusRoutes(sessionService)
    }
}
