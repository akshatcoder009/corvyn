package com.kio.corvyn

import android.app.Application
import com.kio.corvyn.data.CorvynPrefs
import com.kio.corvyn.gesture.GMotionCoordinator
import com.kio.corvyn.hider.HiderEngine
import com.kio.corvyn.security.SecurityManager
import com.kio.corvyn.service.AutoHideScheduler
import com.kio.corvyn.service.FolderWatchManager
import com.kio.corvyn.service.QuickHideService
import com.kio.corvyn.util.LauncherIconController

class CorvynApplication : Application() {

    lateinit var prefs: CorvynPrefs
        private set
    lateinit var hiderEngine: HiderEngine
        private set
    lateinit var securityManager: SecurityManager
        private set
    lateinit var folderWatchManager: FolderWatchManager
        private set
    lateinit var gMotionCoordinator: GMotionCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = CorvynPrefs(this)
        hiderEngine = HiderEngine(this, prefs)
        securityManager = SecurityManager(prefs)
        folderWatchManager = FolderWatchManager(prefs, hiderEngine)
        gMotionCoordinator = GMotionCoordinator(this, prefs, hiderEngine, securityManager)
        AutoHideScheduler.registerScreenReceiver(this, prefs)
        gMotionCoordinator.registerScreenReceiver()
        LauncherIconController.syncLauncherIcon(this, prefs.current)
        QuickHideService.syncWithState(this, prefs.current)
        gMotionCoordinator.syncSensors()
        if (prefs.current.isHidden && prefs.current.autoHideNewFiles) {
            hiderEngine.hideNewAdditionsAsync()
        }
    }

    companion object {
        @Volatile
        lateinit var instance: CorvynApplication
            private set
    }
}
