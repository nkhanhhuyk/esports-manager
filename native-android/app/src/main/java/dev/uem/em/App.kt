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
        englishNumbers()
        // Keep the last crash on the phone (shown at the next launch) before Android closes the app.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            dev.uem.em.ui.CrashLog.write(e, "thread ${t.name}")
            runCatching { StartGuard.crashed(this) }
            previous?.uncaughtException(t, e)
        }
    }

    /** Android sets the phone's language again at every change of a setting (dark mode, a turned phone, the language itself). */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        englishNumbers()
    }

    /**
     * Android asks apps to give memory back: the game's speed caches go (map distances, counter tables, players'
     * rating parts and draft preferences; they fill again as needed), while running low in front or once in the
     * background, where a simulation may still be running.
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        val low = level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW || level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        if (low) runCatching { dev.uem.em.game.Caches.trim() }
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
        /** The game is on the screen (between its page coming up and going away): what is worth a notification depends on it ([SimNotice]). */
        @Volatile var inFront = false
        lateinit var instance: App
            private set

        /**
         * The game speaks English, so its numbers do as well, whatever the phone's language is: "7.8" and "1,250" beside
         * English words, never "7,8" and "1.250" (or Arabic digits), on the screen as in exported files.
         */
        internal fun englishNumbers() {
            if (java.util.Locale.getDefault() != java.util.Locale.ENGLISH) java.util.Locale.setDefault(java.util.Locale.ENGLISH)
        }
    }
}
