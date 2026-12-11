package com.rizadb.ui.onboarding

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.rizadb.core.ShizukuStatus
import com.rizadb.core.shizukuStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku

class ShizukuViewModel(app: Application) : AndroidViewModel(app) {

    private val _status = MutableStateFlow(shizukuStatus(app))
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, _ -> refresh() }
    private val binderReceived = Shizuku.OnBinderReceivedListener { refresh() }
    private val binderDead = Shizuku.OnBinderDeadListener { refresh() }

    init {
        runCatching {
            Shizuku.addRequestPermissionResultListener(permissionListener)
            Shizuku.addBinderReceivedListenerSticky(binderReceived)
            Shizuku.addBinderDeadListener(binderDead)
        }
    }

    fun refresh() {
        _status.value = shizukuStatus(getApplication())
    }

    fun requestPermission() {
        runCatching {
            if (shizukuStatus(getApplication()) == ShizukuStatus.READY) return
            Shizuku.requestPermission(REQUEST_CODE)
        }
        refresh()
    }

    override fun onCleared() {
        runCatching {
            Shizuku.removeRequestPermissionResultListener(permissionListener)
            Shizuku.removeBinderReceivedListener(binderReceived)
            Shizuku.removeBinderDeadListener(binderDead)
        }
        super.onCleared()
    }

    companion object {
        const val REQUEST_CODE = 1001
    }
}
