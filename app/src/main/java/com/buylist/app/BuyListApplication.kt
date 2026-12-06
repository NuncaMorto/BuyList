package com.buylist.app

import android.app.Application
import com.buylist.app.data.AppDataGraph
import com.buylist.app.domain.BuyListRepository
import com.buylist.app.domain.SharedLinkHolder

class BuyListApplication : Application() {
    val sharedLinkHolder: SharedLinkHolder by lazy { SharedLinkHolder() }
    val repository: BuyListRepository by lazy { AppDataGraph.createRepository(this) }
}
