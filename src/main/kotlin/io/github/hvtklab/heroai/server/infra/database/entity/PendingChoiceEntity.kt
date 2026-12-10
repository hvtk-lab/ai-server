package io.github.hvtklab.heroai.server.infra.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index

@Entity(
    tableName = "pending_choices",
    primaryKeys = ["campaign_key", "command_id"],
    indices = [
        Index(value = ["campaign_key", "resolved", "is_reverted"]),
        Index(value = ["campaign_key", "is_reverted", "game_day"]),
    ],
)
data class PendingChoiceEntity(
    @ColumnInfo(name = "campaign_key")
    val campaignKey: String,
    @ColumnInfo(name = "command_id")
    val commandId: String,
    @ColumnInfo(name = "game_day")
    val gameDay: Int,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    @ColumnInfo(name = "resolved")
    val resolved: Boolean = false,
    @ColumnInfo(name = "is_reverted")
    val isReverted: Boolean = false,
    @ColumnInfo(name = "resolved_game_day")
    val resolvedGameDay: Int? = null,
)
