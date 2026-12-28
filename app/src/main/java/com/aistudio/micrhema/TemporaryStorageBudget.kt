package com.aistudio.micrhema

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import java.io.File

/** Only regenerable online reader files and app-owned installers; never personal downloads. */
internal object TemporaryStorageBudget {
    const val READER_MAX_BYTES = 64L * 1024 * 1024
    private val apkName = Regex("MIC-Rhema-v[a-zA-Z0-9._+-]+\\.apk", RegexOption.IGNORE_CASE)
    private val pdfName = Regex("book_v2_-?[0-9]+\\.pdf")
    private val packageName = Regex("reader_v2_(docx|epub)_[a-f0-9]+\\.(docx|epub)")
    private val unpackName = Regex("reader_unpack_v2_(docx|epub)_[a-f0-9]+")
    private val lock = Any()

    fun readerDirectory(context: Context, source: String): File =
        if (source.startsWith("https://", true) || source.startsWith("http://", true))
            File(context.cacheDir, "remote_reader_cache").apply { mkdirs() }
        else context.cacheDir

    /** On first opening a known remote URL, reuse its prior cache rather than requiring the network. */
    fun relocateKnownRemote(context: Context, destination: File) {
        if (destination.parentFile == context.cacheDir || destination.exists() || key(destination) == null) return
        val old = File(context.cacheDir, destination.name)
        if (!old.exists()) return
        if (runCatching { old.canonicalFile != File(context.cacheDir.canonicalFile, old.name) }.getOrDefault(true)) return
        old.renameTo(destination)
    }

    private fun key(file: File): String? = when {
        pdfName.matches(file.name) -> file.name
        packageName.matches(file.name) -> file.name.removePrefix("reader_").substringBeforeLast('.')
        unpackName.matches(file.name) -> file.name.removePrefix("reader_unpack_")
        else -> null
    }
    private fun size(file: File, root: File): Long {
        if (runCatching { file.canonicalFile != file.absoluteFile || !file.canonicalPath.startsWith(root.path + File.separator) }.getOrDefault(true)) return 0L
        return if (file.isFile) file.length() else file.listFiles().orEmpty().sumOf { size(it, root) }
    }
    private fun remove(file: File, root: File): Boolean {
        if (runCatching { file.canonicalFile != file.absoluteFile || !file.canonicalPath.startsWith(root.path + File.separator) }.getOrDefault(true)) return false
        if (file.isDirectory) {
            val children = file.listFiles() ?: return false
            if (!children.all { remove(it, root) }) return false
        }
        return file.delete()
    }
    fun touch(vararg files: File) { files.filter { it.exists() }.forEach { it.setLastModified(System.currentTimeMillis()) } }
    /** Strict cap at cold startup; while readers may be open, only trim older inactive groups. */
    fun trimReaders(directory: File, keep: File? = null, startup: Boolean = false,
                    maxBytes: Long = READER_MAX_BYTES, now: Long = System.currentTimeMillis()): Long = synchronized(lock) {
        val root = runCatching { directory.canonicalFile }.getOrNull() ?: return@synchronized 0L
        val groups = root.listFiles().orEmpty().filter { key(it) != null }.groupBy { key(it)!! }
        val entries = groups.entries.sortedBy { it.value.maxOf { file -> file.lastModified() } }
        var bytes = entries.sumOf { row -> row.value.sumOf { size(it, root) } }
        var freed = 0L
        for ((id, files) in entries) {
            if (bytes <= maxBytes) break
            if (keep != null && id == key(keep)) continue
            if (!startup && now - files.maxOf { it.lastModified() } < 24 * 60 * 60 * 1000L) continue
            for (file in files) {
                val before = size(file, root)
                if (remove(file, root)) { freed += before; bytes -= before }
            }
        }
        freed
    }

    fun installedApk(packageName: String, current: Long, candidatePackage: String?, candidateVersion: Long): Boolean =
        candidatePackage == packageName && candidateVersion in 1..current

    fun cleanupInstalledApks(context: Context): Long = synchronized(lock) {
        val dir = File(context.cacheDir, "updates").canonicalFile
        val current = PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0))
        var freed = 0L
        dir.listFiles().orEmpty().forEach { file ->
            if (!file.isFile || !apkName.matches(file.name) || file.canonicalFile != File(dir, file.name)) return@forEach
            val archive = runCatching { context.packageManager.getPackageArchiveInfo(file.absolutePath, 0) }.getOrNull() ?: return@forEach
            if (!installedApk(context.packageName, current, archive.packageName, PackageInfoCompat.getLongVersionCode(archive))) return@forEach
            val bytes = file.length()
            if (file.delete()) freed += bytes
        }
        freed
    }
}
