package io.github.hvtklab.heroai.server.service

import io.github.hvtklab.heroai.contract.bridge.command.AdjustRelationMetricsCommand
import io.github.hvtklab.heroai.contract.bridge.command.CommandAckRequest
import io.github.hvtklab.heroai.contract.common.id.CampaignKey
import io.github.hvtklab.heroai.contract.common.id.CommandId
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.server.infra.database.RoomTransactionRunner
import io.github.hvtklab.heroai.server.infra.database.openHeroAiDatabase
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class CommandAckQueueTest {
    @Test
    fun pollIsIdempotentUntilExplicitAckAndAckIsIdempotent() = runTest {
        val tempDir = Files.createTempDirectory("hero-ai-ack-test").toFile()
        val db = openHeroAiDatabase(File(tempDir, "memory.db").absolutePath)

        try {
            val queue = CommandQueueService(
                pendingCommandDao = db.pendingCommandDao(),
                transactionRunner = RoomTransactionRunner(db),
            )
            val key = CampaignKey("camp_01")
            val cmd1 = AdjustRelationMetricsCommand(
                commandId = CommandId("cmd-1"),
                heroA = HeroId("hero_a"),
                heroB = HeroId("hero_b"),
                favorDelta = 5,
            )
            val cmd2 = AdjustRelationMetricsCommand(
                commandId = CommandId("cmd-2"),
                heroA = HeroId("hero_a"),
                heroB = HeroId("hero_c"),
                favorDelta = 3,
            )

            queue.enqueue(key, gameDay = 100, commands = listOf(cmd1, cmd2))

            // Polling twice without ack returns both commands each time
            assertEquals(2, queue.poll(key).commands.size)
            assertEquals(2, queue.poll(key).commands.size)

            // Ack only cmd-1 -> cmd-2 remains pending
            val acked1 = queue.ack(CommandAckRequest(campaignKey = key, commandIds = listOf(CommandId("cmd-1"))))
            assertEquals(1, acked1)

            val afterPartialAck = queue.poll(key)
            assertEquals(1, afterPartialAck.commands.size)
            assertEquals(CommandId("cmd-2"), afterPartialAck.commands.single().commandId)

            // Re-acking cmd-1 is idempotent (0 rows updated)
            assertEquals(0, queue.ack(CommandAckRequest(campaignKey = key, commandIds = listOf(CommandId("cmd-1")))))

            // Empty ack list is safe
            assertEquals(0, queue.ack(CommandAckRequest(campaignKey = key, commandIds = emptyList())))

            // Ack cmd-2 -> queue empty
            assertEquals(1, queue.ack(CommandAckRequest(campaignKey = key, commandIds = listOf(CommandId("cmd-2")))))
            assertTrue(queue.poll(key).commands.isEmpty())
        } finally {
            db.close()
            tempDir.deleteRecursively()
        }
    }
}
