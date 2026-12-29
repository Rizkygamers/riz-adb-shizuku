package com.rizadb.ui.tweak

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rizadb.domain.Tweak
import com.rizadb.ui.theme.ClayCard
import com.rizadb.ui.theme.ClayIconBadge
import com.rizadb.ui.theme.ClayPill
import kotlin.math.abs

@Composable
fun TweakScreen(modifier: Modifier = Modifier) {
    val vm: TweakViewModel = viewModel()
    val states by vm.states.collectAsStateWithLifecycle()
    val busyId by vm.busyId.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val refreshModes by vm.refreshModes.collectAsStateWithLifecycle()
    val activeHz by vm.activeHz.collectAsStateWithLifecycle()
    val lockedHz by vm.lockedHz.collectAsStateWithLifecycle()
    val games by vm.games.collectAsStateWithLifecycle()
    val gamePkg by vm.gamePkg.collectAsStateWithLifecycle()
    val gameDownscale by vm.gameDownscale.collectAsStateWithLifecycle()
    val gameFps by vm.gameFps.collectAsStateWithLifecycle()
    val gameBusy by vm.gameBusy.collectAsStateWithLifecycle()
    val gameStatus by vm.gameStatus.collectAsStateWithLifecycle()
    val gameAngle by vm.gameAngle.collectAsStateWithLifecycle()
    val gameDriver by vm.gameDriver.collectAsStateWithLifecycle()

    var section by rememberSaveable { mutableIntStateOf(0) }
    var activeOnly by rememberSaveable { mutableStateOf(false) }

    // Presets on Dashboard change tweaks behind this screen; re-read state each time it is shown.
    LaunchedEffect(Unit) { vm.refreshAll() }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        val msg = message ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        vm.consumeMessage()
    }

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClayPill("Global", section == 0, { section = 0 }, Modifier.weight(1f))
                    ClayPill("Game", section == 1, { section = 1 }, Modifier.weight(1f))
                    ClayPill("Layar", section == 2, { section = 2 }, Modifier.weight(1f))
                }
            }
            when (section) {
                0 -> item {
                    ClayCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ClayIconBadge(Icons.Filled.Tune)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Tweak Sistem", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${vm.tweaks.size} tweak · ${states.count { it.value }} aktif",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = vm::resetAll, enabled = busyId == null) {
                                Text("Reset semua")
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Tampilkan yang aktif saja",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(checked = activeOnly, onCheckedChange = { activeOnly = it })
                        }
                        Spacer(Modifier.height(6.dp))
                        val visibleTweaks = if (activeOnly) vm.tweaks.filter { states[it.id] == true } else vm.tweaks
                        if (visibleTweaks.isEmpty()) {
                            Text(
                                "Belum ada tweak yang aktif.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        visibleTweaks.forEachIndexed { index, tweak ->
                            if (index > 0) {
                                HorizontalDivider(
                                    Modifier.padding(vertical = 10.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                            TweakRow(
                                tweak = tweak,
                                checked = states[tweak.id] ?: false,
                                busy = busyId == tweak.id,
                                onChange = { vm.setTweak(tweak, it) },
                            )
                        }
                    }
                }
                1 -> item {
                    GameModeCard(
                        games = games,
                        selected = gamePkg,
                        downscale = gameDownscale,
                        fpsCap = gameFps,
                        busy = gameBusy,
                        status = gameStatus,
                        onSelect = vm::selectGame,
                        onDownscale = vm::setGameDownscale,
                        onFps = vm::setGameFps,
                        onApply = vm::applyGameMode,
                        onReset = vm::resetGameMode,
                        onHoldBackground = vm::holdGameInBackground,
                        onReleaseBackground = vm::releaseGameBackground,
                        onAotCompile = vm::compileGameAot,
                        onAotVerify = vm::verifyGameAot,
                        onAotReset = vm::resetGameAot,
                        angle = gameAngle,
                        driver = gameDriver,
                        onAngle = vm::setGameAngle,
                        onDriver = vm::setGameDriver,
                    )
                }
                else -> item {
                    RefreshRateCard(
                        modes = refreshModes,
                        activeHz = activeHz,
                        lockedHz = lockedHz,
                        onLock = vm::lockRefresh,
                        onReset = vm::resetRefresh,
                        onForceMax = vm::forceMaxDisplayMode,
                        onClearMode = vm::clearDisplayMode,
                    )
                }
            }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        )
    }
}

@Composable
private fun TweakRow(
    tweak: Tweak,
    checked: Boolean,
    busy: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tweak.name, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(
                tweak.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            tweak.warning?.let {
                Spacer(Modifier.height(4.dp))
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val tags = buildList {
                if (tweak.transient) add("Sementara · hilang saat reboot")
                if (!tweak.statusReadable) add("Status diingat per sesi")
            }
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    tags.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        if (busy) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}

@Composable
private fun CardHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ClayIconBadge(icon, tint = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RefreshRateCard(
    modes: List<Int>,
    activeHz: Float,
    lockedHz: Int?,
    onLock: (Int) -> Unit,
    onReset: () -> Unit,
    onForceMax: () -> Unit,
    onClearMode: () -> Unit,
) {
    ClayCard(Modifier.fillMaxWidth()) {
        CardHeader(Icons.Filled.Smartphone, "Kunci Refresh Rate", "Aktif: ${activeHz.toInt()} Hz" + (lockedHz?.let { " · dikunci $it Hz" } ?: ""))
        Spacer(Modifier.height(14.dp))
        if (modes.isEmpty()) {
            Text("Mode refresh rate tidak terdeteksi di perangkat ini.", style = MaterialTheme.typography.bodySmall)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                modes.forEach { hz ->
                    FilterChip(
                        selected = lockedHz == hz,
                        onClick = { onLock(hz) },
                        label = { Text("$hz Hz") },
                    )
                }
            }
            TextButton(onClick = onReset) { Text("Reset ke default") }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onForceMax) { Text("Paksa Panel Maks") }
            TextButton(onClick = onClearMode) { Text("Lepas") }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Paksa Panel = kunci mode tampilan ke refresh tertinggi via cmd display (lebih kuat dari min/peak).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Nama setting bisa berbeda di tiap ROM (mis. HyperOS). Mengunci rate tinggi menambah pemakaian baterai.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.tertiary,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameModeCard(
    games: List<GameOption>,
    selected: String?,
    downscale: Float,
    fpsCap: Int,
    busy: Boolean,
    status: String?,
    onSelect: (String) -> Unit,
    onDownscale: (Float) -> Unit,
    onFps: (Int) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
    onHoldBackground: () -> Unit,
    onReleaseBackground: () -> Unit,
    onAotCompile: () -> Unit,
    onAotVerify: () -> Unit,
    onAotReset: () -> Unit,
    angle: Boolean,
    driver: Boolean,
    onAngle: (Boolean) -> Unit,
    onDriver: (Boolean) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val selectedLabel = games.firstOrNull { it.pkg == selected }?.label ?: (selected ?: "Pilih game")
    val scales = listOf(0f, 0.5f, 0.6f, 0.65f, 0.7f, 0.8f, 0.9f)
    val fpsOptions = listOf(0, 30, 60, 90, 120)

    ClayCard(Modifier.fillMaxWidth()) {
        CardHeader(
            Icons.Filled.SportsEsports,
            "Game Mode (per-app)",
            "Downscale, batas FPS, latar & driver per game",
        )
        Spacer(Modifier.height(14.dp))

        Box {
            OutlinedButton(
                onClick = { menuOpen = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = games.isNotEmpty(),
            ) {
                Text(
                    selectedLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text("▾")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                games.forEach { game ->
                    DropdownMenuItem(
                        text = { Text("${game.label}  ·  ${game.pkg}") },
                        onClick = { menuOpen = false; onSelect(game.pkg) },
                    )
                }
            }
        }

        if (games.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Tidak ada app berkategori game terdeteksi di perangkat ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
            return@ClayCard
        }

        Spacer(Modifier.height(14.dp))
        Text("Downscale", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            scales.forEach { value ->
                FilterChip(
                    selected = abs(downscale - value) < 0.001f,
                    onClick = { onDownscale(value) },
                    label = { Text(if (value == 0f) "Off" else "${value}x") },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("Batas FPS", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            fpsOptions.forEach { value ->
                FilterChip(
                    selected = fpsCap == value,
                    onClick = { onFps(value) },
                    label = { Text(if (value == 0) "Bawaan" else "$value") },
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = onApply, enabled = !busy) { Text("Terapkan") }
            OutlinedButton(onClick = onReset, enabled = !busy) { Text("Reset") }
            if (busy) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }

        val badges = gameConfigBadges(status)
        if (badges.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                badges.forEach { badge ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            badge,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        } else status?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(14.dp))
        Text("Optimasi Latar & AOT", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(onClick = onHoldBackground, enabled = !busy) { Text("Tahan di Latar") }
            TextButton(onClick = onReleaseBackground, enabled = !busy) { Text("Lepas") }
        }
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onAotCompile, enabled = !busy) { Text("Compile AOT") }
            OutlinedButton(onClick = onAotVerify, enabled = !busy) { Text("Verify AOT") }
            TextButton(onClick = onAotReset, enabled = !busy) { Text("Reset AOT") }
        }
        Text(
            "Tahan di Latar = doze whitelist + standby active + background allow (anti-dibunuh). " +
                "Compile AOT pre-compile game ke native (kurangi jank/loading), Verify lebih ringan; keduanya jalan di latar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.tertiary,
        )

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(14.dp))
        Text("Driver Grafis", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        DriverSwitch(
            title = "Force ANGLE",
            desc = "GLES game lewat ANGLE (di atas Vulkan). Uji per-game: kadang lebih lancar, kadang lebih berat.",
            checked = angle,
            enabled = !busy,
            onChange = onAngle,
        )
        DriverSwitch(
            title = "Game Driver",
            desc = "Driver GPU updatable (developer). Sering tidak didukung chipset MediaTek — bisa jadi no-op.",
            checked = driver,
            enabled = !busy,
            onChange = onDriver,
        )
        Text(
            "Force ANGLE berlaku setelah game dibuka ulang. Jangan pakai \"paksa semua app\" — bisa bikin gagal boot.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.tertiary,
        )

        Spacer(Modifier.height(6.dp))
        Text(
            "Downscale baru aktif setelah game dibuka ulang. FPS 0 = ikut refresh layar; " +
                "untuk 90/120 pilih refresh tertinggi di tab Layar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.tertiary,
        )
    }
}

/**
 * Parses `cmd game list-configs` output ([Name:pkg Modes: {1=[Game Mode:1,Scaling:0.7,
 * Use Angle:false,Fps:60,...], ...}]) into short badges. Picks the first mode with a
 * custom value, since `cmd game set` writes the default (standard) mode.
 */
private fun gameConfigBadges(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    val blocks = Regex("\\[Game Mode:(\\d+),Scaling:([-0-9.]+),Use Angle:(true|false),Fps:(\\d+)")
        .findAll(raw).map { it.groupValues }.toList()
    if (blocks.isEmpty()) return emptyList()
    val b = blocks.firstOrNull {
        (it[2].toFloatOrNull() ?: -1f) > 0f || (it[4].toIntOrNull() ?: 0) > 0 || it[3] == "true"
    } ?: blocks.first()
    val scaling = b[2].toFloatOrNull()
    val angle = b[3] == "true"
    val fps = b[4].toIntOrNull() ?: 0
    return listOf(
        if (scaling != null && scaling > 0f) "Downscale ${b[2]}x" else "Downscale off",
        if (fps > 0) "FPS $fps" else "FPS bawaan",
        if (angle) "ANGLE on" else "ANGLE off",
    )
}

@Composable
private fun DriverSwitch(
    title: String,
    desc: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(12.dp))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
    Spacer(Modifier.height(8.dp))
}
