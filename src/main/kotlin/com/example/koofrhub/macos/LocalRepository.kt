package com.example.koofrhub.macos

import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image as SkiaImage
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object LocalRepository {
    val homeDir: File
        get() = File(System.getProperty("user.home"))

    val downloadsDir: File
        get() = File(homeDir, "Downloads").apply { mkdirs() }

    val stagingDir: File
        get() = File(downloadsDir, "Staging").apply { mkdirs() }

    val printQueueDir: File
        get() = File(downloadsDir, "Print-Queue").apply { mkdirs() }

    val documentsDir: File
        get() = File(homeDir, "Documents").apply { mkdirs() }

    val desktopDir: File
        get() = File(homeDir, "Desktop").apply { mkdirs() }

    val picturesDir: File
        get() = File(homeDir, "Pictures").apply { mkdirs() }

    val recycleBinDir: File
        get() = File(homeDir, "Library/Application Support/KoofrHubMac/RecycleBin").apply { mkdirs() }

    fun ensureDefaultFolders() {
        stagingDir.mkdirs()
        printQueueDir.mkdirs()
        recycleBinDir.mkdirs()
    }

    fun defaultPins(): List<PinnedItem> = listOf(
        PinnedItem("pin_staging", "Staging", StorageSource.LOCAL, "", "", stagingDir.absolutePath, "", true),
        PinnedItem("pin_printq", "Print-Queue", StorageSource.LOCAL, "", "", printQueueDir.absolutePath, "", true),
        PinnedItem("pin_downloads", "Downloads", StorageSource.LOCAL, "", "", downloadsDir.absolutePath, "", true),
        PinnedItem("pin_documents", "Documents", StorageSource.LOCAL, "", "", documentsDir.absolutePath, "", true),
        PinnedItem("pin_desktop", "Desktop", StorageSource.LOCAL, "", "", desktopDir.absolutePath, "", true)
    )

    fun storageSpace(): Pair<Long, Long> {
        return runCatching {
            val root = homeDir
            root.totalSpace to root.usableSpace
        }.getOrDefault(0L to 0L)
    }

    fun list(folderPath: String, showHidden: Boolean = false): List<FileNode> {
        val dir = File(folderPath)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.filter { showHidden || !it.name.startsWith(".") }
            ?.map { toNode(it) }
            .orEmpty()
    }

    fun toNode(file: File): FileNode {
        val isAppBundle = file.isDirectory && file.name.endsWith(".app", ignoreCase = true)
        return FileNode(
            id = "local|${file.absolutePath}",
            source = StorageSource.LOCAL,
            accountId = "",
            mountName = "",
            path = file.absolutePath,
            name = file.name,
            isDir = file.isDirectory && !isAppBundle,
            sizeBytes = if (file.isFile) file.length() else 0L,
            lastModifiedMs = file.lastModified()
        )
    }

    fun createFolder(parentPath: String, name: String): File {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Folder name cannot be empty." }
        val target = File(parentPath, cleanName)
        if (!target.exists() && !target.mkdirs()) error("Could not create folder '$cleanName'.")
        return target
    }

    fun rename(path: String, newName: String): File {
        val src = File(path)
        val cleanName = newName.trim()
        require(cleanName.isNotEmpty()) { "Name cannot be empty." }
        val dst = File(src.parentFile, cleanName)
        if (dst.exists()) error("An item named '$cleanName' already exists.")
        if (!src.renameTo(dst)) error("Rename failed for '${src.name}'.")
        return dst
    }

    fun batchRename(files: List<FileNode>, prefix: String, suffix: String, findText: String, replaceText: String, addNumber: Boolean): Int {
        var count = 0
        files.forEachIndexed { idx, node ->
            val src = File(node.path)
            if (!src.exists()) return@forEachIndexed
            val base = if (node.isDir) node.name else node.name.substringBeforeLast('.')
            val ext = if (node.isDir || !node.name.contains('.')) "" else ".${node.name.substringAfterLast('.')}"
            var nextBase = if (findText.isNotEmpty()) base.replace(findText, replaceText) else base
            nextBase = "$prefix$nextBase$suffix${if (addNumber) String.format(Locale.US, "_%02d", idx + 1) else ""}"
            val dstName = "$nextBase$ext".trim()
            if (dstName.isNotEmpty() && dstName != node.name) {
                val dst = File(src.parentFile, dstName)
                if (!dst.exists() && src.renameTo(dst)) count++
            }
        }
        return count
    }

    fun deleteRecursively(path: String) {
        val f = File(path)
        if (!f.exists()) return
        val ok = if (f.isDirectory) f.deleteRecursively() else f.delete()
        if (!ok) error("Could not delete '${f.name}'.")
    }

    fun moveToRecycleBin(path: String): TrashEntry {
        recycleBinDir.mkdirs()
        val src = File(path)
        if (!src.exists()) error("File not found: ${src.name}")
        val trashId = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val target = File(recycleBinDir, trashId)
        val size = computeSize(src)
        val moved = src.renameTo(target)
        if (!moved) {
            if (src.isDirectory) src.copyRecursively(target, overwrite = true) else src.copyTo(target, overwrite = true)
            if (src.isDirectory) src.deleteRecursively() else src.delete()
        }
        return TrashEntry(
            trashId = trashId,
            originalPath = src.absolutePath,
            fileName = src.name,
            isDir = target.isDirectory,
            sizeBytes = size,
            deletedAtMs = System.currentTimeMillis()
        )
    }

    fun restoreFromRecycleBin(entry: TrashEntry): File {
        val trashed = File(recycleBinDir, entry.trashId)
        if (!trashed.exists()) error("Item no longer exists in Recycle Bin.")
        val orig = File(entry.originalPath)
        orig.parentFile?.mkdirs()
        val finalDst = if (orig.exists()) {
            val base = orig.nameWithoutExtension
            val ext = if (entry.isDir || orig.extension.isBlank()) "" else ".${orig.extension}"
            File(orig.parentFile, "${base}_restored$ext")
        } else orig
        val ok = trashed.renameTo(finalDst)
        if (!ok) {
            if (trashed.isDirectory) trashed.copyRecursively(finalDst, overwrite = true) else trashed.copyTo(finalDst, overwrite = true)
            if (trashed.isDirectory) trashed.deleteRecursively() else trashed.delete()
        }
        return finalDst
    }

    fun deleteTrashItem(entry: TrashEntry) {
        val trashed = File(recycleBinDir, entry.trashId)
        if (trashed.exists()) {
            if (trashed.isDirectory) trashed.deleteRecursively() else trashed.delete()
        }
    }

    fun copyInto(srcFile: File, dstDir: File, targetName: String = srcFile.name): File {
        dstDir.mkdirs()
        val dst = File(dstDir, targetName)
        if (srcFile.isDirectory) srcFile.copyRecursively(dst, overwrite = true) else srcFile.copyTo(dst, overwrite = true)
        return dst
    }

    fun computeSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun compressToZip(sources: List<File>, destZipFile: File): File {
        destZipFile.parentFile?.mkdirs()
        ZipOutputStream(BufferedOutputStream(FileOutputStream(destZipFile))).use { zos ->
            val buf = ByteArray(16384)
            sources.forEach { src ->
                if (!src.exists()) return@forEach
                val baseParent = src.parentFile?.absolutePath ?: ""
                src.walkTopDown().forEach { f ->
                    val rel = f.absolutePath.removePrefix(baseParent).trimStart('/')
                    if (f.isDirectory) {
                        if (rel.isNotEmpty()) {
                            zos.putNextEntry(ZipEntry("$rel/"))
                            zos.closeEntry()
                        }
                    } else if (f.isFile && f.absolutePath != destZipFile.absolutePath) {
                        zos.putNextEntry(ZipEntry(rel))
                        BufferedInputStream(FileInputStream(f)).use { bis ->
                            var read: Int
                            while (bis.read(buf).also { read = it } != -1) {
                                zos.write(buf, 0, read)
                            }
                        }
                        zos.closeEntry()
                    }
                }
            }
        }
        return destZipFile
    }

    fun extractZip(zipFile: File, targetDir: File): Int {
        targetDir.mkdirs()
        val canonicalTarget = targetDir.canonicalPath + File.separator
        var extracted = 0
        val buf = ByteArray(16384)
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(targetDir, entry.name)
                if (!outFile.canonicalPath.startsWith(canonicalTarget) && outFile.canonicalPath != targetDir.canonicalPath) {
                    error("Unsafe ZIP entry path blocked: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                        var read: Int
                        while (zis.read(buf).also { read = it } != -1) {
                            bos.write(buf, 0, read)
                        }
                    }
                    extracted++
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return extracted
    }

    fun checksum(file: File, algorithm: String): String {
        val md = MessageDigest.getInstance(algorithm)
        val buf = ByteArray(32768)
        FileInputStream(file).use { input ->
            var read: Int
            while (input.read(buf).also { read = it } != -1) {
                md.update(buf, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun shouldEnterSearchDir(dir: File, showHidden: Boolean): Boolean {
        val name = dir.name
        if (!showHidden && name.startsWith(".")) return false
        if (name in setOf("Library", "Applications", ".Trash", "node_modules", ".git")) return false
        if (name.endsWith(".app", ignoreCase = true) || name.endsWith(".photoslibrary", ignoreCase = true)) return false
        return true
    }

    fun searchFiles(query: String, showHidden: Boolean = false, limit: Int = 200): List<FileNode> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return emptyList()
        val root = homeDir
        if (!root.exists()) return emptyList()
        val matches = mutableListOf<FileNode>()
        root.walkTopDown()
            .onEnter { dir -> shouldEnterSearchDir(dir, showHidden) }
            .forEach { file ->
                if (file.absolutePath == root.absolutePath) return@forEach
                val name = file.name
                if (!showHidden && name.startsWith(".")) return@forEach
                if (name.lowercase(Locale.ROOT).contains(q)) {
                    matches.add(toNode(file))
                }
            }
        return matches.sortedWith(
            compareByDescending<FileNode> { it.name.lowercase(Locale.ROOT) == q }
                .thenByDescending { it.name.lowercase(Locale.ROOT).startsWith(q) }
                .thenByDescending { it.isDir }
                .thenByDescending { it.lastModifiedMs }
        ).take(limit)
    }

    fun scanCategory(category: LibraryCategory, limit: Int = 250): List<FileNode> {
        val roots = listOf(desktopDir, documentsDir, downloadsDir, picturesDir, File(homeDir, "Movies"), File(homeDir, "Music"))
            .filter { it.exists() && it.isDirectory }
        val matches = mutableListOf<FileNode>()
        for (r in roots) {
            r.walkTopDown()
                .onEnter { dir -> shouldEnterSearchDir(dir, showHidden = false) }
                .filter { it.isFile }
                .forEach { file ->
                    val node = toNode(file)
                    val ok = when (category) {
                        LibraryCategory.IMAGES -> node.isImage
                        LibraryCategory.VIDEOS -> node.isVideo
                        LibraryCategory.AUDIO -> node.isAudio
                        LibraryCategory.DOCUMENTS -> node.isOfficeDoc || node.isPdf || node.extension in setOf("txt", "md", "log")
                        LibraryCategory.DMGS -> node.isInstaller
                        LibraryCategory.ARCHIVES -> node.isAnyArchive
                        LibraryCategory.RECENT -> true
                    }
                    if (ok) matches.add(node)
                }
        }
        return matches.sortedByDescending { it.lastModifiedMs }.take(limit)
    }

    fun analyzeStorage(): StorageAnalysisReport {
        val (total, free) = storageSpace()
        val used = (total - free).coerceAtLeast(0L)
        val catBytes = mutableMapOf<LibraryCategory, Long>()
        val catCount = mutableMapOf<LibraryCategory, Int>()
        val allFiles = mutableListOf<FileNode>()

        val scanRoots = listOf(desktopDir, documentsDir, downloadsDir, picturesDir, File(homeDir, "Movies"), File(homeDir, "Music"))
            .filter { it.exists() }
        for (root in scanRoots) {
            root.walkTopDown()
                .onEnter { dir -> shouldEnterSearchDir(dir, showHidden = false) }
                .filter { it.isFile }
                .forEach { f ->
                    val node = toNode(f)
                    allFiles.add(node)
                    val cat = when {
                        node.isImage -> LibraryCategory.IMAGES
                        node.isVideo -> LibraryCategory.VIDEOS
                        node.isAudio -> LibraryCategory.AUDIO
                        node.isOfficeDoc || node.isPdf || node.extension in setOf("txt", "md", "log") -> LibraryCategory.DOCUMENTS
                        node.isInstaller -> LibraryCategory.DMGS
                        node.isAnyArchive -> LibraryCategory.ARCHIVES
                        else -> null
                    }
                    if (cat != null) {
                        catBytes[cat] = (catBytes[cat] ?: 0L) + node.sizeBytes
                        catCount[cat] = (catCount[cat] ?: 0) + 1
                    }
                }
        }

        val stats = listOf(
            LibraryCategory.IMAGES, LibraryCategory.VIDEOS, LibraryCategory.AUDIO,
            LibraryCategory.DOCUMENTS, LibraryCategory.ARCHIVES, LibraryCategory.DMGS
        ).map { StorageCategoryStat(it, catBytes[it] ?: 0L, catCount[it] ?: 0) }
            .sortedByDescending { it.bytes }

        val largest = allFiles.sortedByDescending { it.sizeBytes }.take(50)

        val sizeGroups = allFiles.filter { it.sizeBytes >= 10_240L && it.sizeBytes <= 250L * 1024L * 1024L }
            .groupBy { it.sizeBytes }
            .values
            .filter { it.size >= 2 }
            .take(60)

        val duplicates = mutableListOf<DuplicateGroup>()
        sizeGroups.forEach { sameSize ->
            val byHash = sameSize.groupBy { node ->
                runCatching { checksum(File(node.path), "SHA-256") }.getOrDefault("")
            }
            byHash.forEach { (hash, list) ->
                if (hash.isNotBlank() && list.size >= 2) {
                    duplicates.add(DuplicateGroup(hash.take(10), list.first().sizeBytes, list))
                }
            }
        }

        return StorageAnalysisReport(
            totalBytes = total,
            freeBytes = free,
            usedBytes = used,
            categories = stats,
            largestFiles = largest,
            duplicateGroups = duplicates.sortedByDescending { it.sizeEach * it.files.size }.take(25),
            scannedCount = allFiles.size
        )
    }

    fun loadMacApplications(): List<MacAppInfo> {
        val appDirs = listOf(
            File("/Applications") to false,
            File(homeDir, "Applications") to false,
            File("/System/Applications") to true
        )
        val out = mutableListOf<MacAppInfo>()
        for ((dir, isSys) in appDirs) {
            if (!dir.exists() || !dir.isDirectory) continue
            dir.listFiles()?.filter { it.isDirectory && it.name.endsWith(".app", ignoreCase = true) }?.forEach { appBundle ->
                val name = appBundle.name.removeSuffix(".app")
                val plist = File(appBundle, "Contents/Info.plist")
                val plistText = if (plist.exists() && plist.length() < 200_000L) {
                    runCatching { plist.readText(Charsets.UTF_8) }.getOrDefault("")
                } else ""
                val version = Regex("<key>CFBundleShortVersionString</key>\\s*<string>([^<]+)</string>")
                    .find(plistText)?.groupValues?.getOrNull(1).orEmpty()
                val bundleId = Regex("<key>CFBundleIdentifier</key>\\s*<string>([^<]+)</string>")
                    .find(plistText)?.groupValues?.getOrNull(1) ?: name
                val iconName = Regex("<key>CFBundleIconFile</key>\\s*<string>([^<]+)</string>")
                    .find(plistText)?.groupValues?.getOrNull(1).orEmpty()
                val icnsFile = if (iconName.isNotBlank()) {
                    val norm = if (iconName.endsWith(".icns", true)) iconName else "$iconName.icns"
                    File(appBundle, "Contents/Resources/$norm").takeIf { it.exists() }
                } else {
                    File(appBundle, "Contents/Resources").listFiles()?.firstOrNull { it.extension.equals("icns", true) }
                }
                val iconBmp = if (icnsFile != null) {
                    runCatching { SkiaImage.makeFromEncoded(icnsFile.readBytes()).toComposeImageBitmap() }.getOrNull()
                } else null

                out += MacAppInfo(
                    appName = name,
                    bundleId = bundleId,
                    versionName = version,
                    appPath = appBundle.absolutePath,
                    sizeBytes = 0L,
                    isSystem = isSys,
                    icon = iconBmp
                )
            }
        }
        return out.sortedWith(compareBy<MacAppInfo> { it.isSystem }.thenBy { it.appName.lowercase(Locale.ROOT) })
    }
}
