package com.rizadb.ui.apps

import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Environment
import android.os.StatFs
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rizadb.ServiceLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val icon: Drawable,
)

enum class AppFilter { ALL, USER, SYSTEM }

class AppsViewModel(app: Application) : AndroidViewModel(app) {

    private val pm: PackageManager get() = getApplication<Application>().packageManager

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    private val _query = MutableStateFlow("")
    private val _filter = MutableStateFlow(AppFilter.ALL)
    private val _log = MutableStateFlow<List<String>>(emptyList())
    private val _busy = MutableStateFlow(false)
    private val _progress = MutableStateFlow(0 to 0)
    private val _message = MutableStateFlow<String?>(null)

    val query: StateFlow<String> = _query.asStateFlow()
    val filter: StateFlow<AppFilter> = _filter.asStateFlow()
    val log: StateFlow<List<String>> = _log.asStateFlow()
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    val progress: StateFlow<Pair<Int, Int>> = _progress.asStateFlow()
    val message: StateFlow<String?> = _message.asStateFlow()

    val visibleApps: StateFlow<List<AppEntry>> =
        combine(_apps, _query, _filter) { apps, q, f ->
            val key = q.trim().lowercase()
            apps.filter { entry ->
                val byFilter = when (f) {
                    AppFilter.ALL -> true
                    AppFilter.USER -> !entry.isSystem
                    AppFilter.SYSTEM -> entry.isSystem
                }
                val byQuery = key.isEmpty() ||
                    entry.label.lowercase().contains(key) ||
                    entry.packageName.lowercase().contains(key)
                byFilter && byQuery
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @Volatile
    private var cancelled = false

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            val entries = withContext(Dispatchers.IO) {
                pm.getInstalledApplications(0).map { info ->
                    AppEntry(
                        packageName = info.packageName,
                        label = runCatching { pm.getApplicationLabel(info).toString() }
                            .getOrDefault(info.packageName),
                        isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                        icon = runCatching { info.loadIcon(pm) }
                            .getOrNull() ?: ColorDrawable(android.graphics.Color.TRANSPARENT),
                    )
                }.sortedBy { it.label.lowercase() }
            }
            _apps.value = entries
        }
    }

    fun setQuery(value: String) { _query.value = value }

    fun setFilter(value: AppFilter) { _filter.value = value }

    fun setMessage(value: String?) { _message.value = value }

    private fun appendLog(line: String) {
        _log.value = (_log.value + line).takeLast(500)
    }

    suspend fun compileOne(pkg: String, mode: String) {
        val cmd = if (mode == "reset") {
            "cmd package compile --reset $pkg"
        } else {
            "cmd package compile -m $mode -f $pkg"
        }
        val res = ServiceLocator.shell.exec(cmd, 120_000L)
        appendLog("$pkg: ${if (res.ok) "ok" else "gagal"}")
    }

    suspend fun resetOne(pkg: String) {
        val res = ServiceLocator.shell.exec("cmd package compile --reset $pkg", 120_000L)
        appendLog("$pkg: ${if (res.ok) "reset ok" else "reset gagal"}")
    }

    suspend fun compileAll(mode: String, onProgress: (Int, Int, String) -> Unit = { _, _, _ -> }) {
        cancelled = false
        val targets = _apps.value.filter { !it.isSystem }
        _busy.value = true
        var done = 0
        try {
            for (app in targets) {
                if (cancelled) break
                val res = ServiceLocator.shell
                    .exec("cmd package compile -m $mode -f ${app.packageName}", 120_000L)
                done++
                appendLog("${app.packageName}: ${if (res.ok) "ok" else "gagal"}")
                _progress.value = done to targets.size
                onProgress(done, targets.size, app.label)
            }
        } finally {
            _busy.value = false
            cancelled = false
        }
    }

    fun startCompileAll(mode: String = "speed-profile") {
        if (_busy.value) return
        viewModelScope.launch { compileAll(mode) }
    }

    fun cancel() { cancelled = true }

    /** F10: returns (availableBytesBefore, availableBytesAfter). */
    suspend fun trimCaches(): Pair<Long, Long> {
        val path = Environment.getDataDirectory().path
        val before = StatFs(path).availableBytes
        ServiceLocator.shell.exec("pm trim-caches 999G", 120_000L)
        val after = StatFs(path).availableBytes
        return before to after
    }
}
