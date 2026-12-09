package io.github.hvtklab.heroai.server.service

interface TransactionRunner {
    suspend fun <T> inTransaction(block: suspend () -> T): T
}
