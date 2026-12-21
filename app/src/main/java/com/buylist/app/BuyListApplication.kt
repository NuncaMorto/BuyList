package com.buylist.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.buylist.app.data.AppDataGraph
import com.buylist.app.data.preferences.AppPreferencesRepository
import com.buylist.app.data.update.AppUpdateManager
import com.buylist.app.domain.BuyListRepository
import com.buylist.app.domain.SharedLinkHolder
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class BuyListApplication : Application(), SingletonImageLoader.Factory {
    val sharedLinkHolder: SharedLinkHolder by lazy { SharedLinkHolder() }
    val repository: BuyListRepository by lazy { AppDataGraph.createRepository(this) }
    val preferencesRepository: AppPreferencesRepository by lazy {
        AppDataGraph.providePreferencesRepository(this)
    }
    val updateManager: AppUpdateManager by lazy {
        AppDataGraph.provideUpdateManager(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
                    )
                    .header("Accept", "image/avif,image/webp,image/png,image/jpeg,*/*")
                    .build()
                chain.proceed(request)
            }
            .build()

        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .crossfade(180)
            .build()
    }
}
