package com.saveforlater.app

import android.app.Application
import android.content.Context
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.saveforlater.app.data.AppDatabase
import com.saveforlater.app.data.AppPreferences
import com.saveforlater.app.data.AutoSync
import com.saveforlater.app.data.Backup
import com.saveforlater.app.data.DriveApi
import com.saveforlater.app.data.DriveAuth
import com.saveforlater.app.data.SyncEngine
import com.saveforlater.app.data.SyncTracker
import com.saveforlater.app.data.Updates
import com.saveforlater.app.data.FileStore
import com.saveforlater.app.data.MetadataFetcher
import com.saveforlater.app.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Manual dependency container: the app is small enough that a DI framework would only add noise. */
class AppContainer(app: Application) {
    /** Outlives any screen, so metadata fetches finish even after the share sheet closes. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val database = AppDatabase.build(app)
    val fileStore = FileStore(app)
    val preferences = AppPreferences(app)
    val privacy = com.saveforlater.app.ui.components.PrivacyGate(preferences.appLock)
    val sync = SyncTracker(app, database)
    val backup = Backup(app, database, sync)
    val driveAuth = DriveAuth(app)
    val driveApi = DriveApi()
    val syncEngine = SyncEngine(database, fileStore, sync, driveAuth, driveApi, app)
    val repository = Repository(database, MetadataFetcher(), fileStore, appScope, app.getSharedPreferences("maintenance", Context.MODE_PRIVATE), sync)

    val autoSync = AutoSync(appScope, driveAuth, syncEngine)
    val updates = Updates(app, appScope, BuildConfig.VERSION_NAME)

    init {
        sync.onLocalChange = autoSync::changed
        // Records that existed before changes were tracked get their starting point.
        appScope.launch { runCatching { sync.baseline() } }
    }
}

class SaveForLaterApp : Application(), ImageLoaderFactory {
    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(com.saveforlater.app.util.AppText.wrap(base))
    }

    lateinit var container: AppContainer
        private set

    /** Pictures load through this loader; the GIF decoder makes animated GIFs play wherever they are shown. */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
        }
        .build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Automatic cloud sync follows whether any screen of the app is visible.
        registerActivityLifecycleCallbacks(object : android.app.Application.ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(activity: android.app.Activity) {
                if (started++ == 0) container.autoSync.enteredForeground()
            }

            override fun onActivityStopped(activity: android.app.Activity) {
                if (--started == 0) container.autoSync.leftForeground()
            }

            override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) = Unit
            override fun onActivityResumed(activity: android.app.Activity) = Unit
            override fun onActivityPaused(activity: android.app.Activity) = Unit
            override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) = Unit
            override fun onActivityDestroyed(activity: android.app.Activity) = Unit
        })
        container.appScope.launch {
            container.repository.ensureUnsorted()
            container.repository.migrateCollectionColors()
            container.repository.refreshMissingMetadata()
        }
    }
}
