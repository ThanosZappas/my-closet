package com.mycloset

import android.app.Application
import android.content.Context
import com.mycloset.data.OutfitRepository
import com.mycloset.data.PhotoStorage
import com.mycloset.data.PlaceRepository
import com.mycloset.data.SettingsRepository
import com.mycloset.data.WeatherRepository
import com.mycloset.data.db.AppDatabase
import com.mycloset.ui.theme.Fonts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Hand-wired dependencies; the app is small enough not to need a DI framework. */
class AppContainer(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val database = AppDatabase.create(context)
    val photos = PhotoStorage(context)
    val outfits = OutfitRepository(database.outfitDao(), photos)
    val settings = SettingsRepository(context)
    val places = PlaceRepository(context, database.placeDao())
    val weather = WeatherRepository(context, settings, places, scope)
}

class MyClosetApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        Fonts.init(assets)
        container = AppContainer(this)
        container.scope.launch {
            // Deletes that were never undone, and photos of abandoned edits.
            container.outfits.purgeDeleted()
            container.outfits.cleanOrphanPhotos()
        }
    }
}

val Context.container: AppContainer get() = (applicationContext as MyClosetApp).container
