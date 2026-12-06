package com.example.storageexplorer

import com.example.storageexplorer.data.FileOps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FileOpsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun humanSizeFormatsUnits() {
        assertEquals("0 B", FileOps.humanSize(0))
        assertEquals("1.0 KB", FileOps.humanSize(1024))
        assertEquals("1.5 MB", FileOps.humanSize(1_572_864))
    }

    @Test
    fun uniqueFileAddsCounter() {
        val dir = tmp.newFolder("u")
        File(dir, "a.txt").writeText("x")
        assertEquals("a (1).txt", FileOps.uniqueFile(dir, "a.txt").name)
        assertEquals("fresh.txt", FileOps.uniqueFile(dir, "fresh.txt").name)
    }

    @Test
    fun zipThenUnzipRoundTrips() {
        val src = tmp.newFolder("src")
        File(src, "a.txt").writeText("hello")
        File(src, "sub").mkdirs()
        File(src, "sub/b.txt").writeText("world")

        val zip = File(tmp.root, "out.zip")
        FileOps.zip(listOf(src), zip)

        val dest = tmp.newFolder("dest")
        val count = FileOps.unzip(zip, dest)

        assertEquals(2, count)
        assertEquals("hello", File(dest, "src/a.txt").readText())
        assertEquals("world", File(dest, "src/sub/b.txt").readText())
    }

    @Test
    fun unzipBlocksPathTraversal() {
        val zip = File(tmp.root, "evil.zip")
        ZipOutputStream(zip.outputStream()).use {
            it.putNextEntry(ZipEntry("../evil.txt"))
            it.write("x".toByteArray())
            it.closeEntry()
        }
        val dest = tmp.newFolder("safe")
        assertThrows(IOException::class.java) { FileOps.unzip(zip, dest) }
        assertTrue(!File(tmp.root, "evil.txt").exists())
    }

    @Test
    fun copyAndMoveHandleNameConflicts() {
        val a = tmp.newFolder("a")
        val b = tmp.newFolder("b")
        File(a, "f.txt").writeText("1")
        File(b, "f.txt").writeText("2")

        val copied = FileOps.copy(File(a, "f.txt"), b)
        assertEquals("f (1).txt", copied.name)

        val moved = FileOps.move(File(a, "f.txt"), b)
        assertEquals("f (2).txt", moved.name)
        assertTrue(!File(a, "f.txt").exists())
    }

    @Test
    fun cannotCopyFolderIntoItself() {
        val a = tmp.newFolder("self")
        val inner = File(a, "inner").apply { mkdirs() }
        assertThrows(IOException::class.java) { FileOps.copy(a, inner) }
    }
}
