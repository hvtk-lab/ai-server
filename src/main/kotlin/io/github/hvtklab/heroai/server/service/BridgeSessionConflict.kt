package io.github.hvtklab.heroai.server.service

import io.github.hvtklab.heroai.server.infra.database.dao.BridgeSessionDao
import io.github.hvtklab.heroai.server.infra.database.entity.BridgeSessionEntity

class BridgeSessionConflict(
    val reason: String,
    val currentEpoch: Long? = null,
) : RuntimeException(reason)

internal suspend fun BridgeSessionDao?.requireSession(epoch: Long, campaignKey: String): BridgeSessionEntity {
    val active = this?.active() ?: throw BridgeSessionConflict("session_required")
    if (active.epoch != epoch || active.campaignKey != campaignKey) {
        throw BridgeSessionConflict("stale_session", active.epoch)
    }
    return active
}
