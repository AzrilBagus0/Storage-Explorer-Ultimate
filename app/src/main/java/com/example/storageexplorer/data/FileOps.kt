package com.example.storageexplorer.data

import android.webkit.MimeTypeMap
import java.io.File
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

enum class SortKey(val label: String) { NAME("Name"), SIZE("Size"), DATE("Date"), TYPE("Type") }

data class FileItem(
    val file: File,
    val isDir: Boolean,
    val size: Long,
    val modified: Long,
    /** False for a folder whose total size has not been calculated yet. */
    val sizeKnown: Boolean = true
) {
    val name: String get() = file.name
    val path: String get() = file.absolutePath
}

data class ZipEntryInfo(val name: String, val size: Long, val isDir: Boolean)

/** All blocking file operations. Call from a background dispatcher. */
object FileOps {

    fun list(
        dir: File,
        showHidden: Boolean,
        key: SortKey,
        ascending: Boolean,
        folderSizes: Map<String, Long> = emptyMap()
    ): List<FileItem> {
        val children = dir.listFiles() ?: return emptyList()
        val items = children
            .filter { showHidden || !it.name.startsWith(".") }
            .map {
                if (it.isDirectory) {
                    val known = folderSizes[it.absolutePath]
                    FileItem(it, true, known ?: 0L, it.lastModified(), sizeKnown = known != null)
                } else {
                    FileItem(it, false, it.length(), it.lastModified())
                }
            }
        return sort(items, key, ascending)
    }

    fun sort(items: List<FileItem>, key: SortKey, ascending: Boolean): List<FileItem> {
        val cmp: Comparator<FileItem> = when (key) {
            SortKey.NAME -> Comparator { a, b -> a.name.compareTo(b.name, ignoreCase = true) }
            SortKey.SIZE -> Comparator { a, b -> a.size.compareTo(b.size) }
            SortKey.DATE -> Comparator { a, b -> a.modified.compareTo(b.modified) }
            SortKey.TYPE -> Comparator { a, b ->
                val c = a.file.extension.lowercase().compareTo(b.file.extension.lowercase())
                if (c != 0) c else a.name.compareTo(b.name, ignoreCase = true)
            }
        }
        val sorted = items.sortedWith(cmp)
        val ordered = if (ascending) sorted else sorted.reversed()
        // Folders always first (sortedBy is stable).
        return ordered.sortedBy { if (it.isDir) 0 else 1 }
    }

    fun uniqueFile(dir: File, name: String): File {
        var f = File(dir, name)
        if (!f.exists()) return f
        val ext = if (name.indexOf('.') > 0) "." + name.substringAfterLast('.') else ""
        val base = if (ext.isEmpty()) name else name.removeSuffix(ext)
        var i = 1
        while (f.exists()) {
            f = File(dir, "$base ($i)$ext")
            i++
        }
        return f
    }

    private fun isInside(child: File, parent: File): Boolean =
        (child.canonicalPath + File.separator).startsWith(parent.canonicalPath + File.separator)

    fun copy(src: File, destDir: File): File {
        if (src.isDirectory && isInside(destDir, src)) throw IOException("Can't copy a folder into itself")
        val target = uniqueFile(destDir, src.name)
        if (src.isDirectory) {
            if (!target.mkdirs()) throw IOException("Can't create ${target.name}")
            src.listFiles()?.forEach { copy(it, target) }
        } else {
            src.copyTo(target)
        }
        return target
    }

    fun move(src: File, destDir: File): File {
        if (src.parentFile?.canonicalPath == destDir.canonicalPath) return src
        if (src.isDirectory && isInside(destDir, src)) throw IOException("Can't move a folder into itself")
        val target = uniqueFile(destDir, src.name)
        if (src.renameTo(target)) return target
        val copied = copy(src, destDir)
        if (!src.deleteRecursively()) throw IOException("Copied, but couldn't remove the original ${src.name}")
        return copied
    }

    fun sizeOf(f: File): Long =
        if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun zip(files: List<File>, out: File) {
        val outPath = out.canonicalPath
        ZipOutputStream(out.outputStream().buffered()).use { zos ->
            fun add(f: File, prefix: String) {
                if (f.canonicalPath == outPath) return
                val entryName = prefix + f.name
                if (f.isDirectory) {
                    zos.putNextEntry(ZipEntry("$entryName/"))
                    zos.closeEntry()
                    f.listFiles()?.forEach { add(it, "$entryName/") }
                } else {
                    zos.putNextEntry(ZipEntry(entryName))
                    f.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            files.forEach { add(it, "") }
        }
    }

    /** Extracts [zip] into [destDir]. Rejects entries that would escape [destDir] (zip-slip). */
    fun unzip(zip: File, destDir: File): Int {
        destDir.mkdirs()
        val root = destDir.canonicalPath
        var count = 0
        ZipFile(zip).use { zf ->
            for (e in zf.entries().asSequence()) {
                val out = File(destDir, e.name)
                val canonical = out.canonicalPath
                if (canonical != root && !canonical.startsWith(root + File.separator)) {
                    throw IOException("Blocked unsafe entry: ${e.name}")
                }
                if (e.isDirectory) {
                    out.mkdirs()
                } else {
                    val parent = out.parentFile
                    parent?.mkdirs()
                    val target = if (out.exists() && parent != null) uniqueFile(parent, out.name) else out
                    zf.getInputStream(e).use { input -> target.outputStream().use { o -> input.copyTo(o) } }
                    count++
                }
            }
        }
        return count
    }

    fun listZip(zip: File): List<ZipEntryInfo> =
        ZipFile(zip).use { zf ->
            zf.entries().asSequence().map { ZipEntryInfo(it.name, it.size, it.isDirectory) }.toList()
        }

    fun findArchives(root: File): List<FileItem> =
        root.walkTopDown()
            .onEnter { !java.nio.file.Files.isSymbolicLink(it.toPath()) }
            .filter { it.isFile && it.extension.equals("zip", ignoreCase = true) }
            .map { FileItem(it, false, it.length(), it.lastModified()) }
            .sortedByDescending { it.size }
            .toList()

    fun humanSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var v = bytes.toDouble()
        var i = -1
        while (v >= 1024 && i < units.lastIndex) {
            v /= 1024
            i++
        }
        return String.format(Locale.US, "%.1f %s", v, units[i])
    }

    fun formatDate(ms: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

    fun mime(f: File): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"

    private val textExt = setOf(
        "txt", "md", "json", "xml", "log", "csv", "ini", "conf", "cfg", "yml", "yaml", "toml",
        "properties", "gradle", "kts", "kt", "java", "js", "ts", "html", "htm", "css", "sh",
        "py", "c", "cpp", "h", "sql", "gitignore", "bat", "smali", "lua", "rb", "php", "go", "rs"
    )

    fun isText(f: File): Boolean = f.extension.lowercase() in textExt
}
