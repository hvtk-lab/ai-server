package io.github.hvtklab.heroai.server.infra.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.hvtklab.heroai.server.infra.database.entity.CampaignEntity

@Dao
interface CampaignDao {
    @Query("SELECT * FROM campaigns WHERE campaign_key = :campaignKey LIMIT 1")
    suspend fun findByKey(campaignKey: String): CampaignEntity?

    @Upsert
    suspend fun upsert(campaign: CampaignEntity)

    @Query(
        "UPDATE campaigns SET last_seen_game_day = :gameDay, last_seen_year = (:gameDay - 1) / 372, " +
            "last_seen_month = ((:gameDay - 1) % 372) / 31 + 1, last_seen_day = (:gameDay - 1) % 31 + 1 " +
            "WHERE campaign_key = :campaignKey AND last_seen_game_day < :gameDay",
    )
    suspend fun advanceGameDay(campaignKey: String, gameDay: Int)
}
