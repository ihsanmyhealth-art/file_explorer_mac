package com.example.koofrhub.macos

import com.drew.imaging.ImageMetadataReader
import com.drew.metadata.exif.ExifIFD0Directory
import com.drew.metadata.exif.ExifSubIFDDirectory
import com.drew.metadata.exif.GpsDirectory
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.BasicFileAttributes
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object MediaRepository {
    private val geoCacheFile: File
        get() = File(System.getProperty("user.home"), "Library/Application Support/KoofrHubMac/photo_geo_cache.json")

    private const val MIN_VALID_EPOCH_MS = 788_918_400_000L // 1995-01-01
    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "tiff", "tif")
    private val videoExts = setOf("mp4", "mov", "m4v", "mkv", "avi", "webm")

    private val exifDateFormats = listOf(
        "yyyy:MM:dd HH:mm:ss",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy:MM:dd HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss"
    )

    private val fullTimestampRegex = Regex("""(19|20)\d{2}[-_.]?(0[1-9]|1[0-2])[-_.]?(0[1-9]|[12]\d|3[01])[-_.\sT]?([01]\d|2[0-3])[-_.]?([0-5]\d)[-_.]?([0-5]\d)""")
    private val dateOnlyRegex = Regex("""(?<!\d)((?:19|20)\d{2})[-_.]?(0[1-9]|1[0-2])[-_.]?(0[1-9]|[12]\d|3[01])(?!\d)""")

    fun loadGeoCache(): MutableMap<String, PhotoGeoRecord> {
        val f = geoCacheFile
        if (!f.exists()) return mutableMapOf()
        val raw = runCatching { f.readText(Charsets.UTF_8) }.getOrDefault("")
        return Formatters.deserializeGeoCache(raw)
    }

    fun saveGeoCache(cache: Map<String, PhotoGeoRecord>) {
        runCatching {
            geoCacheFile.parentFile?.mkdirs()
            geoCacheFile.writeText(Formatters.serializeGeoCache(cache), Charsets.UTF_8)
        }
    }

    fun cacheKeyFor(item: PhotoItem): String = "${item.localPath}|${item.sizeBytes}"

    private fun isValidDate(ms: Long): Boolean {
        val maxFuture = System.currentTimeMillis() + 86_400_000L * 2
        return ms in MIN_VALID_EPOCH_MS..maxFuture
    }

    private fun parseExifDateMs(raw: String?): Long {
        val s = raw?.trim().orEmpty()
        if (s.isBlank() || s.startsWith("0000")) return 0L
        for (pat in exifDateFormats) {
            val ms = runCatching {
                SimpleDateFormat(pat, Locale.US).apply { isLenient = false }.parse(s)?.time
            }.getOrNull()
            if (ms != null && isValidDate(ms)) return ms
        }
        return 0L
    }

    fun parseDateFromFilename(name: String): Long {
        val mFull = fullTimestampRegex.find(name)
        if (mFull != null) {
            val digits = mFull.value.filter { it.isDigit() }
            if (digits.length >= 14) {
                val yr = digits.substring(0, 4).toIntOrNull() ?: 0
                val mo = digits.substring(4, 6).toIntOrNull() ?: 0
                val dy = digits.substring(6, 8).toIntOrNull() ?: 0
                val hr = digits.substring(8, 10).toIntOrNull() ?: 0
                val mn = digits.substring(10, 12).toIntOrNull() ?: 0
                val sc = digits.substring(12, 14).toIntOrNull() ?: 0
                val ms = runCatching {
                    Calendar.getInstance().apply {
                        isLenient = false
                        set(yr, mo - 1, dy, hr, mn, sc)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                }.getOrNull()
                if (ms != null && isValidDate(ms)) return ms
            }
        }
        val mDate = dateOnlyRegex.find(name)
        if (mDate != null) {
            val yr = mDate.groupValues[1].toIntOrNull() ?: 0
            val mo = mDate.groupValues[2].toIntOrNull() ?: 0
            val dy = mDate.groupValues[3].toIntOrNull() ?: 0
            val ms = runCatching {
                Calendar.getInstance().apply {
                    isLenient = false
                    set(yr, mo - 1, dy, 12, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }.getOrNull()
            if (ms != null && isValidDate(ms)) return ms
        }
        return 0L
    }

    private fun readFileCreationMs(file: File, modifiedMs: Long): Long {
        return runCatching {
            val attrs = Files.readAttributes(file.toPath(), BasicFileAttributes::class.java)
            val created = attrs.creationTime().toMillis()
            if (isValidDate(created) && (modifiedMs <= 0L || created <= modifiedMs + 1000L)) created else 0L
        }.getOrDefault(0L)
    }

    private fun resolveDateCreated(
        cachedExifMs: Long,
        fileName: String,
        file: File,
        modifiedMs: Long
    ): Pair<Long, String> {
        if (isValidDate(cachedExifMs)) return cachedExifMs to "EXIF"
        val fromName = parseDateFromFilename(fileName)
        if (isValidDate(fromName)) return fromName to "Filename"
        val attrCreated = readFileCreationMs(file, modifiedMs)
        if (isValidDate(attrCreated)) return attrCreated to "Created"
        return modifiedMs to "Date Modified"
    }

    fun defaultMediaRoots(): List<File> = listOf(
        LocalRepository.picturesDir,
        LocalRepository.downloadsDir,
        LocalRepository.desktopDir,
        File(LocalRepository.homeDir, "Movies")
    ).filter { it.exists() && it.isDirectory }

    fun loadLocalMedia(customFolders: List<String> = emptyList()): List<PhotoItem> {
        val geoCache = loadGeoCache()
        val roots = (defaultMediaRoots() + customFolders.map(::File).filter { it.exists() && it.isDirectory })
            .distinctBy { it.canonicalPath }

        val seenPaths = mutableSetOf<String>()
        val items = mutableListOf<PhotoItem>()

        for (root in roots) {
            root.walkTopDown()
                .onEnter { dir ->
                    val n = dir.name
                    !n.startsWith(".") && !n.endsWith(".photoslibrary", true) && !n.endsWith(".app", true)
                }
                .filter { it.isFile }
                .forEach { file ->
                    val ext = file.extension.lowercase(Locale.ROOT)
                    val isImg = ext in imageExts
                    val isVid = ext in videoExts
                    if (!isImg && !isVid) return@forEach
                    val abs = file.absolutePath
                    if (!seenPaths.add(abs)) return@forEach

                    val size = file.length()
                    val modMs = file.lastModified()
                    val cached = geoCache["$abs|$size"]
                    val (resolvedMs, sourceLabel) = resolveDateCreated(
                        cachedExifMs = cached?.dateCreatedMs ?: 0L,
                        fileName = file.name,
                        file = file,
                        modifiedMs = modMs
                    )
                    val bucket = file.parentFile?.name?.takeIf { it.isNotBlank() } ?: "Pictures"

                    items += PhotoItem(
                        id = "mac_${abs.hashCode()}_$size",
                        localPath = abs,
                        name = file.name,
                        bucketName = bucket,
                        dateTakenMs = resolvedMs,
                        dateCreatedSource = sourceLabel,
                        sizeBytes = size,
                        mimeType = ActionRouter.mimeTypeFor(file),
                        isVideo = isVid,
                        isRemote = false,
                        latitude = cached?.lat,
                        longitude = cached?.lon,
                        cameraModel = cached?.camera.orEmpty()
                    )
                }
        }

        return items.sortedByDescending { it.dateTakenMs }
    }

    fun scanPhotoMetadata(
        photos: List<PhotoItem>,
        forceRescan: Boolean = false,
        onProgress: (scanned: Int, total: Int, withGps: Int) -> Unit
    ): List<PhotoItem> {
        val cache = if (forceRescan) mutableMapOf() else loadGeoCache()
        val imageItems = photos.filter { !it.isVideo && !it.isRemote }
        val total = imageItems.size
        var scanned = 0
        var withGps = 0
        var modified = false

        val updatedMap = mutableMapOf<String, PhotoItem>()
        imageItems.forEach { item ->
            scanned++
            val key = cacheKeyFor(item)
            val existing = cache[key]
            val rec = if (existing != null) {
                existing
            } else {
                val extracted = extractMetadataFromFile(File(item.localPath))
                cache[key] = extracted
                modified = true
                extracted
            }

            if (rec.lat != null && rec.lon != null) withGps++
            val finalDateMs = if (rec.dateCreatedMs > 0L) rec.dateCreatedMs else item.dateTakenMs
            val finalDateSrc = if (rec.dateCreatedMs > 0L) "EXIF" else item.dateCreatedSource
            updatedMap[item.id] = item.copy(
                latitude = rec.lat,
                longitude = rec.lon,
                cameraModel = rec.camera.ifBlank { item.cameraModel },
                dateTakenMs = finalDateMs,
                dateCreatedSource = finalDateSrc
            )

            if (scanned % 25 == 0 || scanned == total) {
                onProgress(scanned, total, withGps)
            }
        }

        if (modified) saveGeoCache(cache)

        return photos.map { updatedMap[it.id] ?: it }
            .sortedByDescending { it.dateTakenMs }
    }

    private fun extractMetadataFromFile(file: File): PhotoGeoRecord {
        if (!file.exists() || !file.canRead()) return PhotoGeoRecord(null, null)
        return runCatching {
            val metadata = ImageMetadataReader.readMetadata(file)
            val gpsDir = metadata.getFirstDirectoryOfType(GpsDirectory::class.java)
            val geo = gpsDir?.geoLocation
            val lat = geo?.latitude?.takeIf { !it.isNaN() && !(it == 0.0 && geo.longitude == 0.0) }
            val lon = geo?.longitude?.takeIf { !it.isNaN() && !(geo.latitude == 0.0 && it == 0.0) }

            val ifd0 = metadata.getFirstDirectoryOfType(ExifIFD0Directory::class.java)
            val make = ifd0?.getString(ExifIFD0Directory.TAG_MAKE).orEmpty().trim()
            val model = ifd0?.getString(ExifIFD0Directory.TAG_MODEL).orEmpty().trim()
            val cam = listOf(make, model).filter { it.isNotBlank() }.joinToString(" ")

            val subIfd = metadata.getFirstDirectoryOfType(ExifSubIFDDirectory::class.java)
            val origStr = subIfd?.getString(ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL)
                ?: subIfd?.getString(ExifSubIFDDirectory.TAG_DATETIME_DIGITIZED)
            val origMs = parseExifDateMs(origStr)

            PhotoGeoRecord(
                lat = lat,
                lon = lon,
                camera = cam,
                dateCreatedMs = origMs,
                dateSource = if (origMs > 0L) "EXIF" else ""
            )
        }.getOrDefault(PhotoGeoRecord(null, null))
    }

    fun groupAlbums(items: List<PhotoItem>): List<PhotoAlbum> {
        return items.groupBy { it.bucketName }
            .map { (bucket, list) ->
                val sorted = list.sortedByDescending { it.dateTakenMs }
                PhotoAlbum(
                    name = bucket,
                    cover = sorted.first(),
                    count = sorted.size,
                    items = sorted
                )
            }
            .sortedByDescending { it.count }
    }

    fun readExif(item: PhotoItem): PhotoExifInfo {
        var make = ""
        var model = ""
        var fNumber = ""
        var exposure = ""
        var iso = ""
        var focal = ""
        var exifDate = ""
        var lat: Double? = item.latitude
        var lon: Double? = item.longitude

        if (!item.isVideo && !item.isRemote && item.localPath.isNotBlank()) {
            runCatching {
                val metadata = ImageMetadataReader.readMetadata(File(item.localPath))
                val ifd0 = metadata.getFirstDirectoryOfType(ExifIFD0Directory::class.java)
                make = ifd0?.getString(ExifIFD0Directory.TAG_MAKE).orEmpty().trim()
                model = ifd0?.getString(ExifIFD0Directory.TAG_MODEL).orEmpty().trim()

                val subIfd = metadata.getFirstDirectoryOfType(ExifSubIFDDirectory::class.java)
                fNumber = subIfd?.getDescription(ExifSubIFDDirectory.TAG_FNUMBER).orEmpty()
                exposure = subIfd?.getDescription(ExifSubIFDDirectory.TAG_EXPOSURE_TIME).orEmpty()
                iso = subIfd?.getString(ExifSubIFDDirectory.TAG_ISO_EQUIVALENT).orEmpty()
                focal = subIfd?.getDescription(ExifSubIFDDirectory.TAG_FOCAL_LENGTH).orEmpty()
                exifDate = subIfd?.getString(ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL).orEmpty()
                    .ifBlank { subIfd?.getString(ExifSubIFDDirectory.TAG_DATETIME_DIGITIZED).orEmpty() }

                val gps = metadata.getFirstDirectoryOfType(GpsDirectory::class.java)?.geoLocation
                if (gps != null && !gps.latitude.isNaN() && !(gps.latitude == 0.0 && gps.longitude == 0.0)) {
                    lat = gps.latitude
                    lon = gps.longitude
                }
            }
        }

        val cameraStr = listOf(make, model).filter { it.isNotBlank() }.joinToString(" ")
            .ifBlank { item.cameraModel.ifBlank { "—" } }
        val settingsParts = listOfNotNull(
            fNumber.ifBlank { null },
            exposure.ifBlank { null },
            if (iso.isNotBlank()) "ISO $iso" else null,
            focal.ifBlank { null }
        )
        val srcSuffix = if (item.dateCreatedSource.isNotBlank()) " (${item.dateCreatedSource})" else ""
        val displayDate = exifDate.ifBlank { Formatters.fullDate(item.dateTakenMs) } + srcSuffix

        return PhotoExifInfo(
            fileName = item.name,
            dimensions = if (item.width > 0 && item.height > 0) "${item.width} × ${item.height}" else "—",
            sizeText = Formatters.bytes(item.sizeBytes),
            dateTaken = displayDate,
            camera = cameraStr,
            lensSettings = settingsParts.joinToString(" · ").ifBlank { "—" },
            path = if (item.isRemote) (item.sourceNode?.path ?: item.remoteUrl) else item.localPath,
            latitude = lat,
            longitude = lon
        )
    }
}
