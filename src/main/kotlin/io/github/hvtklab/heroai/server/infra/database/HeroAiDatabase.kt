package io.github.hvtklab.heroai.server.infra.database

import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.hvtklab.heroai.server.infra.database.dao.CampaignDao
import io.github.hvtklab.heroai.server.infra.database.dao.MemoryDao
import io.github.hvtklab.heroai.server.infra.database.dao.PendingChoiceDao
import io.github.hvtklab.heroai.server.infra.database.dao.PendingCommandDao
import io.github.hvtklab.heroai.server.infra.database.dao.RelationshipDao
import io.github.hvtklab.heroai.server.infra.database.entity.CampaignEntity
import io.github.hvtklab.heroai.server.infra.database.entity.MemoryEntity
import io.github.hvtklab.heroai.server.infra.database.entity.MemoryFtsEntity
import io.github.hvtklab.heroai.server.infra.database.entity.MemoryParticipantEntity
import io.github.hvtklab.heroai.server.infra.database.entity.PendingChoiceEntity
import io.github.hvtklab.heroai.server.infra.database.entity.PendingCommandEntity
import io.github.hvtklab.heroai.server.infra.database.entity.RelationshipEntity
import java.io.File
import kotlinx.coroutines.Dispatchers

@Database(
    entities = [
        CampaignEntity::class,
        MemoryEntity::class,
        MemoryParticipantEntity::class,
        MemoryFtsEntity::class,
        RelationshipEntity::class,
        PendingCommandEntity::class,
        PendingChoiceEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class HeroAiDatabase : RoomDatabase() {
    abstract fun campaignDao(): CampaignDao
    abstract fun memoryDao(): MemoryDao
    abstract fun relationshipDao(): RelationshipDao
    abstract fun pendingCommandDao(): PendingCommandDao
    abstract fun pendingChoiceDao(): PendingChoiceDao
}

fun openHeroAiDatabase(dbPath: String): HeroAiDatabase {
    val dbFile = File(dbPath)
    dbFile.parentFile?.mkdirs()

    return Room.databaseBuilder<HeroAiDatabase>(name = dbFile.absolutePath)
        .setDriver(BundledSQLiteDriver())
        .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
}
