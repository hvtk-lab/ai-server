package io.github.hvtklab.heroai.server.infra.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.hvtklab.heroai.server.infra.database.entity.PendingChoiceEntity

@Dao
interface PendingChoiceDao {
    @Upsert
    suspend fun upsertAll(choices: List<PendingChoiceEntity>)

    @Query(
        "SELECT * FROM pending_choices " +
            "WHERE campaign_key = :campaignKey AND resolved = 0 AND is_reverted = 0",
    )
    suspend fun findActiveUnresolved(campaignKey: String): List<PendingChoiceEntity>

    @Query(
        "SELECT * FROM pending_choices " +
            "WHERE campaign_key = :campaignKey AND command_id = :commandId AND resolved = 0 AND is_reverted = 0 " +
            "LIMIT 1",
    )
    suspend fun findUnresolvedByCommandId(
        campaignKey: String,
        commandId: String,
    ): PendingChoiceEntity?

    @Query(
        "UPDATE pending_choices SET resolved = 1, resolved_game_day = :gameDay " +
            "WHERE campaign_key = :campaignKey AND command_id = :commandId AND resolved = 0",
    )
    suspend fun markResolved(campaignKey: String, commandId: String, gameDay: Int): Int

    @Query(
        "UPDATE pending_choices SET resolved = 0, resolved_game_day = NULL " +
            "WHERE campaign_key = :campaignKey AND is_reverted = 0 AND resolved_game_day > :cutoffGameDay",
    )
    suspend fun reopenResolvedAfter(campaignKey: String, cutoffGameDay: Int)

    @Query(
        "UPDATE pending_choices SET is_reverted = 1 " +
            "WHERE campaign_key = :campaignKey AND is_reverted = 0 AND game_day > :cutoffGameDay",
    )
    suspend fun markRevertedAfter(campaignKey: String, cutoffGameDay: Int)
}
