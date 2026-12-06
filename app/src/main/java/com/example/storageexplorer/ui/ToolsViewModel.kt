package com.example.storageexplorer.ui

import android.app.Application
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.storageexplorer.data.Analysis
import com.example.storageexplorer.data.Analyzer
import com.example.storageexplorer.data.FileItem
import com.example.storageexplorer.data.FileOps
import com.example.storageexplorer.data.ZipEntryInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** State for the Analyzer and Archives tabs. */
class ToolsViewModel(app: Application) : AndroidViewModel(app) {
    private val root = Environment.getExternalStorageDirectory()

    var message by mutableStateOf<String?>(null)

    // ---- analyzer ---------------------------------------------------------
    var analysis by mutableStateOf<Analysis?>(null); private set
    var scanning by mutableStateOf(false); private set
    var scanned by mutableIntStateOf(0); private set
    private var scanJob: Job? = null

    fun scan() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            scanning = true
            scanned = 0
            try {
                analysis = Analyzer.scan(root) { scanned = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Scan failed: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                scanning = false
            }
        }
    }

    fun deleteLarge(item: FileItem) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { item.file.deleteRecursively() }
            if (ok) {
                analysis = analysis?.let { a -> a.copy(largest = a.largest.filter { it.path != item.path }) }
                message = "Deleted ${item.name}"
            } else {
                message = "Could not delete ${item.name}"
            }
        }
    }

    // ---- archives ---------------------------------------------------------
    var archives by mutableStateOf<List<FileItem>>(emptyList()); private set
    var archivesSearched by mutableStateOf(false); private set
    var findingArchives by mutableStateOf(false); private set
    var openedArchive by mutableStateOf<FileItem?>(null); private set
    var entries by mutableStateOf<List<ZipEntryInfo>>(emptyList()); private set
    var working by mutableStateOf(false); private set

    fun findArchives() {
        viewModelScope.launch {
            findingArchives = true
            try {
                archives = withContext(Dispatchers.IO) { FileOps.findArchives(root) }
                archivesSearched = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Search failed: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                findingArchives = false
            }
        }
    }

    fun openArchive(item: FileItem) {
        viewModelScope.launch {
            try {
                entries = withContext(Dispatchers.IO) { FileOps.listZip(item.file) }
                openedArchive = item
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Can't open archive: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    fun closeArchive() {
        openedArchive = null
        entries = emptyList()
    }

    fun extract(item: FileItem, toFolder: Boolean) {
        viewModelScope.launch {
            working = true
            try {
                val n = withContext(Dispatchers.IO) {
                    val parent = item.file.parentFile ?: root
                    val dest = if (toFolder) FileOps.uniqueFile(parent, item.file.nameWithoutExtension) else parent
                    FileOps.unzip(item.file, dest)
                }
                message = "Extracted $n file(s)"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Error: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                working = false
            }
        }
    }
}
