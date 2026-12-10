package io.github.hvtklab.heroai.server.infra.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(
    tableName = "pending_commands",
    indices = [
        Index(value = ["campaign_key", "acked", "is_reverted", "id"]),
    ],
)
data class PendingCommandEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "command_id")
    val commandId: String,
    @ColumnInfo(name = "campaign_key")
    val campaignKey: String,
    @ColumnInfo(name = "game_day")
    val gameDay: Int,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    val acked: Boolean = false,
    @ColumnInfo(name = "is_reverted")
    val isReverted: Boolean = false,
    @ColumnInfo(name = "applied_game_day")
    val appliedGameDay: Int? = null,
)
