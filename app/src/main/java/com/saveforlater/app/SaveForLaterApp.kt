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
    val repository = Repository(database, MetadataFetcher(), fileStore, appScope, app.getSharedPreferences("maintenance", Context.MODE_PRIVATE))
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
        container.appScope.launch {
            container.repository.ensureUnsorted()
            container.repository.refreshMissingMetadata()
        }
    }
}
