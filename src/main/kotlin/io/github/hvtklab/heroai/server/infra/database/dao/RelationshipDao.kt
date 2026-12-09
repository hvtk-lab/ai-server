package io.github.hvtklab.heroai.server.infra.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.hvtklab.heroai.server.infra.database.entity.RelationshipEntity

@Dao
interface RelationshipDao {
    @Upsert
    suspend fun upsert(relationship: RelationshipEntity)

    @Query(
        "SELECT * FROM relationships " +
            "WHERE campaign_key = :campaignKey " +
            "AND hero_a_id = :heroAId " +
            "AND hero_b_id = :heroBId " +
            "AND is_reverted = 0 " +
            "ORDER BY game_day DESC " +
            "LIMIT 1",
    )
    suspend fun findActivePair(
        campaignKey: String,
        heroAId: String,
        heroBId: String,
    ): RelationshipEntity?

    @Query(
        "SELECT r.* FROM relationships r " +
            "INNER JOIN (" +
            "  SELECT hero_a_id, hero_b_id, MAX(game_day) AS max_game_day " +
            "  FROM relationships " +
            "  WHERE campaign_key = :campaignKey AND is_reverted = 0 " +
            "  GROUP BY hero_a_id, hero_b_id" +
            ") latest " +
            "ON r.campaign_key = :campaignKey " +
            "AND r.hero_a_id = latest.hero_a_id " +
            "AND r.hero_b_id = latest.hero_b_id " +
            "AND r.game_day = latest.max_game_day " +
            "AND r.is_reverted = 0 " +
            "ORDER BY (r.favor + r.respect + r.gratitude + r.approval) DESC, r.hero_a_id ASC, r.hero_b_id ASC",
    )
    suspend fun findActiveByCampaign(campaignKey: String): List<RelationshipEntity>

    @Query(
        "UPDATE relationships SET is_reverted = 1 " +
            "WHERE campaign_key = :campaignKey AND is_reverted = 0 AND game_day > :cutoffGameDay",
    )
    suspend fun markRevertedAfter(campaignKey: String, cutoffGameDay: Int)
}
