package com.example.storageexplorer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.storageexplorer.data.Category
import com.example.storageexplorer.data.FileItem
import com.example.storageexplorer.data.FileOps
import com.example.storageexplorer.data.SortKey
import com.example.storageexplorer.data.categoryOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface Dlg {
    data object NewFolder : Dlg
    data object NewFile : Dlg
    data object Delete : Dlg
    data object Zip : Dlg
    data class Rename(val item: FileItem) : Dlg
    data class Archive(val item: FileItem) : Dlg
    data class Props(val item: FileItem) : Dlg
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ExplorerScreen(vm: ExplorerViewModel) {
    val ctx = LocalContext.current
    val selecting = vm.selection.isNotEmpty()
    var dlg by remember { mutableStateOf<Dlg?>(null) }
    var sortMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    BackHandler(enabled = selecting || vm.searching || vm.canGoUp) {
        when {
            selecting -> vm.clearSelection()
            vm.searching -> vm.stopSearch()
            else -> vm.goUp()
        }
    }

    fun openItem(item: FileItem) {
        when {
            item.isDir -> vm.navigate(item.file)
            item.file.extension.equals("zip", ignoreCase = true) -> dlg = Dlg.Archive(item)
            FileOps.isText(item.file) && item.size <= 2_000_000L -> vm.editing = item.file
            else -> Intents.open(ctx, item.file)
        }
    }

    fun share() {
        val files = vm.selectedItems().filter { !it.isDir }.map { it.file }
        if (files.isEmpty()) vm.message = "Select files (not folders) to share"
        else Intents.share(ctx, files)
    }

    Column(Modifier.fillMaxSize()) {
        // ---- top bar -------------------------------------------------------
        when {
            selecting -> TopAppBar(
                title = { Text("${vm.selection.size} selected") },
                navigationIcon = {
                    IconButton(onClick = { vm.clearSelection() }) { Icon(Icons.Filled.Close, "Clear selection") }
                },
                actions = {
                    IconButton(onClick = { vm.selectAll() }) { Icon(Icons.Filled.SelectAll, "Select all") }
                    IconButton(onClick = { vm.copySelected() }) { Icon(Icons.Filled.ContentCopy, "Copy") }
                    IconButton(onClick = { vm.cutSelected() }) { Icon(Icons.Filled.ContentCut, "Cut") }
                    IconButton(onClick = { dlg = Dlg.Delete }) { Icon(Icons.Filled.Delete, "Delete") }
                    Box {
                        IconButton(onClick = { moreMenu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                        DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                            if (vm.selection.size == 1) {
                                DropdownMenuItem(text = { Text("Rename") }, onClick = {
                                    moreMenu = false
                                    vm.selectedItems().firstOrNull()?.let { dlg = Dlg.Rename(it) }
                                })
                                DropdownMenuItem(text = { Text("Properties") }, onClick = {
                                    moreMenu = false
                                    vm.selectedItems().firstOrNull()?.let { dlg = Dlg.Props(it) }
                                })
                            }
                            DropdownMenuItem(text = { Text("Compress to ZIP") }, onClick = {
                                moreMenu = false
                                dlg = Dlg.Zip
                            })
                            DropdownMenuItem(text = { Text("Share") }, onClick = {
                                moreMenu = false
                                share()
                            })
                        }
                    }
                }
            )

            vm.searching -> {
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                TopAppBar(
                    title = {
                        TextField(
                            value = vm.query,
                            onValueChange = { vm.query = it },
                            placeholder = { Text("Filter this folder") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { vm.stopSearch() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close search") }
                    }
                )
            }

            else -> TopAppBar(
                title = {
                    Text(
                        if (vm.currentDir.absolutePath == vm.root.absolutePath) "Internal storage" else vm.currentDir.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    if (vm.canGoUp) {
                        IconButton(onClick = { vm.goUp() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Up") }
                    }
                },
                actions = {
                    IconButton(onClick = { vm.startSearch() }) { Icon(Icons.Filled.Search, "Search") }
                    Box {
                        IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "Sort") }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SortKey.entries.forEach { k ->
                                DropdownMenuItem(
                                    text = { Text(k.label) },
                                    leadingIcon = { if (vm.sortKey == k) Icon(Icons.Filled.Check, null) },
                                    onClick = { vm.setSort(k); sortMenu = false }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(if (vm.sortAsc) "Ascending" else "Descending") },
                                onClick = { vm.toggleAsc(); sortMenu = false }
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { moreMenu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                        DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                            DropdownMenuItem(text = { Text("New folder") }, onClick = { moreMenu = false; dlg = Dlg.NewFolder })
                            DropdownMenuItem(text = { Text("New file") }, onClick = { moreMenu = false; dlg = Dlg.NewFile })
                            DropdownMenuItem(
                                text = { Text("Show hidden files") },
                                trailingIcon = { Checkbox(checked = vm.showHidden, onCheckedChange = null) },
                                onClick = { vm.updateShowHidden(!vm.showHidden); moreMenu = false }
                            )
                            DropdownMenuItem(text = { Text("Refresh") }, onClick = { moreMenu = false; vm.refresh() })
                        }
                    }
                }
            )
        }

        // ---- quick places + breadcrumbs -----------------------------------
        val quick = remember(vm.root) {
            listOf("Download", "DCIM", "Pictures", "Documents", "Music", "Movies")
                .map { it to File(vm.root, it) }
                .filter { it.second.isDirectory }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { AssistChip(onClick = { vm.navigate(vm.root) }, label = { Text("Home") }) }
            items(quick) { (name, dir) ->
                AssistChip(onClick = { vm.navigate(dir) }, label = { Text(name) })
            }
        }

        val crumbs = remember(vm.currentDir) {
            val out = ArrayList<File>()
            var f: File? = vm.currentDir
            while (f != null) {
                out.add(0, f)
                if (f.absolutePath == vm.root.absolutePath) break
                f = f.parentFile
            }
            out
        }
        val crumbState = rememberLazyListState()
        LaunchedEffect(crumbs) { crumbState.scrollToItem(crumbs.lastIndex.coerceAtLeast(0)) }
        LazyRow(
            state = crumbState,
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = 8.dp)
        ) {
            itemsIndexed(crumbs) { i, f ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (i > 0) Text("›", color = MaterialTheme.colorScheme.outline)
                    TextButton(onClick = { vm.navigate(f) }) {
                        Text(
                            if (i == 0) "Internal" else f.name,
                            fontWeight = if (i == crumbs.lastIndex) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())

        // ---- list ----------------------------------------------------------
        val list = vm.visible
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (list.isEmpty() && !vm.busy) {
                Text(
                    if (vm.query.isNotBlank()) "No matches" else "This folder is empty",
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list, key = { it.path }) { item ->
                        val selected = item.path in vm.selection
                        FileRow(
                            item = item,
                            selected = selected,
                            selecting = selecting,
                            onClick = { if (selecting) vm.toggle(item) else openItem(item) },
                            onLong = { vm.toggle(item) }
                        )
                    }
                }
            }
        }

        // ---- paste bar -----------------------------------------------------
        vm.clipboard?.let { cb ->
            Surface(tonalElevation = 3.dp) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${cb.paths.size} item(s) to ${if (cb.cut) "move" else "copy"}",
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { vm.cancelClipboard() }) { Text("Cancel") }
                    Button(onClick = { vm.paste() }) { Text("Paste here") }
                }
            }
        }
    }

    // ---- dialogs -------------------------------------------------------------
    when (val d = dlg) {
        null -> Unit
        Dlg.NewFolder -> InputDialog("New folder", "", "Create", { vm.createFolder(it); dlg = null }, { dlg = null })
        Dlg.NewFile -> InputDialog("New file", "", "Create", { vm.createFile(it); dlg = null }, { dlg = null })
        Dlg.Zip -> InputDialog("Compress to ZIP", "archive.zip", "Compress", { vm.zipSelected(it); dlg = null }, { dlg = null })
        Dlg.Delete -> ConfirmDialog(
            title = "Delete ${vm.selection.size} item(s)?",
            text = "This can't be undone.",
            confirmLabel = "Delete",
            onConfirm = { vm.deleteSelected(); dlg = null },
            onDismiss = { dlg = null }
        )
        is Dlg.Rename -> InputDialog("Rename", d.item.name, "Rename", { vm.rename(d.item, it); dlg = null }, { dlg = null })
        is Dlg.Archive -> AlertDialog(
            onDismissRequest = { dlg = null },
            title = { Text(d.item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    TextButton(onClick = { vm.extract(d.item.file, false); dlg = null }) { Text("Extract here") }
                    TextButton(onClick = { vm.extract(d.item.file, true); dlg = null }) {
                        Text("Extract to \"${d.item.file.nameWithoutExtension}\" folder")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dlg = null }) { Text("Close") } }
        )
        is Dlg.Props -> {
            val size = produceState<Long?>(null, d.item.path) {
                value = withContext(Dispatchers.IO) { FileOps.sizeOf(d.item.file) }
            }.value
            AlertDialog(
                onDismissRequest = { dlg = null },
                title = { Text("Properties") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Name: ${d.item.name}")
                        Text("Path: ${d.item.path}")
                        Text("Type: ${if (d.item.isDir) "Folder" else d.item.file.extension.ifEmpty { "File" }}")
                        Text("Size: ${size?.let { FileOps.humanSize(it) } ?: "calculating…"}")
                        Text("Modified: ${FileOps.formatDate(d.item.modified)}")
                    }
                },
                confirmButton = { TextButton(onClick = { dlg = null }) { Text("Close") } }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(
    item: FileItem,
    selected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLong: () -> Unit
) {
    ListItem(
        modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLong),
        colors = ListItemDefaults.colors(
            containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surface
        ),
        leadingContent = {
            if (selecting) {
                Checkbox(checked = selected, onCheckedChange = null)
            } else {
                Icon(
                    iconFor(item),
                    contentDescription = null,
                    tint = if (item.isDir) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        headlineContent = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Text(
                when {
                    !item.isDir -> "${FileOps.humanSize(item.size)} • ${FileOps.formatDate(item.modified)}"
                    item.sizeKnown && item.size > 0 -> "${FileOps.humanSize(item.size)} • ${FileOps.formatDate(item.modified)}"
                    else -> FileOps.formatDate(item.modified)
                },
                maxLines = 1
            )
        }
    )
}

private fun iconFor(item: FileItem): ImageVector =
    if (item.isDir) Icons.Filled.Folder
    else when (categoryOf(item.file)) {
        Category.IMAGES -> Icons.Filled.Image
        Category.VIDEOS -> Icons.Filled.VideoFile
        Category.AUDIO -> Icons.Filled.AudioFile
        Category.ARCHIVES -> Icons.Filled.FolderZip
        Category.APPS -> Icons.Filled.Android
        else -> Icons.Filled.Description
    }
