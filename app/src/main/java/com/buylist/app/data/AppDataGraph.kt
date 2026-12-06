package com.buylist.app.data

import android.content.Context
import androidx.room.withTransaction
import com.buylist.app.data.ffi.CoreBridge
import com.buylist.app.data.ffi.UniFfiCoreBridge
import com.buylist.app.data.ffi.WebViewProductExtractor
import com.buylist.app.data.local.BuyListDatabase
import com.buylist.app.data.repository.OfflineBuyListRepository
import com.buylist.app.data.repository.TransactionRunner
import com.buylist.app.domain.BuyListRepository

object AppDataGraph {
    @Volatile
    private var database: BuyListDatabase? = null

    @Volatile
    private var coreBridge: CoreBridge? = null

    @Volatile
    private var repository: BuyListRepository? = null

    fun provideDatabase(context: Context): BuyListDatabase =
        database ?: synchronized(this) {
            database ?: BuyListDatabase.create(context).also { database = it }
        }

    fun provideCoreBridge(context: Context): CoreBridge =
        coreBridge ?: synchronized(this) {
            coreBridge ?: UniFfiCoreBridge(
                fallbackHtmlFetcher = WebViewProductExtractor(context.applicationContext),
            ).also { coreBridge = it }
        }

    fun createRepository(context: Context): BuyListRepository =
        repository ?: synchronized(this) {
            repository ?: run {
                val db = provideDatabase(context)
                val bridge = provideCoreBridge(context)
                OfflineBuyListRepository(
                    buyItemDao = db.buyItemDao(),
                    categoryDao = db.categoryDao(),
                    coreBridge = bridge,
                    transactionRunner = object : TransactionRunner {
                        override suspend fun <T> run(block: suspend () -> T): T =
                            db.withTransaction { block() }
                    },
                ).also { repository = it }
            }
        }
}
