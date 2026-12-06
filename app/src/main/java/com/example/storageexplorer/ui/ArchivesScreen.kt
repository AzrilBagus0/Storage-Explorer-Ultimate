package com.example.storageexplorer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.storageexplorer.data.FileOps
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchivesScreen(vm: ToolsViewModel, onOpenFolder: (File) -> Unit) {
    LaunchedEffect(Unit) { if (!vm.archivesSearched && !vm.findingArchives) vm.findArchives() }
    val opened = vm.openedArchive
    BackHandler(enabled = opened != null) { vm.closeArchive() }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(opened?.name ?: "Archives", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                if (opened != null) {
                    IconButton(onClick = { vm.closeArchive() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                }
            },
            actions = {
                if (opened == null) {
                    IconButton(onClick = { vm.findArchives() }, enabled = !vm.findingArchives) {
                        Icon(Icons.Filled.Refresh, "Rescan")
                    }
                }
            }
        )
        if (vm.findingArchives || vm.working) LinearProgressIndicator(Modifier.fillMaxWidth())

        if (opened == null) {
            if (vm.archives.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (vm.findingArchives) "Looking for ZIP files…" else "No ZIP files found",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(vm.archives, key = { it.path }) { item ->
                        ListItem(
                            modifier = Modifier.clickable { vm.openArchive(item) },
                            leadingContent = { Icon(Icons.Filled.FolderZip, null) },
                            headlineContent = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = {
                                Text(
                                    "${FileOps.humanSize(item.size)} • ${item.file.parent ?: ""}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = { vm.extract(opened, false) }, enabled = !vm.working) { Text("Extract here") }
                OutlinedButton(onClick = { vm.extract(opened, true) }, enabled = !vm.working) { Text("To folder") }
                OutlinedButton(onClick = { opened.file.parentFile?.let(onOpenFolder) }) { Text("Show in Files") }
            }
            Text(
                "${vm.entries.size} entries",
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyColumn(Modifier.fillMaxSize()) {
                items(vm.entries) { e ->
                    ListItem(
                        leadingContent = { Icon(if (e.isDir) Icons.Filled.Folder else Icons.Filled.Description, null) },
                        headlineContent = { Text(e.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { if (!e.isDir) Text(FileOps.humanSize(e.size)) }
                    )
                }
            }
        }
    }
}
