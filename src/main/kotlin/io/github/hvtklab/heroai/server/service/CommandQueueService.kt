package io.github.hvtklab.heroai.server.service

import io.github.hvtklab.heroai.contract.ContractJson
import io.github.hvtklab.heroai.contract.bridge.command.BridgeCommandAckRequest
import io.github.hvtklab.heroai.contract.bridge.command.ServerCommand
import io.github.hvtklab.heroai.contract.bridge.command.ServerCommandBatchResponse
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
        commands: List<ServerCommand>,
    ) {
        if (commands.isEmpty()) return

        val entities = commands.map { command ->
            PendingCommandEntity(
                commandId = command.commandId.value,
                campaignKey = campaignKey.value,
                gameDay = gameDay,
                payloadJson = ContractJson.encodeToString<ServerCommand>(command),
            )
        }
        transactionRunner.inTransaction {
            pendingCommandDao.insertAll(entities)
        }
    }

    suspend fun poll(campaignKey: CampaignKey): ServerCommandBatchResponse {
        val commands = pendingCommandDao.findUnacked(campaignKey.value).map { row ->
            ContractJson.decodeFromString<ServerCommand>(row.payloadJson)
        }

        return ServerCommandBatchResponse(
            campaignKey = campaignKey,
            commands = commands,
        )
    }

    suspend fun ack(request: BridgeCommandAckRequest): Int {
        if (request.commandIds.isEmpty()) return 0

        return transactionRunner.inTransaction {
            pendingCommandDao.markAcked(
                campaignKey = request.campaignKey.value,
                commandIds = request.commandIds.map { it.value },
            )
        }
    }
}
