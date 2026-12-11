package com.rizadb

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.rizadb.ui.theme.RizTheme
import com.rizadb.ui.tweak.TweakScreen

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

    RizTheme(themeMode = themeMode) {
        if (status != ShizukuStatus.READY && !skipped) {
            ShizukuScreen(
                status = status,
                onRequest = shizukuVm::requestPermission,
                onSkip = { skipped = true },
            )
        } else {
            RizMain(status = status, onRequest = shizukuVm::requestPermission)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RizMain(status: ShizukuStatus, onRequest: () -> Unit) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "dashboard"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Riz ADB", style = MaterialTheme.typography.titleMedium)
                        Text(
                            tabs.firstOrNull { it.route == route }?.label ?: "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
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
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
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
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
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
