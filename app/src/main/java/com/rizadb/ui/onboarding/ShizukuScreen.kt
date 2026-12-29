package com.rizadb.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rizadb.core.ShizukuStatus
import com.rizadb.ui.theme.ClayCard
import com.rizadb.ui.theme.ClayStatusDot

/** Onboarding when Shizuku isn't ready (PRD §5). Root-level screen. */
@Composable
fun ShizukuScreen(
    status: ShizukuStatus,
    onRequest: () -> Unit,
    onSkip: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "R",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(20.dp))
        Text("Riz ADB", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Tweak sistem tanpa root, lewat Shizuku. Aktifkan Shizuku dulu supaya perintah bisa dijalankan.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))

        ClayCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                StepRow("1", "Pasang aplikasi Shizuku dari Play Store / GitHub.")
                StepRow("2", "Aktifkan lewat Wireless Debugging (Developer options).")
                StepRow("3", "Kembali ke sini dan beri izin Shizuku.")
            }
        }

        Spacer(Modifier.height(20.dp))
        StatusPill(status)
        Spacer(Modifier.height(20.dp))

        if (status == ShizukuStatus.NOT_GRANTED) {
            Button(
                onClick = onRequest,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
            ) {
                Text("Minta izin Shizuku")
            }
        }
        if (status == ShizukuStatus.NOT_INSTALLED) {
            Button(
                onClick = onRequest,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
            ) {
                Text("Buka pengaturan Shizuku")
            }
        }
        TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) {
            Text("Lewati, jelajahi dulu")
        }
    }
}

@Composable
private fun StepRow(number: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                number,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun StatusPill(status: ShizukuStatus) {
    val ready = status == ShizukuStatus.READY
    val scheme = MaterialTheme.colorScheme
    val label = when (status) {
        ShizukuStatus.READY -> "Shizuku siap"
        ShizukuStatus.NOT_GRANTED -> "Izin Shizuku belum diberikan"
        ShizukuStatus.NOT_RUNNING -> "Shizuku belum berjalan"
        ShizukuStatus.NOT_INSTALLED -> "Shizuku belum terpasang"
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = if (ready) scheme.primaryContainer else scheme.errorContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClayStatusDot(if (ready) scheme.primary else scheme.error)
            Spacer(Modifier.width(8.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (ready) scheme.onPrimaryContainer else scheme.onErrorContainer,
            )
        }
    }
}
