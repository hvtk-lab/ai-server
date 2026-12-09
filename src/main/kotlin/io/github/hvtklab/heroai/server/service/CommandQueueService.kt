package io.github.hvtklab.heroai.server.service

import io.github.hvtklab.heroai.contract.ContractJson
import io.github.hvtklab.heroai.contract.bridge.command.BridgeCommand
import io.github.hvtklab.heroai.contract.bridge.command.CommandBatchResponse
import io.github.hvtklab.heroai.contract.common.id.CampaignKey
import io.github.hvtklab.heroai.server.infra.database.dao.PendingCommandDao
import io.github.hvtklab.heroai.server.infra.database.entity.PendingCommandEntity

class CommandQueueService(
    private val pendingCommandDao: PendingCommandDao,
    private val transactionRunner: TransactionRunner,
) {
    suspend fun enqueue(
        campaignKey: CampaignKey,
        gameDay: Int,
        commands: List<BridgeCommand>,
    ) {
        if (commands.isEmpty()) return

        val entities = commands.map { command ->
            PendingCommandEntity(
                commandId = command.commandId.value,
                campaignKey = campaignKey.value,
                gameDay = gameDay,
                payloadJson = ContractJson.encodeToString(BridgeCommand.serializer(), command),
            )
        }
        transactionRunner.inTransaction {
            pendingCommandDao.insertAll(entities)
        }
    }

    suspend fun drain(campaignKey: CampaignKey): CommandBatchResponse {
        val commands = transactionRunner.inTransaction {
            val rows = pendingCommandDao.findUndelivered(campaignKey.value)
            if (rows.isNotEmpty()) {
                pendingCommandDao.markDelivered(rows.map { it.id })
            }
            rows.map { row ->
                ContractJson.decodeFromString(BridgeCommand.serializer(), row.payloadJson)
            }
        }

        return CommandBatchResponse(
            campaignKey = campaignKey,
            commands = commands,
        )
    }
}
