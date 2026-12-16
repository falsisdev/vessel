package dev.falsis.vessel

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.util.Log
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.crossfade
import dev.falsis.vessel.data.VesselRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class VesselApp : Application(), SingletonImageLoader.Factory {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private external fun nativeInitTls(context: Context)

    override fun onCreate() {
        super.onCreate()
        runCatching {
            System.loadLibrary("vessel_ffi")
            nativeInitTls(this)
            Log.i("VesselApp", "nativeInitTls initialized")
        }.onFailure { err ->
            Log.e("VesselApp", "nativeInitTls failed", err)
        }
        val repo = VesselRepository.get(this)
        appScope.launch {
            repo.initialize()
        }
        dev.falsis.vessel.service.NewEpisodeCheckWorker.schedule(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? android.app.UiModeManager
        val isTv = uiMode?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
        val memInfo = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val isConstrained = isTv || am?.isLowRamDevice == true || (totalRamMb in 1..3072)
        val memoryCachePercent = if (isConstrained) 0.08 else 0.14
        val diskCacheBytes = if (isConstrained) 32L * 1024L * 1024L else 80L * 1024L * 1024L

        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, memoryCachePercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(diskCacheBytes)
                    .build()
            }
            .allowHardware(true)
            .allowRgb565(true)
            .crossfade(if (isConstrained) 0 else 120)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        val loader = runCatching { SingletonImageLoader.get(this) }.getOrNull()
        @Suppress("DEPRECATION")
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
                level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> {
                loader?.memoryCache?.clear()
                VesselRepository.get(this).onMemoryPressure(critical = true)
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                loader?.memoryCache?.trimToSize(0L)
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                val maxSize = loader?.memoryCache?.maxSize ?: 0L
                loader?.memoryCache?.trimToSize(maxSize / 2L)
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { SingletonImageLoader.get(this).memoryCache?.clear() }
        VesselRepository.get(this).onMemoryPressure(critical = true)
    }
}
