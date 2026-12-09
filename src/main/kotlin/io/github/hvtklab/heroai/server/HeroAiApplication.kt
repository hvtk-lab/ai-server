package io.github.hvtklab.heroai.server

import io.github.hvtklab.heroai.server.api.config.heroAiModule
import io.github.hvtklab.heroai.server.infra.database.RoomTransactionRunner
import io.github.hvtklab.heroai.server.infra.database.openHeroAiDatabase
import io.github.hvtklab.heroai.server.service.SessionService
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import java.io.File

private const val DEFAULT_PORT = 18420

fun main(args: Array<String>) {
    val port = parseArg(args, "--port")?.toIntOrNull() ?: DEFAULT_PORT
    val dbPath = parseArg(args, "--db") ?: defaultDbPath()

    val database = openHeroAiDatabase(dbPath)
    Runtime.getRuntime().addShutdownHook(
        Thread {
            database.close()
        },
    )

    val sessionService = SessionService(
        campaignDao = database.campaignDao(),
        memoryDao = database.memoryDao(),
        transactionRunner = RoomTransactionRunner(database),
    )
    embeddedServer(CIO, host = "127.0.0.1", port = port) {
        heroAiModule(sessionService)
    }.start(wait = true)
}

private fun parseArg(args: Array<String>, flag: String): String? {
    val index = args.indexOf(flag)
    return if (index >= 0 && index + 1 < args.size) args[index + 1] else null
}

private fun defaultDbPath(): String {
    val localAppData = System.getenv("LOCALAPPDATA")
        ?: System.getProperty("user.home")
    return File(localAppData, "HVTKLab/hero-ai-server/data/memory.db").absolutePath
}
