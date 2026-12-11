package com.rizadb

import android.app.Application
import com.rizadb.core.ShizukuShellExecutor
import com.rizadb.data.SettingsStore
import com.rizadb.data.TweakRepository

class RizApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val shell = ShizukuShellExecutor()
        ServiceLocator.shell = shell
        ServiceLocator.tweaks = TweakRepository(shell)
        ServiceLocator.settings = SettingsStore(this)
    }
}
