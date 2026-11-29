package id.rasi.forenprint

import android.app.Application
import id.rasi.forenprint.data.AppContainer

class ForenPrintApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.settingsRepository.applyBuildDefaultsIfNeeded()
    }
}
