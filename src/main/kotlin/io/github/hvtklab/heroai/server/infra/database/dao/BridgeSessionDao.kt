package io.github.hvtklab.heroai.server.infra.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.hvtklab.heroai.server.infra.database.entity.BridgeSessionEntity

@Dao
interface BridgeSessionDao {
    @Query("SELECT * FROM bridge_session WHERE id = 1")
    suspend fun active(): BridgeSessionEntity?

    @Upsert
    suspend fun upsert(session: BridgeSessionEntity)
}
