package com.quantapex.os

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.crossfade
import com.quantapex.os.core.memory.HeavySubsystemCoordinator
import com.quantapex.os.feature.scout.ScoutSyncWorker
import okio.Path.Companion.toOkioPath

class QuantApexApp : Application(), SingletonImageLoader.Factory {

    override fun onCreate() {
        super.onCreate()
        runCatching {
            ScoutSyncWorker.schedulePeriodicSync(this)
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        // Strict Low-RAM 24 MB memory cap + persistent 48 MB disk thumbnail cache for 44 lectures
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(24L * 1024L * 1024L)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("yt_thumbnails").toOkioPath())
                    .maxSizeBytes(48L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        HeavySubsystemCoordinator.onSystemTrimMemory(this, level)
    }
}
