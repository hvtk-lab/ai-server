package io.github.hvtklab.heroai.server.service

import io.github.hvtklab.heroai.contract.bridge.command.AdjustRelationMetricsCommand
import io.github.hvtklab.heroai.contract.bridge.command.BridgeCommandAckRequest
import io.github.hvtklab.heroai.contract.bridge.command.ShowNotificationCommand
import io.github.hvtklab.heroai.contract.bridge.event.BattleEndedEvent
import io.github.hvtklab.heroai.contract.bridge.event.BridgeEventBatchRequest
import io.github.hvtklab.heroai.contract.bridge.session.SessionSyncRequest
import io.github.hvtklab.heroai.contract.common.CampaignRef
import io.github.hvtklab.heroai.contract.common.GameDate
import io.github.hvtklab.heroai.contract.common.HeroRef
import io.github.hvtklab.heroai.contract.common.id.CityId
import io.github.hvtklab.heroai.contract.common.id.CommandId
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.contract.common.id.ScenarioId
import io.github.hvtklab.heroai.server.domain.social.BattleBondProcessor
import io.github.hvtklab.heroai.server.infra.database.RoomTransactionRunner
import io.github.hvtklab.heroai.server.infra.database.openHeroAiDatabase
import java.io.File
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class EventToCommandFlowTest {
    @Test
    fun ingestsBattleUpdatesDynamicCompatWithCapPollsAcksAndSoftRewinds() = runTest {
        val tempDir = Files.createTempDirectory("hero-ai-flow-test").toFile()
        val db = openHeroAiDatabase(File(tempDir, "memory.db").absolutePath)

        try {
            val tx = RoomTransactionRunner(db)
            val sessionService = SessionService(
                campaignDao = db.campaignDao(),
                memoryDao = db.memoryDao(),
                socialPairDao = db.socialPairDao(),
                pendingCommandDao = db.pendingCommandDao(),
                transactionRunner = tx,
            )
            var cmdSeq = 0
            val eventService = EventIngestionService(
                campaignDao = db.campaignDao(),
                memoryDao = db.memoryDao(),
                socialPairDao = db.socialPairDao(),
                pendingCommandDao = db.pendingCommandDao(),
                battleBondProcessor = BattleBondProcessor(
                    random = Random(99),
                    nextCommandId = { CommandId("cmd-${++cmdSeq}") },
                ),
                transactionRunner = tx,
            )
            val commandQueueService = CommandQueueService(
                pendingCommandDao = db.pendingCommandDao(),
                transactionRunner = tx,
            )

            val campaignRef = CampaignRef(
                playerId = HeroId("hero_caocao"),
                scenarioId = ScenarioId("scenario_190"),
                playerName = "Cao Cao",
                birthYear = 155,
            )
            val sync1 = sessionService.syncSession(
                SessionSyncRequest(
                    campaign = campaignRef,
                    currentDate = GameDate(190, 5, 1),
                    playerHero = HeroRef(HeroId("hero_caocao"), "Cao Cao"),
                ),
            )

            // 6 consecutive wins with the same pair -> dynamicCompat capped at +15 (6 * 3 = 18 -> 15)
            repeat(6) { idx ->
                val result = eventService.ingest(
                    BridgeEventBatchRequest(
                        campaignKey = sync1.campaignKey,
                        events = listOf(
                            BattleEndedEvent(
                                date = GameDate(190, 5, idx + 1),
                                cityId = CityId("city_guandu"),
                                cityName = "Guandu",
                                won = true,
                                participantIds = listOf(HeroId("hero_caocao"), HeroId("hero_xiahou")),
                            ),
                        ),
                    ),
                )
                assertEquals(EventIngestionResult.Accepted(processedEvents = 1, queuedCommands = 2), result)
            }

            // Verify memory & FTS5
            val ftsMatches = db.memoryDao().searchActiveFts(sync1.campaignKey.value, "Guandu")
            assertEquals(6, ftsMatches.size)

            // Verify social pair updated with capped dynamicCompat = 15
            val pairs = db.socialPairDao().findActiveByCampaign(sync1.campaignKey.value)
            assertEquals(1, pairs.size)
            assertTrue(pairs.single().affinityScore > 0)
            assertEquals(15, pairs.single().dynamicCompat)

            // Poll returns 12 commands; ack removes them; second poll is empty
            val batch1 = commandQueueService.poll(sync1.campaignKey)
            assertEquals(12, batch1.commands.size)
            assertIs<AdjustRelationMetricsCommand>(batch1.commands[0])
            assertIs<ShowNotificationCommand>(batch1.commands[1])

            val acked = commandQueueService.ack(
                BridgeCommandAckRequest(
                    campaignKey = sync1.campaignKey,
                    commandIds = batch1.commands.map { it.commandId },
                ),
            )
            assertEquals(12, acked)
            assertTrue(commandQueueService.poll(sync1.campaignKey).commands.isEmpty())

            // Advance to future date and ingest another battle without acking yet
            sessionService.syncSession(
                SessionSyncRequest(
                    campaign = campaignRef,
                    currentDate = GameDate(190, 8, 10),
                    playerHero = HeroRef(HeroId("hero_caocao"), "Cao Cao"),
                ),
            )
            eventService.ingest(
                BridgeEventBatchRequest(
                    campaignKey = sync1.campaignKey,
                    events = listOf(
                        BattleEndedEvent(
                            date = GameDate(190, 8, 10),
                            cityId = CityId("city_chibi"),
                            cityName = "Chibi",
                            won = false,
                            participantIds = listOf(HeroId("hero_caocao"), HeroId("hero_xunyu")),
                        ),
                    ),
                ),
            )

            // Rewind before month 8 -> Chibi memory, social pair, and pending commands are soft-reverted
            val rewind = sessionService.syncSession(
                SessionSyncRequest(
                    campaign = campaignRef,
                    currentDate = GameDate(190, 6, 1),
                    playerHero = HeroRef(HeroId("hero_caocao"), "Cao Cao"),
                ),
            )
            assertEquals(GameDate(190, 8, 10).gameDay, rewind.rewoundFromDay)
            assertTrue(commandQueueService.poll(sync1.campaignKey).commands.isEmpty())
            assertEquals(1, db.socialPairDao().findActiveByCampaign(sync1.campaignKey.value).size)
            assertEquals(6L, db.memoryDao().countActiveByCampaign(sync1.campaignKey.value))
        } finally {
            db.close()
            tempDir.deleteRecursively()
        }
    }
}
