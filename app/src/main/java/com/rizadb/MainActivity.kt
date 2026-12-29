package com.rizadb

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rizadb.core.ShizukuStatus
import com.rizadb.ui.apps.AppsScreen
import com.rizadb.ui.dashboard.DashboardScreen
import com.rizadb.ui.onboarding.ShizukuScreen
import com.rizadb.ui.onboarding.ShizukuViewModel
import com.rizadb.ui.shell.ShellScreen
import com.rizadb.ui.theme.ClayBackground
import com.rizadb.ui.theme.ClayStatusDot
import com.rizadb.ui.theme.RizTheme
import com.rizadb.ui.tweak.TweakScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { RizRoot() }
    }
}

@Composable
private fun RizRoot() {
    val shizukuVm: ShizukuViewModel = viewModel()
    val status by shizukuVm.status.collectAsStateWithLifecycle()
    val themeMode by ServiceLocator.settings.themeMode.collectAsStateWithLifecycle(initialValue = 0)
    var skipped by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    RizTheme(themeMode = themeMode) {
        ClayBackground(Modifier.fillMaxSize()) {
            if (status != ShizukuStatus.READY && !skipped) {
                ShizukuScreen(
                    status = status,
                    onRequest = shizukuVm::requestPermission,
                    onSkip = { skipped = true },
                )
            } else {
                RizMain(
                    status = status,
                    onRequest = shizukuVm::requestPermission,
                    themeMode = themeMode,
                    onCycleTheme = {
                        scope.launch { ServiceLocator.settings.setThemeMode((themeMode + 1) % 3) }
                    },
                )
            }
        }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("dashboard", "Dashboard", Icons.Filled.Dashboard),
    Tab("tweak", "Tweak", Icons.Filled.Tune),
    Tab("apps", "Aplikasi", Icons.Filled.Apps),
    Tab("shell", "Shell", Icons.Filled.Terminal),
)

@Composable
private fun RizMain(
    status: ShizukuStatus,
    onRequest: () -> Unit,
    themeMode: Int,
    onCycleTheme: () -> Unit,
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "dashboard"
    val pageLabel = tabs.firstOrNull { it.route == route }?.label ?: ""

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            RizHeader(
                pageLabel = pageLabel,
                status = status,
                themeMode = themeMode,
                onCycleTheme = onCycleTheme,
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(30.dp),
                shadowElevation = 18.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                NavigationBar(
                    containerColor = Color.Transparent,
                    tonalElevation = 0.dp,
                ) {
                    tabs.forEach { tab ->
                        val selected = route == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            ShizukuBanner(status, onRequest)
            NavHost(
                navController = navController,
                startDestination = "dashboard",
                modifier = Modifier.weight(1f),
            ) {
                composable("dashboard") { DashboardScreen() }
                composable("tweak") { TweakScreen() }
                composable("apps") { AppsScreen() }
                composable("shell") { ShellScreen() }
            }
        }
    }
}

@Composable
private fun RizHeader(
    pageLabel: String,
    status: ShizukuStatus,
    themeMode: Int,
    onCycleTheme: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "R",
                color = scheme.onPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Riz ADB", style = MaterialTheme.typography.titleMedium)
            Text(
                pageLabel,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onCycleTheme) {
            Icon(
                imageVector = when (themeMode) {
                    1 -> Icons.Filled.LightMode
                    2 -> Icons.Filled.DarkMode
                    else -> Icons.Filled.Contrast
                },
                contentDescription = when (themeMode) {
                    1 -> "Tema terang (ketuk untuk gelap)"
                    2 -> "Tema gelap (ketuk untuk ikut sistem)"
                    else -> "Tema ikut sistem (ketuk untuk terang)"
                },
                tint = scheme.onSurfaceVariant,
            )
        }
        val ready = status == ShizukuStatus.READY
        Surface(
            shape = RoundedCornerShape(50),
            color = if (ready) scheme.primaryContainer else scheme.errorContainer,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ClayStatusDot(if (ready) scheme.primary else scheme.error)
                Spacer(Modifier.width(6.dp))
                Text(
                    if (ready) "Shizuku siap" else "Shizuku off",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (ready) scheme.onPrimaryContainer else scheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
private fun ShizukuBanner(status: ShizukuStatus, onRequest: () -> Unit) {
    if (status == ShizukuStatus.READY) return
    val text = when (status) {
        ShizukuStatus.NOT_INSTALLED -> "Shizuku belum terpasang"
        ShizukuStatus.NOT_RUNNING -> "Shizuku belum berjalan"
        ShizukuStatus.NOT_GRANTED -> "Izin Shizuku belum diberikan"
        ShizukuStatus.READY -> return
    }
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.labelLarge,
            )
            if (status == ShizukuStatus.NOT_GRANTED || status == ShizukuStatus.NOT_RUNNING) {
                TextButton(onClick = onRequest) { Text("Minta izin") }
            }
        }
    }
}
