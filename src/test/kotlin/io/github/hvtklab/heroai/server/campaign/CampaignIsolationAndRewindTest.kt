package io.github.hvtklab.heroai.server.campaign

import io.github.hvtklab.heroai.contract.bridge.session.SessionSyncRequest
import io.github.hvtklab.heroai.contract.common.CampaignRef
import io.github.hvtklab.heroai.contract.common.GameDate
import io.github.hvtklab.heroai.contract.common.HeroRef
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.contract.common.id.ScenarioId
import io.github.hvtklab.heroai.server.db.MemoryEntity
import io.github.hvtklab.heroai.server.db.openHeroAiDatabase
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class CampaignIsolationAndRewindTest {
    @Test
    fun isolatesCampaignsAndRewindsFutureMemoriesIncludingFts5() = runTest {
        val tempDir = Files.createTempDirectory("hero-ai-server-test").toFile()
        val db = openHeroAiDatabase(File(tempDir, "memory.db").absolutePath)

        try {
            val caoRef = CampaignRef(HeroId("hero_caocao"), ScenarioId("scenario_190"), "Cao Cao", 155)
            val liuRef = CampaignRef(HeroId("hero_liubei"), ScenarioId("scenario_190"), "Liu Bei", 161)

            val service = SessionService(db)
            val caoSync = service.syncSession(
                SessionSyncRequest(
                    campaign = caoRef,
                    currentDate = GameDate(190, 6, 1),
                    playerHero = HeroRef(HeroId("hero_caocao"), "Cao Cao"),
                ),
            )
            assertNull(caoSync.rewoundFromDay)

            val liuSync = service.syncSession(
                SessionSyncRequest(
                    campaign = liuRef,
                    currentDate = GameDate(190, 6, 1),
                    playerHero = HeroRef(HeroId("hero_liubei"), "Liu Bei"),
                ),
            )

            val memoryDao = db.memoryDao()
            val pastDate = GameDate(190, 3, 10)
            val futureDate = GameDate(190, 6, 1)

            memoryDao.insert(
                MemoryEntity(
                    campaignKey = caoSync.campaignKey.value,
                    heroId = "hero_xiahou",
                    gameDay = pastDate.gameDay,
                    content = "Met Xiahou Dun at Chenliu tavern",
                ),
            )
            memoryDao.insert(
                MemoryEntity(
                    campaignKey = caoSync.campaignKey.value,
                    heroId = "hero_xunyu",
                    gameDay = futureDate.gameDay,
                    content = "Discussed Xu province campaign at Chenliu",
                ),
            )
            memoryDao.insert(
                MemoryEntity(
                    campaignKey = liuSync.campaignKey.value,
                    heroId = "hero_guanyu",
                    gameDay = futureDate.gameDay,
                    content = "Sworn brotherhood feast at Chenliu",
                ),
            )

            // Rewind Cao Cao to month 4 day 1 -> June 1 memory is soft-reverted, Liu Bei untouched
            val rewindDate = GameDate(190, 4, 1)
            val rewindResult = service.syncSession(
                SessionSyncRequest(
                    campaign = caoRef,
                    currentDate = rewindDate,
                    playerHero = HeroRef(HeroId("hero_caocao"), "Cao Cao"),
                ),
            )
            assertEquals(futureDate.gameDay, rewindResult.rewoundFromDay)

            val caoActive = memoryDao.findActiveByCampaign(caoSync.campaignKey.value)
            assertEquals(1, caoActive.size)
            assertEquals(pastDate.gameDay, caoActive.single().gameDay)
            assertEquals(1L, memoryDao.countActiveByCampaign(caoSync.campaignKey.value))

            val caoFts = memoryDao.searchActiveFts(caoSync.campaignKey.value, "Chenliu")
            assertEquals(1, caoFts.size)
            assertEquals("hero_xiahou", caoFts.single().heroId)

            val liuActive = memoryDao.findActiveByCampaign(liuSync.campaignKey.value)
            assertEquals(1, liuActive.size)
            assertEquals("hero_guanyu", liuActive.single().heroId)
        } finally {
            db.close()
            tempDir.deleteRecursively()
        }
    }
}
