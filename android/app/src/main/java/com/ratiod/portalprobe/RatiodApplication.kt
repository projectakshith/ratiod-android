package com.ratiod.portalprobe

import android.app.Application
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.AppUpdater
import com.ratiod.portalprobe.data.NativeBackend
import com.ratiod.portalprobe.data.Notifications
import com.ratiod.portalprobe.data.Storage
import com.ratiod.portalprobe.logic.AcademicCalendar

class RatiodApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Storage.init(this)
        com.ratiod.portalprobe.ui.common.Haptics.init(this)
        AcademicCalendar.load(this)
        Notifications.init(this)
        AppUpdater.init(this)
        NativeBackend.init(this)
        AppState.init(this)
    }
}
