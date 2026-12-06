package com.example.storageexplorer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.storageexplorer.data.Prefs
import com.example.storageexplorer.ui.AnalyzerScreen
import com.example.storageexplorer.ui.AppTheme
import com.example.storageexplorer.ui.ArchivesScreen
import com.example.storageexplorer.ui.EditorScreen
import com.example.storageexplorer.ui.ExplorerScreen
import com.example.storageexplorer.ui.ExplorerViewModel
import com.example.storageexplorer.ui.SettingsScreen
import com.example.storageexplorer.ui.ToolsViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = Prefs(this)
        setContent {
            var themeMode by remember { mutableIntStateOf(prefs.themeMode) }
            AppTheme(themeMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    StorageApp(
                        themeMode = themeMode,
                        onThemeChange = {
                            themeMode = it
                            prefs.themeMode = it
                        }
                    )
                }
            }
        }
    }
}

fun hasStorageAccess(ctx: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        listOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            .all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
    }

private fun openAllFilesSettings(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(
                android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${ctx.packageName}")
            )
        )
    } catch (e: Exception) {
        ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
    }
}

@Composable
fun StorageApp(themeMode: Int, onThemeChange: (Int) -> Unit) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(hasStorageAccess(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = hasStorageAccess(ctx) }

    if (granted) {
        MainContent(themeMode, onThemeChange)
    } else {
        PermissionScreen { granted = hasStorageAccess(ctx) }
    }
}

@Composable
private fun PermissionScreen(onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        onChanged()
    }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Filled.Folder, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text("Storage Explorer Ultimate", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "To browse, copy, move and analyze your files, the app needs access to all files on your device. " +
                "Everything stays on your device.",
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                openAllFilesSettings(ctx)
            } else {
                launcher.launch(
                    arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                )
            }
        }) { Text("Grant access") }
    }
}

private data class Tab(val label: String, val icon: ImageVector)

@Composable
private fun MainContent(themeMode: Int, onThemeChange: (Int) -> Unit) {
    val explorer: ExplorerViewModel = viewModel()
    val tools: ToolsViewModel = viewModel()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(explorer.message) {
        explorer.message?.let {
            snackbar.showSnackbar(it)
            explorer.message = null
        }
    }
    LaunchedEffect(tools.message) {
        tools.message?.let {
            snackbar.showSnackbar(it)
            tools.message = null
        }
    }
    LaunchedEffect(tab) { if (tab == 0) explorer.refresh() }

    val editing = explorer.editing
    if (editing != null) {
        EditorScreen(file = editing, onClose = {
            explorer.editing = null
            explorer.refresh()
        })
    } else {
        val tabs = listOf(
            Tab("Files", Icons.Filled.Folder),
            Tab("Analyzer", Icons.Filled.PieChart),
            Tab("Archives", Icons.Filled.Archive),
            Tab("Settings", Icons.Filled.Settings)
        )

        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
            bottomBar = {
                NavigationBar {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(t.icon, contentDescription = t.label) },
                            label = { Text(t.label) }
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                when (tab) {
                    0 -> ExplorerScreen(explorer)
                    1 -> AnalyzerScreen(tools) { dir -> explorer.navigate(dir); tab = 0 }
                    2 -> ArchivesScreen(tools) { dir -> explorer.navigate(dir); tab = 0 }
                    else -> SettingsScreen(explorer, themeMode, onThemeChange)
                }
            }
        }
    }
}
