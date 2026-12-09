package io.github.hvtklab.heroai.server.infra.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import io.github.hvtklab.heroai.server.infra.database.entity.PendingCommandEntity

@Dao
interface PendingCommandDao {
    @Insert
    suspend fun insertAll(commands: List<PendingCommandEntity>)

    @Query(
        "SELECT * FROM pending_commands " +
            "WHERE campaign_key = :campaignKey AND acked = 0 AND is_reverted = 0 " +
            "ORDER BY id ASC",
    )
    suspend fun findUnacked(campaignKey: String): List<PendingCommandEntity>

    @Query(
        "UPDATE pending_commands SET acked = 1 " +
            "WHERE campaign_key = :campaignKey AND command_id IN (:commandIds) AND acked = 0",
    )
    suspend fun markAcked(campaignKey: String, commandIds: List<String>): Int

    @Query(
        "UPDATE pending_commands SET is_reverted = 1 " +
            "WHERE campaign_key = :campaignKey AND is_reverted = 0 AND game_day > :cutoffGameDay",
    )
    suspend fun markRevertedAfter(campaignKey: String, cutoffGameDay: Int)
}
