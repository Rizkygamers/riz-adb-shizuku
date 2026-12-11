package com.rizadb.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rizadb.core.ShizukuStatus
import com.rizadb.ui.theme.ClayCard

/** Onboarding when Shizuku isn't ready (PRD §5). Root-level screen. */
@Composable
fun ShizukuScreen(
    status: ShizukuStatus,
    onRequest: () -> Unit,
    onSkip: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        ) {
            Spacer(Modifier.height(48.dp))
            Text("Riz ADB", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Tweak sistem tanpa root, lewat Shizuku. Aktifkan Shizuku dulu supaya perintah bisa dijalankan.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))

            ClayCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StepRow("1", "Pasang aplikasi Shizuku dari Play Store / GitHub.")
                    StepRow("2", "Aktifkan lewat Wireless Debugging (Developer options).")
                    StepRow("3", "Kembali ke sini dan beri izin Shizuku.")
                }
            }

            Spacer(Modifier.height(24.dp))
            StatusLine(status)
            Spacer(Modifier.height(16.dp))

            if (status == ShizukuStatus.NOT_GRANTED) {
                Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) {
                    Text("Minta izin Shizuku")
                }
            }
            if (status == ShizukuStatus.NOT_INSTALLED) {
                Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) {
                    Text("Buka pengaturan Shizuku")
                }
            }
            TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) {
                Text("Lewati, jelajahi dulu")
            }
        }
    }
}

@Composable
private fun StepRow(number: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            number,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StatusLine(status: ShizukuStatus) {
    val (label, color) = when (status) {
        ShizukuStatus.READY -> "Shizuku siap" to MaterialTheme.colorScheme.primary
        ShizukuStatus.NOT_GRANTED -> "Izin Shizuku belum diberikan" to MaterialTheme.colorScheme.error
        ShizukuStatus.NOT_RUNNING -> "Shizuku belum berjalan" to MaterialTheme.colorScheme.error
        ShizukuStatus.NOT_INSTALLED -> "Shizuku belum terpasang" to MaterialTheme.colorScheme.error
    }
    Text(label, style = MaterialTheme.typography.titleSmall, color = color)
}
