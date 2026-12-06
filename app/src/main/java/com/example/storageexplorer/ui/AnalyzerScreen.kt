package com.example.storageexplorer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import com.example.storageexplorer.data.Analysis
import com.example.storageexplorer.data.Category
import com.example.storageexplorer.data.CategoryStat
import com.example.storageexplorer.data.FileItem
import com.example.storageexplorer.data.FileOps
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyzerScreen(vm: ToolsViewModel, onOpenFolder: (File) -> Unit) {
    LaunchedEffect(Unit) { if (vm.analysis == null && !vm.scanning) vm.scan() }
    var pending by remember { mutableStateOf<FileItem?>(null) }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Storage analyzer") },
            actions = {
                IconButton(onClick = { vm.scan() }, enabled = !vm.scanning) { Icon(Icons.Filled.Refresh, "Rescan") }
            }
        )
        val a = vm.analysis
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (vm.scanning) {
                item {
                    Column {
                        Text("Scanning… ${vm.scanned} files")
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            }
            if (a != null) {
                item { SummaryCard(a) }
                val scannedBytes = a.categories.values.sumOf { it.bytes }
                item { Text("By type", style = MaterialTheme.typography.titleMedium) }
                val shown = Category.entries
                    .filter { (a.categories[it]?.count ?: 0) > 0 }
                    .sortedByDescending { a.categories[it]?.bytes ?: 0L }
                items(shown) { c ->
                    CategoryRow(c, a.categories[c] ?: CategoryStat(0, 0L), scannedBytes)
                }
                item { Text("Largest files", style = MaterialTheme.typography.titleMedium) }
                items(a.largest, key = { it.path }) { f ->
                    ListItem(
                        modifier = Modifier.clickable { f.file.parentFile?.let(onOpenFolder) },
                        headlineContent = { Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            Text(
                                "${FileOps.humanSize(f.size)} • ${f.file.parent ?: ""}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingContent = {
                            IconButton(onClick = { pending = f }) { Icon(Icons.Filled.Delete, "Delete") }
                        }
                    )
                }
            }
        }
    }

    pending?.let { f ->
        ConfirmDialog(
            title = "Delete ${f.name}?",
            text = "${FileOps.humanSize(f.size)} will be removed permanently.",
            confirmLabel = "Delete",
            onConfirm = { vm.deleteLarge(f); pending = null },
            onDismiss = { pending = null }
        )
    }
}

@Composable
private fun SummaryCard(a: Analysis) {
    val used = (a.totalBytes - a.freeBytes).coerceAtLeast(0L)
    val fraction = if (a.totalBytes > 0) used.toFloat() / a.totalBytes else 0f
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Internal storage", style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
            Text("${FileOps.humanSize(used)} used of ${FileOps.humanSize(a.totalBytes)}")
            Text(
                "${FileOps.humanSize(a.freeBytes)} free • ${a.fileCount} files scanned",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CategoryRow(c: Category, stat: CategoryStat, totalBytes: Long) {
    val fraction = if (totalBytes > 0) stat.bytes.toFloat() / totalBytes else 0f
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(c.label, modifier = Modifier.weight(1f))
            Text(
                "${stat.count} files • ${FileOps.humanSize(stat.bytes)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
    }
}
