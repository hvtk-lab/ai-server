package io.github.hvtklab.heroai.server.api.route

import io.github.hvtklab.heroai.contract.ContractJson
import io.github.hvtklab.heroai.contract.bridge.session.SessionSyncRequest
import io.github.hvtklab.heroai.contract.bridge.session.SessionSyncResponse
import io.github.hvtklab.heroai.contract.common.CampaignRef
import io.github.hvtklab.heroai.contract.common.GameDate
import io.github.hvtklab.heroai.contract.common.HeroRef
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.contract.common.id.ScenarioId
import io.github.hvtklab.heroai.contract.dashboard.ServerStatusDto
import io.github.hvtklab.heroai.server.api.config.heroAiModule
import io.github.hvtklab.heroai.server.infra.database.RoomTransactionRunner
import io.github.hvtklab.heroai.server.infra.database.openHeroAiDatabase
import io.github.hvtklab.heroai.server.service.SessionService
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ServerRoutesTest {
    @Test
    fun healthSyncAndStatusEndpointsWorkEndToEnd() = testApplication {
        val tempDir = Files.createTempDirectory("hero-ai-routes-test").toFile()
        val db = openHeroAiDatabase(File(tempDir, "memory.db").absolutePath)

        try {
            val service = SessionService(db.campaignDao(), db.memoryDao(), RoomTransactionRunner(db))
            application {
                heroAiModule(service)
            }

            val healthResponse = client.get("/health")
            assertEquals(HttpStatusCode.OK, healthResponse.status)
            assertTrue(healthResponse.bodyAsText().contains("ok"))

            val syncReq = SessionSyncRequest(
                campaign = CampaignRef(HeroId("hero_caocao"), ScenarioId("scenario_190"), "Cao Cao", 155),
                currentDate = GameDate(190, 3, 15),
                playerHero = HeroRef(HeroId("hero_caocao"), "Cao Cao"),
            )
            val syncResponse = client.post("/api/v1/session/sync") {
                contentType(ContentType.Application.Json)
                setBody(ContractJson.encodeToString(syncReq))
            }
            assertEquals(HttpStatusCode.OK, syncResponse.status)
            val syncDto = ContractJson.decodeFromString<SessionSyncResponse>(syncResponse.bodyAsText())
            assertNotNull(syncDto.campaignKey.value)

            val statusResponse = client.get("/api/v1/status")
            assertEquals(HttpStatusCode.OK, statusResponse.status)
            val statusDto = ContractJson.decodeFromString<ServerStatusDto>(statusResponse.bodyAsText())
            assertTrue(statusDto.online)
            assertEquals(syncDto.campaignKey, statusDto.activeCampaignKey)
            assertEquals("Cao Cao", statusDto.activeCampaign?.playerName)
            assertEquals(GameDate(190, 3, 15), statusDto.lastGameDate)
        } finally {
            db.close()
            tempDir.deleteRecursively()
        }
    }
}
