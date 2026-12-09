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
            "LIMIT 1",
    )
    suspend fun findActivePair(
        campaignKey: String,
        heroAId: String,
        heroBId: String,
    ): SocialPairEntity?

    @Query(
        "SELECT * FROM social_pairs " +
            "WHERE campaign_key = :campaignKey AND is_reverted = 0 " +
            "ORDER BY affinity_score DESC, hero_a_id ASC, hero_b_id ASC",
    )
    suspend fun findActiveByCampaign(campaignKey: String): List<SocialPairEntity>

    @Query(
        "UPDATE social_pairs SET is_reverted = 1 " +
            "WHERE campaign_key = :campaignKey AND is_reverted = 0 AND last_interaction_day > :cutoffGameDay",
    )
    suspend fun markRevertedAfter(campaignKey: String, cutoffGameDay: Int)
}
