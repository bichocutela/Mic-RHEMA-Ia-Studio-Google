package com.aistudio.micrhema

import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TemporaryStorageBudgetTest {
    @get:Rule val folder = TemporaryFolder()
    @Test fun installedVersionsOnlyAreRemoved() {
        assertTrue(TemporaryStorageBudget.installedApk("mic", 1270, "mic", 1269))
        assertTrue(TemporaryStorageBudget.installedApk("mic", 1270, "mic", 1270))
        assertFalse(TemporaryStorageBudget.installedApk("mic", 1270, "mic", 1271))
        assertFalse(TemporaryStorageBudget.installedApk("mic", 1270, "foreign", 1269))
    }
    @Test fun cacheBudgetEvictsReaderGroupAndProtectsCurrentAndUnrelatedFiles() {
        val root = folder.newFolder("remote_reader_cache")
        val old = File(root,"reader_v2_docx_ab.docx").apply { writeBytes(ByteArray(10)); setLastModified(100) }
        val unpack = File(root,"reader_unpack_v2_docx_ab").apply { mkdir(); File(this,"document.xml").writeBytes(ByteArray(10)); setLastModified(100) }
        val current = File(root,"book_v2_21.pdf").apply { writeBytes(ByteArray(10)); setLastModified(200) }
        val unrelated = File(root,"manual.pdf").apply { writeBytes(ByteArray(10)); setLastModified(50) }
        assertEquals(20L, TemporaryStorageBudget.trimReaders(root, keep=current, startup=true, maxBytes=10))
        assertFalse(old.exists()); assertFalse(unpack.exists()); assertTrue(current.exists()); assertTrue(unrelated.exists())
    }
    @Test fun activeRecentReaderIsNotEvictedWhileAppIsOpen() {
        val root = folder.newFolder()
        val active = File(root,"book_v2_1.pdf").apply { writeBytes(ByteArray(10)); setLastModified(1000) }
        assertEquals(0L,TemporaryStorageBudget.trimReaders(root,startup=false,maxBytes=0,now=2000))
        assertTrue(active.exists())
    }
}
