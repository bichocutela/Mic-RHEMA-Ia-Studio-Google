package com.aistudio.micrhema

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import java.io.File

class MICRhemaApplication : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .diskCache { DiskCache.Builder().directory(File(cacheDir, "image_cache")).maxSizeBytes(32L * 1024 * 1024).build() }
        .build()
    override fun onCreate() {
        super.onCreate()
        CrashHandler.init(this)
        Thread {
            runCatching { TemporaryStorageBudget.cleanupInstalledApks(this) }
            runCatching { TemporaryStorageBudget.trimReaders(File(cacheDir, "remote_reader_cache"), startup = false) }
        }.start()
        BackgroundNotificationCoordinator.initialize(this)
        SilentContentSyncManager.initialize(this)
        XpAccountCache.initialize(this)
        // Canal exclusivo para avisos de nova versão do APK. A PWA nunca é inscrita neste tópico.
        runCatching {
            com.google.firebase.messaging.FirebaseMessaging.getInstance()
                .subscribeToTopic("android_app_updates")
        }.onFailure { error ->
            android.util.Log.w("MICRhemaApplication", "Não foi possível inscrever o Android em atualizações", error)
        }
    }
}
