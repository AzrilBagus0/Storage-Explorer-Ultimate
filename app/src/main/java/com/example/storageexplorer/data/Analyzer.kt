package com.example.storageexplorer.data

import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.PriorityQueue

enum class Category(val label: String) {
    IMAGES("Images"), VIDEOS("Videos"), AUDIO("Audio"), DOCUMENTS("Documents"),
    ARCHIVES("Archives"), APPS("Apps"), OTHER("Other")
}

fun categoryOf(f: File): Category = when (f.extension.lowercase()) {
    "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg", "dng", "raw" -> Category.IMAGES
    "mp4", "mkv", "avi", "mov", "webm", "3gp", "flv", "wmv", "m4v" -> Category.VIDEOS
    "mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "amr", "wma" -> Category.AUDIO
    "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "rtf", "odt", "csv", "epub" -> Category.DOCUMENTS
    "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "jar" -> Category.ARCHIVES
    "apk", "xapk", "apks", "aab" -> Category.APPS
    else -> Category.OTHER
}

data class CategoryStat(val count: Int, val bytes: Long)

data class Analysis(
    val totalBytes: Long,
    val freeBytes: Long,
    val categories: Map<Category, CategoryStat>,
    val largest: List<FileItem>,
    val fileCount: Int
)

object Analyzer {
    private const val TOP_N = 50

    suspend fun scan(root: File, onProgress: (Int) -> Unit): Analysis = withContext(Dispatchers.IO) {
        val cats = Category.entries
        val counts = IntArray(cats.size)
        val bytes = LongArray(cats.size)
        val heap = PriorityQueue<FileItem>(64, Comparator<FileItem> { a, b -> a.size.compareTo(b.size) })
        var n = 0

        val walk = root.walkTopDown().onEnter { !java.nio.file.Files.isSymbolicLink(it.toPath()) }
        for (f in walk) {
            ensureActive()
            if (!f.isFile) continue
            val size = f.length()
            val idx = categoryOf(f).ordinal
            counts[idx]++
            bytes[idx] += size
            n++
            if (heap.size < TOP_N) {
                heap.add(FileItem(f, false, size, f.lastModified()))
            } else if (size > (heap.peek()?.size ?: 0L)) {
                heap.poll()
                heap.add(FileItem(f, false, size, f.lastModified()))
            }
            if (n % 300 == 0) onProgress(n)
        }
        onProgress(n)

        val stat = StatFs(root.path)
        Analysis(
            totalBytes = stat.totalBytes,
            freeBytes = stat.availableBytes,
            categories = cats.associateWith { CategoryStat(counts[it.ordinal], bytes[it.ordinal]) },
            largest = heap.sortedByDescending { it.size },
            fileCount = n
        )
    }
}
