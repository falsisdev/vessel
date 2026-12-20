package dev.falsis.vessel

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
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.crossfade
import dev.falsis.vessel.data.VesselRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * Keeps the exact `dev.falsis.vessel.VesselApp` class name so the Rust JNI symbol
 * `Java_dev_falsis_vessel_VesselApp_nativeInitTls` resolves cleanly on Android TV.
 */
class VesselApp : Application(), SingletonImageLoader.Factory {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private external fun nativeInitTls(context: Context)

    override fun onCreate() {
        super.onCreate()
        runCatching {
            System.loadLibrary("vessel_ffi")
            nativeInitTls(this)
            Log.i("VesselTvApp", "nativeInitTls initialized")
        }.onFailure { err ->
            Log.e("VesselTvApp", "nativeInitTls failed", err)
        }
        val repo = VesselRepository.get(this)
        appScope.launch {
            repo.initialize()
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val ipv4FirstDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                val all = Dns.SYSTEM.lookup(hostname)
                val v4 = all.filterIsInstance<Inet4Address>()
                return if (v4.isNotEmpty()) v4 + all.filterNot { it is Inet4Address } else all
            }
        }
        val okHttp = OkHttpClient.Builder()
            .dns(ipv4FirstDns)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
                    )
                    .build()
                chain.proceed(req)
            }
            .build()

        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttp }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.12)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            // Software ARGB_8888 avoids blank hardware-bitmap textures on Android TV GPUs/emulators
            .allowHardware(false)
            .allowRgb565(false)
            .crossfade(180)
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
