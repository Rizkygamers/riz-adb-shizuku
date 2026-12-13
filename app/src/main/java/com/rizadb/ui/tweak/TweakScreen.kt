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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rizadb.domain.Tweak
import com.rizadb.ui.theme.ClayCard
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = vm::resetAll, enabled = busyId == null) {
                        Text("Reset semua")
                    }
                }
            }
            items(vm.tweaks, key = { it.id }) { tweak ->
                TweakCard(
                    tweak = tweak,
                    checked = states[tweak.id] ?: false,
                    busy = busyId == tweak.id,
                    onChange = { vm.setTweak(tweak, it) },
                )
            }
            item {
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
                )
            }
            item {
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
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        )
    }
}

@Composable
private fun TweakCard(
    tweak: Tweak,
    checked: Boolean,
    busy: Boolean,
    onChange: (Boolean) -> Unit,
) {
    ClayCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tweak.name, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    tweak.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.size(12.dp))
            if (busy) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                Switch(checked = checked, onCheckedChange = onChange)
            }
        }
        tweak.warning?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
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
        Text("Kunci Refresh Rate", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Aktif: ${activeHz.toInt()} Hz" + (lockedHz?.let { " · dikunci $it Hz" } ?: ""),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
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
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onForceMax) { Text("Paksa Panel Maks") }
            TextButton(onClick = onClearMode) { Text("Lepas") }
        }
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
) {
    var menuOpen by remember { mutableStateOf(false) }
    val selectedLabel = games.firstOrNull { it.pkg == selected }?.label ?: (selected ?: "Pilih game")
    val scales = listOf(0f, 0.5f, 0.6f, 0.65f, 0.7f, 0.8f, 0.9f)
    val fpsOptions = listOf(0, 30, 60, 90, 120)

    ClayCard(Modifier.fillMaxWidth()) {
        Text("Game Mode (per-app)", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Atur downscale + batas FPS khusus game lewat Game Mode Android. Launcher seperti " +
                "LeviLauncher ditolak sistem (bukan kategori game) — targetkan game-nya, bukan launcher.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))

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

        Spacer(Modifier.height(12.dp))
        Text("Downscale", style = MaterialTheme.typography.labelLarge)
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
        Text("Batas FPS", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            fpsOptions.forEach { value ->
                FilterChip(
                    selected = fpsCap == value,
                    onClick = { onFps(value) },
                    label = { Text(if (value == 0) "Bawaan" else "$value") },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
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

        status?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(Modifier.height(12.dp))
        Text("Optimasi Latar & AOT (per-game)", style = MaterialTheme.typography.labelLarge)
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

        Spacer(Modifier.height(6.dp))
        Text(
            "Downscale baru aktif setelah game dibuka ulang. FPS 0 = ikut refresh layar; " +
                "untuk 90/120 nyalakan \"Lepas Cap FPS Bawaan\" di daftar tweak.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.tertiary,
        )
    }
}
