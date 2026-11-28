package hu.bbara.purefin.tv

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import hu.bbara.purefin.core.logging.PurefinLogger
import hu.bbara.purefin.tv.watchnext.WatchNextSync
import javax.inject.Inject

@HiltAndroidApp
class TvApplication : Application() {

    @Inject
    lateinit var watchNextSync: WatchNextSync

    override fun onCreate() {
        super.onCreate()
        PurefinLogger.initialize(this)
        watchNextSync.start()
    }
}
