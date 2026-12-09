package io.github.hvtklab.heroai.server.infra.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.hvtklab.heroai.server.infra.database.entity.SocialPairEntity

@Dao
interface SocialPairDao {
    @Upsert
    suspend fun upsert(pair: SocialPairEntity)

    @Query(
        "SELECT * FROM social_pairs " +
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
    ): SocialPairEntity?

    @Query(
        "SELECT sp.* FROM social_pairs sp " +
            "INNER JOIN (" +
            "  SELECT hero_a_id, hero_b_id, MAX(game_day) AS max_game_day " +
            "  FROM social_pairs " +
            "  WHERE campaign_key = :campaignKey AND is_reverted = 0 " +
            "  GROUP BY hero_a_id, hero_b_id" +
            ") latest " +
            "ON sp.campaign_key = :campaignKey " +
            "AND sp.hero_a_id = latest.hero_a_id " +
            "AND sp.hero_b_id = latest.hero_b_id " +
            "AND sp.game_day = latest.max_game_day " +
            "AND sp.is_reverted = 0 " +
            "ORDER BY (sp.favor + sp.respect + sp.gratitude + sp.approval) DESC, sp.hero_a_id ASC, sp.hero_b_id ASC",
    )
    suspend fun findActiveByCampaign(campaignKey: String): List<SocialPairEntity>

    @Query(
        "UPDATE social_pairs SET is_reverted = 1 " +
            "WHERE campaign_key = :campaignKey AND is_reverted = 0 AND game_day > :cutoffGameDay",
    )
    suspend fun markRevertedAfter(campaignKey: String, cutoffGameDay: Int)
}
