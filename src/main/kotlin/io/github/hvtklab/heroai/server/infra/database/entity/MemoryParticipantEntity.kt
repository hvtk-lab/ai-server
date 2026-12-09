package io.github.hvtklab.heroai.server.infra.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import io.github.hvtklab.heroai.server.domain.memory.ParticipantRole

@Entity(
    tableName = "memory_participants",
    primaryKeys = ["memory_id", "hero_id"],
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memory_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["hero_id"]),
    ],
)
data class MemoryParticipantEntity(
    @ColumnInfo(name = "memory_id")
    val memoryId: Long,
    @ColumnInfo(name = "hero_id")
    val heroId: String,
    val role: ParticipantRole,
)
