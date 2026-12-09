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
}
