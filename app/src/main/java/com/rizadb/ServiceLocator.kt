package com.rizadb

import com.rizadb.core.ShellExecutor
import com.rizadb.data.SettingsStore
import com.rizadb.data.TweakRepository

/** App-wide singletons, wired in [RizApp]. Avoids pulling in a DI framework. */
object ServiceLocator {
    lateinit var shell: ShellExecutor
    lateinit var tweaks: TweakRepository
    lateinit var settings: SettingsStore
}
