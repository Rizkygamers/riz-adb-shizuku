package com.rizadb.ui.dashboard

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rizadb.ServiceLocator
import com.rizadb.ui.theme.ClayCard
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(modifier: Modifier = Modifier) {
    val vm: DashboardViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val overlayEnabled by ServiceLocator.fpsOverlayRunning.collectAsStateWithLifecycle()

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
            ClayCard(Modifier.fillMaxWidth()) {
                Text("Interval refresh", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1f, 2f, 3f, 5f).forEach { value ->
                        FilterChip(
                            selected = state.refreshSec == value,
                            onClick = { scope.launch { ServiceLocator.settings.setRefreshIntervalSec(value) } },
                            label = { Text("${value.toInt()} s") },
                        )
                    }
                }
            }
        }

        item { CpuCard(state) }
        item { GpuCard(state) }
        item { RamCard(state) }
        item { BatteryCard(state) }
        item {
            FpsCard(
                state = state,
                overlayEnabled = overlayEnabled,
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
    }
}

@Composable
private fun InfoCard(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    ClayCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun CpuCard(state: DashboardState) {
    val cpu = state.cpu
    InfoCard("CPU", Icons.Filled.Memory) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "${cpu?.loadPercent ?: 0}%",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f),
            )
            Text("beban total", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        LineChart(
            values = state.cpuHistory.map { it.toFloat() },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            color = MaterialTheme.colorScheme.primary,
            max = 100f,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            cpu?.freqsMHz?.takeIf { it.isNotEmpty() }?.joinToString(" · ") { "$it MHz" }
                ?: "Frekuensi tidak tersedia",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GpuCard(state: DashboardState) {
    val gpu = state.gpu
    InfoCard("GPU", Icons.Filled.Speed) {
        Text(
            gpu?.name?.takeIf { it.isNotBlank() } ?: "GPU",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(8.dp))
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
            Spacer(Modifier.height(6.dp))
            Text(
                "Metrik clock/beban GPU tidak diekspos ROM ini",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RamCard(state: DashboardState) {
    val ram = state.ram
    InfoCard("RAM", Icons.Filled.Memory) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val percent = if (ram != null && ram.totalGb > 0) ram.usedGb / ram.totalGb else 0f
            CircularGauge(percent = percent, modifier = Modifier.size(72.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    if (ram != null) "Terpakai %.1f / %.1f GB".format(ram.usedGb, ram.totalGb) else "--",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (ram != null) "Kosong %.1f GB (%.0f%%)".format(ram.freeGb, (1f - percent) * 100) else "Kosong --",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    if (ram != null && ram.swapTotalGb > 0) {
                        "Swap %.1f / %.1f GB".format(ram.swapUsedGb, ram.swapTotalGb)
                    } else {
                        "Tanpa swap/zRAM"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BatteryCard(state: DashboardState) {
    val battery = state.battery
    InfoCard("Baterai", Icons.Filled.Speed) {
        if (battery == null) {
            Text("Data baterai tidak tersedia", style = MaterialTheme.typography.bodySmall)
            return@InfoCard
        }
        Text("${battery.percent}%", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            listOf(
                "%.1f °C".format(battery.tempC),
                if (battery.charging) "Mengisi" else "Mengosongkan",
                "%.0f mA".format(battery.currentMa),
                if (battery.remainingMin > 0) "Sisa ~${battery.remainingMin} mnt" else "Sisa --",
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FpsCard(
    state: DashboardState,
    overlayEnabled: Boolean,
    onToggleOverlay: (Boolean) -> Unit,
) {
    val fps = state.fps
    InfoCard("FPS", Icons.Filled.Speed) {
        if (fps == null) {
            Text("FPS tidak tersedia", style = MaterialTheme.typography.bodySmall)
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "${fps.fps.toInt()} FPS",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f),
                )
                Text("%.1f ms".format(fps.frameMs), style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "avg ${fps.avg.toInt()} · 1% low ${fps.oneLow.toInt()} · jank ${fps.jank}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            LineChart(
                values = state.fpsHistory,
                modifier = Modifier.fillMaxWidth().height(40.dp),
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Overlay FPS", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(checked = overlayEnabled, onCheckedChange = onToggleOverlay)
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
        val stroke = 8.dp.toPx()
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
