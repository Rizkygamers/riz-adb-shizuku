package com.rizadb

import com.rizadb.core.ShellExecutor
import com.rizadb.data.SettingsStore
import com.rizadb.data.TweakRepository
import com.rizadb.ui.dashboard.FpsReader
import kotlinx.coroutines.flow.MutableStateFlow

/** App-wide singletons, wired in [RizApp]. Avoids pulling in a DI framework. */
object ServiceLocator {
    lateinit var shell: ShellExecutor
    lateinit var tweaks: TweakRepository
    lateinit var settings: SettingsStore
    /** Shared so dashboard + overlay don't each clear SurfaceFlinger TimeStats on top of each other. */
    val fpsReader: FpsReader by lazy { FpsReader(shell) }
    /** True while [com.rizadb.ui.dashboard.FpsOverlayService] is actually showing the overlay. */
    val fpsOverlayRunning = MutableStateFlow(false)
}
