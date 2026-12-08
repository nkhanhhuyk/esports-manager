package dev.uem.em

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

class App : Application(), ImageLoaderFactory, androidx.lifecycle.ViewModelStoreOwner {
    /**
     * The game's state lives as long as the app's process, not as long as one screen: Android (or a phone's power
     * manager) may close the activity while the app is in the background, and opening the app again then shows the
     * same career (and keeps a running simulation going) instead of reading the save into memory a second time,
     * which on a long career ran out of memory.
     */
    override val viewModelStore = androidx.lifecycle.ViewModelStore()

    override fun onCreate() {
        super.onCreate()
        instance = this
        // Keep the last crash on the phone (shown at the next launch) before Android closes the app.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            dev.uem.em.ui.CrashLog.write(e, "thread ${t.name}")
            previous?.uncaughtException(t, e)
        }
    }

    /**
     * Pictures are kept on the phone once shown (or downloaded from Settings), so they still show
     * offline. Cache headers are ignored: many image hosts say "no-cache" for files that never change.
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.15).build() }
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("pictures")).maxSizeBytes(400L * 1024 * 1024).build() }
        .respectCacheHeaders(false)
        .crossfade(false)
        .build()

    companion object {
        lateinit var instance: App
            private set
    }
}
