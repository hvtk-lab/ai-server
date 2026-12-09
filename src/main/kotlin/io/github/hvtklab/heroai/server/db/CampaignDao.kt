package io.github.hvtklab.heroai.server.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert

@Dao
interface CampaignDao {
    @Query("SELECT * FROM campaigns WHERE campaign_key = :campaignKey LIMIT 1")
    suspend fun findByKey(campaignKey: String): CampaignEntity?

    @Upsert
    suspend fun upsert(campaign: CampaignEntity)
}
