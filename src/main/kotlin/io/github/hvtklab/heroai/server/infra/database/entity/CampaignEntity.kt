package io.github.hvtklab.heroai.server.infra.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "campaigns")
data class CampaignEntity(
    @PrimaryKey
    @ColumnInfo(name = "campaign_key")
    val campaignKey: String,
    @ColumnInfo(name = "player_id")
    val playerId: String,
    @ColumnInfo(name = "scenario_id")
    val scenarioId: String,
    @ColumnInfo(name = "player_name")
    val playerName: String,
    @ColumnInfo(name = "birth_year")
    val birthYear: Int,
    @ColumnInfo(name = "branch_id")
    val branchId: String?,
    @ColumnInfo(name = "last_seen_year")
    val lastSeenYear: Int,
    @ColumnInfo(name = "last_seen_month")
    val lastSeenMonth: Int,
    @ColumnInfo(name = "last_seen_day")
    val lastSeenDay: Int,
    @ColumnInfo(name = "last_seen_game_day")
    val lastSeenGameDay: Int,
    @ColumnInfo(name = "last_social_game_day")
    val lastSocialGameDay: Int = 0,
    @ColumnInfo(name = "last_decay_month_index")
    val lastDecayMonthIndex: Int = 0,
    @ColumnInfo(name = "historical_seeded")
    val historicalSeeded: Boolean = false,
)
