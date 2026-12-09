package io.github.hvtklab.heroai.server.db

import androidx.room3.Entity
import androidx.room3.Fts5

@Fts5(contentEntity = MemoryEntity::class)
@Entity(tableName = "memories_fts")
data class MemoryFtsEntity(
    val content: String,
)
