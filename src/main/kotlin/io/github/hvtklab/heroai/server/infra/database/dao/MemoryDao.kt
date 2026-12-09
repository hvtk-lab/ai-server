package io.github.hvtklab.heroai.server.infra.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import io.github.hvtklab.heroai.server.infra.database.entity.MemoryEntity
import io.github.hvtklab.heroai.server.infra.database.entity.MemoryParticipantEntity

@Dao
interface MemoryDao {
    @Insert
    suspend fun insert(memory: MemoryEntity): Long

    @Insert
    suspend fun insertParticipants(participants: List<MemoryParticipantEntity>)

    @Query(
        "UPDATE memories SET is_reverted = 1 " +
            "WHERE campaign_key = :campaignKey AND is_reverted = 0 AND game_day > :cutoffGameDay",
    )
    suspend fun markRevertedAfter(campaignKey: String, cutoffGameDay: Int)

    @Query(
        "SELECT * FROM memories " +
            "WHERE campaign_key = :campaignKey AND is_reverted = 0 " +
            "ORDER BY game_day DESC, id DESC",
    )
    suspend fun findActiveByCampaign(campaignKey: String): List<MemoryEntity>

    @Query(
        "SELECT m.* FROM memories m " +
            "JOIN memory_participants mp ON m.id = mp.memory_id " +
            "WHERE m.campaign_key = :campaignKey AND m.is_reverted = 0 AND mp.hero_id = :heroId " +
            "ORDER BY m.game_day DESC, m.id DESC",
    )
    suspend fun findActiveByHero(campaignKey: String, heroId: String): List<MemoryEntity>

    @Query(
        "SELECT COUNT(*) FROM memories " +
            "WHERE campaign_key = :campaignKey AND is_reverted = 0",
    )
    suspend fun countActiveByCampaign(campaignKey: String): Long

    @Query(
        "SELECT m.* FROM memories m " +
            "JOIN memories_fts fts ON m.rowid = fts.rowid " +
            "WHERE m.campaign_key = :campaignKey AND m.is_reverted = 0 AND memories_fts MATCH :ftsQuery " +
            "ORDER BY m.game_day DESC, m.id DESC",
    )
    suspend fun searchActiveFts(campaignKey: String, ftsQuery: String): List<MemoryEntity>
}
