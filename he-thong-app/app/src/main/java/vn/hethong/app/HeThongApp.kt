package vn.hethong.app

import android.app.Application
import vn.hethong.app.data.SystemRepository
import vn.hethong.app.ui.metal.MetallicLightEngine

class HeThongApp : Application() {
    override fun onCreate() {
        super.onCreate()
        repo = SystemRepository(this)
        lightEngine = MetallicLightEngine(this)
    }

    companion object {
        lateinit var repo: SystemRepository
            private set
        lateinit var lightEngine: MetallicLightEngine
            private set
    }
}
