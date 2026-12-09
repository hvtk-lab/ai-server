package io.github.hvtklab.heroai.server.db

import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File
import kotlinx.coroutines.Dispatchers

@Database(
    entities = [
        CampaignEntity::class,
        MemoryEntity::class,
        MemoryFtsEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class HeroAiDatabase : RoomDatabase() {
    abstract fun campaignDao(): CampaignDao
    abstract fun memoryDao(): MemoryDao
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
