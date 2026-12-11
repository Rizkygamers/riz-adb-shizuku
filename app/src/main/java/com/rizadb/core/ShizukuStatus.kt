package com.rizadb.core

import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

enum class ShizukuStatus { NOT_INSTALLED, NOT_RUNNING, NOT_GRANTED, READY }

private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

fun shizukuStatus(context: Context): ShizukuStatus {
    val installed = runCatching {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
    }.isSuccess
    if (!installed) return ShizukuStatus.NOT_INSTALLED

    val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    if (!running) return ShizukuStatus.NOT_RUNNING

    val granted = runCatching {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    return if (granted) ShizukuStatus.READY else ShizukuStatus.NOT_GRANTED
}
