package com.rizadb.ui.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rizadb.ui.theme.ClayCard
import kotlinx.coroutines.launch

@Composable
fun AppsScreen(modifier: Modifier = Modifier) {
    val vm: AppsViewModel = viewModel()
    val apps by vm.visibleApps.collectAsState()
    val query by vm.query.collectAsState()
    val filter by vm.filter.collectAsState()
    val busy by vm.busy.collectAsState()
    val progress by vm.progress.collectAsState()
    val log by vm.log.collectAsState()
    val message by vm.message.collectAsState()
    val scope = rememberCoroutineScope()

    var showTrimDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = vm::setQuery,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            singleLine = true,
            shape = RoundedCornerShape(22.dp),
            label = { Text("Cari aplikasi") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { vm.setQuery("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Hapus")
                    }
                }
            },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = filter == AppFilter.ALL,
                onClick = { vm.setFilter(AppFilter.ALL) },
                label = { Text("Semua") },
            )
            FilterChip(
                selected = filter == AppFilter.USER,
                onClick = { vm.setFilter(AppFilter.USER) },
                label = { Text("Pengguna") },
            )
            FilterChip(
                selected = filter == AppFilter.SYSTEM,
                onClick = { vm.setFilter(AppFilter.SYSTEM) },
                label = { Text("Sistem") },
            )
        }

        if (busy) {
            val (done, total) = progress
            LinearProgressIndicator(
                progress = { if (total == 0) 0f else done.toFloat() / total },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("$done / $total", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(onClick = vm::cancel) { Text("Batal") }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { vm.startCompileAll("speed-profile") },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Optimasi semua", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { showTrimDialog = true },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Bersihkan Cache", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Text(
                text = "Optimasi (speed-profile) mengompilasi tiap app pengguna; bisa beberapa menit & menaikkan suhu. " +
                    "Jalankan saat mengisi daya.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        message?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(apps, key = { it.packageName }) { entry ->
                AppRow(
                    entry = entry,
                    onAction = { mode ->
                        scope.launch {
                            if (mode == "reset") vm.resetOne(entry.packageName)
                            else vm.compileOne(entry.packageName, mode)
                            vm.setMessage("${entry.label}: $mode selesai")
                        }
                    },
                )
            }
        }

        if (log.isNotEmpty()) {
            Text(
                text = log.takeLast(3).joinToString("\n"),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
    }

    if (showTrimDialog) {
        AlertDialog(
            onDismissRequest = { showTrimDialog = false },
            title = { Text("Bersihkan Cache") },
            text = {
                Text(
                    "Cache semua aplikasi akan dihapus (tanpa menghapus data akun). " +
                        "Lanjutkan?",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showTrimDialog = false
                    scope.launch {
                        val (before, after) = vm.trimCaches()
                        val freedMb = (after - before).coerceAtLeast(0) / (1024.0 * 1024.0)
                        vm.setMessage("Ruang dibebaskan: %.1f MB".format(freedMb))
                    }
                }) { Text("Bersihkan") }
            },
            dismissButton = {
                TextButton(onClick = { showTrimDialog = false }) { Text("Batal") }
            },
        )
    }
}

@Composable
private fun AppRow(entry: AppEntry, onAction: (String) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val bitmap = remember(entry.icon) { entry.icon.toBitmap(64, 64).asImageBitmap() }

    ClayCard(Modifier.fillMaxWidth(), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    entry.packageName + if (entry.isSystem) "  ·  sistem" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Aksi")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("speed-profile") },
                        onClick = { menu = false; onAction("speed-profile") },
                    )
                    DropdownMenuItem(
                        text = { Text("speed") },
                        onClick = { menu = false; onAction("speed") },
                    )
                    DropdownMenuItem(
                        text = { Text("reset") },
                        onClick = { menu = false; onAction("reset") },
                    )
                }
            }
        }
    }
}
