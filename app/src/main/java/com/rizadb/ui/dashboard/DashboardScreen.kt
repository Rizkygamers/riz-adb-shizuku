package com.rizadb.ui.dashboard

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rizadb.ServiceLocator
import com.rizadb.domain.Preset
import com.rizadb.domain.Presets
import com.rizadb.ui.theme.ClayCard
import com.rizadb.ui.theme.ClayIconBadge
import com.rizadb.ui.theme.ClayPill
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(modifier: Modifier = Modifier) {
    val vm: DashboardViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val activePreset by vm.activePreset.collectAsStateWithLifecycle()
    val presetBusy by vm.presetBusy.collectAsStateWithLifecycle()
    val presetMessage by vm.presetMessage.collectAsStateWithLifecycle()
    val backupMessage by vm.backupMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val overlayEnabled by ServiceLocator.fpsOverlayRunning.collectAsStateWithLifecycle()
    val overlayAlpha by ServiceLocator.settings.overlayAlpha.collectAsStateWithLifecycle(initialValue = 0.8f)
    val overlayScale by ServiceLocator.settings.overlayScale.collectAsStateWithLifecycle(initialValue = 1f)
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::importBackup)
    }

    DisposableEffect(Unit) {
        vm.setActive(true)
        onDispose { vm.setActive(false) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PresetCard(
                activePreset = activePreset,
                busy = presetBusy,
                message = presetMessage,
                onApply = vm::applyPreset,
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CpuCard(state, Modifier.weight(1f))
                RamCard(state, Modifier.weight(1f))
            }
        }

        item {
            FpsCard(
                state = state,
                overlayEnabled = overlayEnabled,
                overlayAlpha = overlayAlpha,
                overlayScale = overlayScale,
                modifier = Modifier.fillMaxWidth(),
                onOverlayAlpha = { scope.launch { ServiceLocator.settings.setOverlayAlpha(it) } },
                onOverlayScale = { scope.launch { ServiceLocator.settings.setOverlayScale(it) } },
                onResetOverlayPosition = {
                    scope.launch {
                        ServiceLocator.settings.setOverlayPosition(32, 160)
                        if (overlayEnabled) {
                            FpsOverlayService.stop(context)
                            delay(300)
                            FpsOverlayService.start(context)
                        }
                    }
                },
                onToggleOverlay = { enable ->
                    if (enable) {
                        if (Settings.canDrawOverlays(context)) {
                            FpsOverlayService.start(context)
                        } else {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    } else {
                        FpsOverlayService.stop(context)
                    }
                },
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BatteryCard(state, Modifier.weight(1f))
                GpuCard(state, Modifier.weight(1f))
            }
        }

        item {
            ClayCard(Modifier.fillMaxWidth(), padding = 12.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Refresh",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    listOf(1f, 2f, 3f, 5f).forEach { value ->
                        ClayPill(
                            text = "${value.toInt()}s",
                            selected = state.refreshSec == value,
                            onClick = { scope.launch { ServiceLocator.settings.setRefreshIntervalSec(value) } },
                        )
                    }
                }
            }
        }

        item {
            ToolsCard(
                message = backupMessage,
                onExport = vm::exportBackup,
                onImport = { importLauncher.launch(arrayOf("*/*")) },
                onCopyInfo = vm::copyDeviceInfo,
            )
        }

        item { AboutFooter() }
    }
}

@Composable
private fun ToolsCard(
    message: String?,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onCopyInfo: () -> Unit,
) {
    ClayCard(Modifier.fillMaxWidth(), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ClayIconBadge(Icons.Filled.Share, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Backup & Info", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Setelan, config game, riwayat & favorit shell.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onExport) { Text("Backup") }
            TextButton(onClick = onImport) { Text("Restore") }
            TextButton(onClick = onCopyInfo) { Text("Salin info") }
        }
        message?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun AboutFooter() {
    val context = LocalContext.current
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "dev"
    }
    ClayCard(Modifier.fillMaxWidth(), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Riz ADB v$version", style = MaterialTheme.typography.labelLarge)
                Text(
                    "Tweak tanpa root via Shizuku",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/Rizkygamers/riz-adb-shizuku"),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }) { Text("GitHub") }
        }
    }
}

@Composable
private fun PresetCard(
    activePreset: String?,
    busy: Boolean,
    message: String?,
    onApply: (Preset) -> Unit,
) {
    ClayCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ClayIconBadge(Icons.Filled.RocketLaunch, tint = MaterialTheme.colorScheme.tertiary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Mode Cepat", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Satu ketukan untuk menerapkan sekumpulan tweak.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        val rows = Presets.all.chunked(2)
        rows.forEachIndexed { index, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { preset ->
                    PresetTile(
                        preset = preset,
                        selected = activePreset == preset.id,
                        busy = busy && activePreset == preset.id,
                        enabled = !busy,
                        onClick = { onApply(preset) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            if (index != rows.lastIndex) Spacer(Modifier.height(10.dp))
        }
        Presets.all.firstOrNull { it.id == activePreset }?.let { preset ->
            Spacer(Modifier.height(12.dp))
            Text(
                preset.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (busy) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Menerapkan preset…", style = MaterialTheme.typography.bodySmall)
            }
        }
        message?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Extreme = Override Thermal (device lebih panas). Power Saving = battery saver + 60Hz.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.tertiary,
        )
    }
}

@Composable
private fun PresetTile(
    preset: Preset,
    selected: Boolean,
    busy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (selected) scheme.primaryContainer else scheme.surfaceVariant.copy(alpha = 0.65f), shape)
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) scheme.primary else scheme.outlineVariant,
                shape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column {
            Text(
                preset.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (busy) "Menerapkan…" else preset.tagline,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun InfoCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    content: @Composable ColumnScope.() -> Unit,
) {
    ClayCard(modifier, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ClayIconBadge(icon, tint = tint)
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun CpuCard(state: DashboardState, modifier: Modifier = Modifier) {
    val cpu = state.cpu
    InfoCard("CPU", Icons.Filled.Memory, modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "${cpu?.loadPercent ?: 0}%",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                "beban",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        LineChart(
            values = state.cpuHistory.map { it.toFloat() },
            modifier = Modifier.fillMaxWidth().height(40.dp),
            color = MaterialTheme.colorScheme.primary,
            max = 100f,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            cpu?.freqsMHz?.takeIf { it.isNotEmpty() }?.joinToString(" · ") { "$it" }?.let { "$it MHz" }
                ?: "Freq tidak tersedia",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RamCard(state: DashboardState, modifier: Modifier = Modifier) {
    val ram = state.ram
    InfoCard("RAM", Icons.Filled.Memory, modifier, tint = MaterialTheme.colorScheme.secondary) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val percent = if (ram != null && ram.totalGb > 0) ram.usedGb / ram.totalGb else 0f
            CircularGauge(percent = percent, modifier = Modifier.size(54.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    if (ram != null) "%.1f / %.1f GB".format(ram.usedGb, ram.totalGb) else "--",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                )
                Text(
                    if (ram != null) "Kosong %.1f GB".format(ram.freeGb) else "Kosong --",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (ram != null && ram.swapTotalGb > 0) {
                "Swap %.1f / %.1f GB".format(ram.swapUsedGb, ram.swapTotalGb)
            } else {
                "Tanpa swap/zRAM"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun BatteryCard(state: DashboardState, modifier: Modifier = Modifier) {
    val battery = state.battery
    InfoCard("Baterai", Icons.Filled.BatteryFull, modifier, tint = MaterialTheme.colorScheme.tertiary) {
        if (battery == null) {
            Text("Data baterai tidak tersedia", style = MaterialTheme.typography.bodySmall)
            return@InfoCard
        }
        Text("${battery.percent}%", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            "%.1f °C · %s".format(battery.tempC, if (battery.charging) "Mengisi" else "Dipakai"),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            "%.0f mA · %s".format(
                battery.currentMa,
                if (battery.remainingMin > 0) "~${battery.remainingMin} mnt" else "sisa --",
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        state.thermalStatus?.let { status ->
            Spacer(Modifier.height(4.dp))
            Text(
                "Thermal: ${thermalLabel(status)}",
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    status == 0 -> MaterialTheme.colorScheme.primary
                    status <= 2 -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.error
                },
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun GpuCard(state: DashboardState, modifier: Modifier = Modifier) {
    val gpu = state.gpu
    InfoCard("GPU", Icons.Filled.Speed, modifier, tint = MaterialTheme.colorScheme.secondary) {
        Text(
            gpu?.name?.takeIf { it.isNotBlank() } ?: "GPU",
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Row {
            Column(Modifier.weight(1f)) {
                Text("Clock", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(gpu?.freqMHz?.let { "$it MHz" } ?: "—", style = MaterialTheme.typography.bodyMedium)
            }
            Column(Modifier.weight(1f)) {
                Text("Beban", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(gpu?.loadPercent?.let { "$it%" } ?: "—", style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (gpu == null || (gpu.freqMHz == null && gpu.loadPercent == null)) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Metrik GPU tidak diekspos ROM ini",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun FpsCard(
    state: DashboardState,
    overlayEnabled: Boolean,
    overlayAlpha: Float,
    overlayScale: Float,
    modifier: Modifier = Modifier,
    onOverlayAlpha: (Float) -> Unit,
    onOverlayScale: (Float) -> Unit,
    onResetOverlayPosition: () -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
) {
    val fps = state.fps
    InfoCard("FPS", Icons.Filled.Speed, modifier, tint = MaterialTheme.colorScheme.tertiary) {
        if (fps == null) {
            Text("FPS tidak tersedia", style = MaterialTheme.typography.bodySmall)
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "${fps.fps.toInt()} FPS",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                Text("%.1f ms".format(fps.frameMs), style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "avg ${fps.avg.toInt()} · 1% low ${fps.oneLow.toInt()} · jank ${fps.jank}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            LineChart(
                values = state.fpsHistory,
                modifier = Modifier.fillMaxWidth().height(42.dp),
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Overlay FPS", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(checked = overlayEnabled, onCheckedChange = onToggleOverlay)
        }
        if (overlayEnabled) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Opasitas", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                Text(
                    "${(overlayAlpha * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Slider(
                value = overlayAlpha.coerceIn(0.2f, 1f),
                onValueChange = onOverlayAlpha,
                valueRange = 0.2f..1f,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ukuran", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                Text(
                    "%.1fx".format(overlayScale),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Slider(
                value = overlayScale.coerceIn(0.7f, 1.6f),
                onValueChange = onOverlayScale,
                valueRange = 0.7f..1.6f,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Geser overlay di layar untuk pindah posisi",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onResetOverlayPosition) { Text("Reset posisi") }
            }
        }
    }
}

@Composable
private fun LineChart(values: List<Float>, modifier: Modifier, color: Color, max: Float? = null) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val top = (max ?: values.maxOrNull())?.coerceAtLeast(1f) ?: 1f
        val stepX = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = index * stepX
            val y = size.height - (value / top).coerceIn(0f, 1f) * size.height
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 3f, cap = StrokeCap.Round))
    }
}

@Composable
private fun CircularGauge(percent: Float, modifier: Modifier) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val stroke = 7.dp.toPx()
        drawArc(
            color = track,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = stroke),
        )
        drawArc(
            color = accent,
            startAngle = -90f,
            sweepAngle = 360f * percent.coerceIn(0f, 1f),
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}
