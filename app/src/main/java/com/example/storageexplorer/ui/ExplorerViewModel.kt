package com.example.storageexplorer.ui

import android.app.Application
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.storageexplorer.data.FileItem
import com.example.storageexplorer.data.FileOps
import com.example.storageexplorer.data.Prefs
import com.example.storageexplorer.data.SortKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class Clipboard(val paths: List<String>, val cut: Boolean)

class ExplorerViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    val root: File = Environment.getExternalStorageDirectory()

    var currentDir by mutableStateOf(root); private set
    var items by mutableStateOf<List<FileItem>>(emptyList()); private set
    var selection by mutableStateOf<Set<String>>(emptySet()); private set
    var clipboard by mutableStateOf<Clipboard?>(null); private set
    var busy by mutableStateOf(false); private set
    var searching by mutableStateOf(false); private set
    var showHidden by mutableStateOf(prefs.showHidden); private set
    var sortKey by mutableStateOf(prefs.sortKey); private set
    var sortAsc by mutableStateOf(prefs.sortAsc); private set

    var message by mutableStateOf<String?>(null)
    var query by mutableStateOf("")
    var editing by mutableStateOf<File?>(null)

    private var loadJob: Job? = null
    private val folderSizes = ConcurrentHashMap<String, Long>()

    val visible: List<FileItem>
        get() = if (query.isBlank()) items else items.filter { it.name.contains(query, ignoreCase = true) }

    val canGoUp: Boolean
        get() = currentDir.absolutePath != root.absolutePath && currentDir.parentFile != null

    init {
        refresh()
    }

    // ---- navigation -------------------------------------------------------

    fun refresh() {
        loadJob?.cancel()
        val dir = currentDir
        val hidden = showHidden
        val key = sortKey
        val asc = sortAsc
        loadJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { FileOps.list(dir, hidden, key, asc, folderSizes) }
            items = result
            val paths = result.mapTo(HashSet()) { it.path }
            selection = selection.filterTo(HashSet()) { it in paths }

            // Folders have no size of their own: add up their contents, then re-sort.
            if (key == SortKey.SIZE) {
                val pending = result.filter { it.isDir && !it.sizeKnown }
                for (folder in pending) {
                    val total = withContext(Dispatchers.IO) { FileOps.sizeOf(folder.file) }
                    ensureActive()
                    folderSizes[folder.path] = total
                    items = FileOps.sort(
                        items.map {
                            if (it.path == folder.path) it.copy(size = total, sizeKnown = true) else it
                        },
                        key,
                        asc
                    )
                }
            }
        }
    }

    fun navigate(dir: File) {
        if (!dir.isDirectory) {
            message = "Folder not available"
            return
        }
        currentDir = dir
        selection = emptySet()
        query = ""
        searching = false
        refresh()
    }

    fun goUp() {
        if (canGoUp) currentDir.parentFile?.let { navigate(it) }
    }

    fun startSearch() { searching = true }

    fun stopSearch() {
        searching = false
        query = ""
    }

    // ---- selection --------------------------------------------------------

    fun toggle(item: FileItem) {
        selection = if (item.path in selection) selection - item.path else selection + item.path
    }

    fun selectAll() { selection = visible.map { it.path }.toSet() }

    fun clearSelection() { selection = emptySet() }

    fun selectedItems(): List<FileItem> = items.filter { it.path in selection }

    // ---- clipboard --------------------------------------------------------

    fun copySelected() = stage(cut = false)

    fun cutSelected() = stage(cut = true)

    private fun stage(cut: Boolean) {
        val paths = selectedItems().map { it.path }
        if (paths.isEmpty()) return
        clipboard = Clipboard(paths, cut)
        selection = emptySet()
        message = "${paths.size} item(s) ready to ${if (cut) "move" else "copy"}"
    }

    fun cancelClipboard() { clipboard = null }

    fun paste() {
        val cb = clipboard ?: return
        val dest = currentDir
        clipboard = null
        runOp {
            cb.paths.forEach { p ->
                val f = File(p)
                if (cb.cut) FileOps.move(f, dest) else FileOps.copy(f, dest)
            }
            "Done: ${cb.paths.size} item(s)"
        }
    }

    // ---- file operations --------------------------------------------------

    fun deleteSelected() {
        val files = selectedItems().map { it.file }
        selection = emptySet()
        runOp {
            val ok = files.count { it.deleteRecursively() }
            "Deleted $ok of ${files.size}"
        }
    }

    fun rename(item: FileItem, newName: String) {
        selection = emptySet()
        runOp {
            val target = File(item.file.parentFile, newName)
            when {
                newName.contains('/') -> "Invalid name"
                target.exists() -> "\"$newName\" already exists"
                item.file.renameTo(target) -> "Renamed"
                else -> "Rename failed"
            }
        }
    }

    fun createFolder(name: String) {
        val dir = currentDir
        runOp {
            val f = File(dir, name)
            when {
                name.contains('/') -> "Invalid name"
                f.exists() -> "Already exists"
                f.mkdirs() -> "Folder created"
                else -> "Could not create folder"
            }
        }
    }

    fun createFile(name: String) {
        val dir = currentDir
        runOp {
            val f = File(dir, name)
            when {
                name.contains('/') -> "Invalid name"
                f.exists() -> "Already exists"
                f.createNewFile() -> "File created"
                else -> "Could not create file"
            }
        }
    }

    fun zipSelected(name: String) {
        val files = selectedItems().map { it.file }
        val dir = currentDir
        selection = emptySet()
        val fileName = if (name.endsWith(".zip", ignoreCase = true)) name else "$name.zip"
        runOp {
            val out = FileOps.uniqueFile(dir, fileName)
            FileOps.zip(files, out)
            "Created ${out.name}"
        }
    }

    fun extract(zip: File, toFolder: Boolean) {
        val parent = zip.parentFile ?: currentDir
        runOp {
            val dest = if (toFolder) FileOps.uniqueFile(parent, zip.nameWithoutExtension) else parent
            val n = FileOps.unzip(zip, dest)
            "Extracted $n file(s)"
        }
    }

    // ---- settings ---------------------------------------------------------

    fun setSort(key: SortKey) {
        sortKey = key
        prefs.sortKey = key
        refresh()
    }

    fun toggleAsc() {
        sortAsc = !sortAsc
        prefs.sortAsc = sortAsc
        refresh()
    }

    fun updateShowHidden(value: Boolean) {
        showHidden = value
        prefs.showHidden = value
        refresh()
    }

    // ---- helpers ----------------------------------------------------------

    private fun runOp(work: () -> String) {
        viewModelScope.launch {
            busy = true
            try {
                message = withContext(Dispatchers.IO) { work() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Error: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                busy = false
                folderSizes.clear() // contents may have changed
                refresh()
            }
        }
    }
}
