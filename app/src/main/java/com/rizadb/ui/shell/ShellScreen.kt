package com.rizadb.ui.shell

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun ShellScreen(modifier: Modifier = Modifier) {
    val vm: ShellViewModel = viewModel()
    val history by vm.history.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()

    var riskAcknowledged by rememberSaveable { mutableStateOf(false) }
    var pendingCommand by remember { mutableStateOf<String?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }

    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    fun outputText(): String = vm.output.joinToString("\n")

    fun requestRun(raw: String) {
        val cmd = raw.trim()
        if (cmd.isEmpty()) return
        if (vm.needsConfirm(cmd)) {
            pendingCommand = cmd
        } else {
            vm.reuse(cmd)
            vm.run()
        }
    }

    fun shareOutput() {
        val text = outputText()
        if (text.isEmpty()) return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(
            Intent.createChooser(send, "Bagikan output")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!riskAcknowledged) {
            RiskBanner(onAcknowledge = { riskAcknowledged = true })
        }

        // Output panel
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (vm.output.isEmpty()) {
                Text(
                    text = "Belum ada output. Tulis perintah lalu tekan tombol Run.",
                    modifier = Modifier.padding(16.dp),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val listState = rememberLazyListState()
                LaunchedEffect(vm.output.size) {
                    listState.animateScrollToItem(vm.output.lastIndex)
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(vm.output) { line ->
                        Text(
                            text = line,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Exit code + duration footer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val code = vm.exitCode
            Text(
                text = when {
                    vm.running -> "Menjalankan..."
                    code != null -> "exit $code"
                    else -> "Siap"
                },
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    vm.running -> MaterialTheme.colorScheme.onSurfaceVariant
                    code == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    code == 0 -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.error
                }
            )
            vm.durationMs?.let {
                Text(
                    text = "$it ms",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Utility actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { clipboard.setText(AnnotatedString(outputText())) },
                enabled = vm.output.isNotEmpty()
            ) { Icon(Icons.Filled.ContentCopy, contentDescription = "Salin output") }
            IconButton(
                onClick = vm::clearOutput,
                enabled = vm.output.isNotEmpty()
            ) { Icon(Icons.Filled.DeleteSweep, contentDescription = "Bersihkan output") }
            IconButton(
                onClick = { shareOutput() },
                enabled = vm.output.isNotEmpty()
            ) { Icon(Icons.Filled.Share, contentDescription = "Bagikan output") }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { showSaveDialog = true },
                enabled = vm.command.isNotBlank()
            ) { Icon(Icons.Filled.StarBorder, contentDescription = "Simpan favorit") }
        }

        // Command input
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = vm.command,
                onValueChange = vm::onCommandChange,
                modifier = Modifier.weight(1f),
                enabled = !vm.running,
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                placeholder = { Text("settings get global disable_hw_overlays") }
            )
            if (vm.running) {
                FilledIconButton(onClick = vm::stop) {
                    Icon(Icons.Filled.Stop, contentDescription = "Stop")
                }
            } else {
                FilledIconButton(
                    onClick = { requestRun(vm.command) },
                    enabled = vm.command.isNotBlank()
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Run")
                }
            }
        }

        // Favorites
        if (favorites.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Favorit",
                        style = MaterialTheme.typography.titleSmall
                    )
                    LazyRow(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(favorites, key = { it.first }) { fav ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AssistChip(
                                    onClick = { requestRun(fav.second) },
                                    label = {
                                        Text(
                                            text = fav.first,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 160.dp)
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Star,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                )
                                IconButton(onClick = { vm.removeFavorite(fav.first) }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Hapus ${fav.first}"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // History
        if (history.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Riwayat",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = vm::clearHistory) { Text("Bersihkan") }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(history, key = { it }) { item ->
                            AssistChip(
                                onClick = { vm.reuse(item) },
                                label = {
                                    Text(
                                        text = item,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.widthIn(max = 220.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Destructive command confirmation
    pendingCommand?.let { cmd ->
        AlertDialog(
            onDismissRequest = { pendingCommand = null },
            title = { Text("Konfirmasi perintah berisiko") },
            text = {
                Text(
                    text = "Perintah ini berpotensi destruktif dan tidak bisa dibatalkan:\n\n$cmd",
                    fontFamily = FontFamily.Monospace
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingCommand = null
                    vm.reuse(cmd)
                    vm.run()
                }) { Text("Jalankan") }
            },
            dismissButton = {
                TextButton(onClick = { pendingCommand = null }) { Text("Batal") }
            }
        )
    }

    // Save favorite dialog
    if (showSaveDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Simpan favorit") },
            text = {
                Column {
                    Text(
                        text = vm.command,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        singleLine = true,
                        label = { Text("Nama") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            vm.saveFavorite(name, vm.command)
                            showSaveDialog = false
                        }
                    }
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun RiskBanner(onAcknowledge: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Peringatan risiko",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Exec Cmd menjalankan perintah shell dengan hak akses shell (UID 2000), " +
                        "bukan root. Perintah yang salah bisa menghapus data atau merusak sistem. " +
                        "Pastikan kamu tahu efek tiap perintah.",
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(
                    onClick = onAcknowledge,
                    modifier = Modifier.padding(top = 4.dp)
                ) { Text("Mengerti") }
            }
        }
    }
}
