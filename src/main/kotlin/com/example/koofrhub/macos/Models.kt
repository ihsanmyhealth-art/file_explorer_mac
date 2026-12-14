package com.example.koofrhub.macos

import androidx.compose.ui.graphics.ImageBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.log10
import kotlin.math.pow

enum class StorageSource {
    LOCAL,
    REMOTE,
    CATEGORY
}

enum class CloudAccountType(val label: String, val defaultPort: Int) {
    KOOFR("Koofr", 443),
    WEBDAV("WebDAV", 443),
    GOOGLE_DRIVE("Google Drive", 443),
    ONEDRIVE("OneDrive", 443),
    FTP("FTP", 21),
    FTPS("FTPS (TLS)", 21),
    SFTP("SFTP (SSH)", 22)
}

enum class CloudKind {
    KOOFR,
    GDRIVE,
    ONEDRIVE,
    DROPBOX,
    OTHER
}

enum class LibraryCategory(val label: String) {
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
    DMGS("Installers"),
    ARCHIVES("Archives"),
    RECENT("Recent")
}

enum class DesktopTab {
    HOME,
    FILES,
    PHOTOS,
    PINNED,
    TOOLS
}

enum class PhotoSubTab {
    TIMELINE,
    ALBUMS,
    MAP,
    FAVORITES,
    CLOUD
}

enum class SearchScope(val label: String) {
    FOLDER("This Folder"),
    DEVICE("Mac Home"),
    CLOUD("Cloud")
}

enum class MapLayerStyle(val label: String) {
    STREET("Street"),
    SATELLITE("Satellite"),
    TOPO("Topo")
}

enum class PhotoFilter {
    ALL,
    PHOTOS,
    VIDEOS,
    PICTURES,
    SCREENSHOTS
}

enum class DesktopViewMode {
    LIST,
    GRID
}

enum class FileTypeFilter {
    ALL,
    DOCS,
    PDF,
    IMAGES,
    VIDEOS,
    AUDIO,
    ARCHIVES,
    FOLDERS
}

enum class SortField {
    NAME,
    DATE,
    SIZE,
    KIND
}

enum class PrintMode {
    HOSTED,
    EMBEDDED
}

enum class ClipboardOp {
    COPY,
    CUT
}

data class CloudAccount(
    val id: String = UUID.randomUUID().toString().take(8),
    val type: CloudAccountType = CloudAccountType.KOOFR,
    val displayName: String = "",
    val baseUrl: String = "",
    val username: String = "",
    val secret: String = "",
    val port: Int = 443,
    val rootPath: String = "/",
    val tenant: String = "common",
    val clientId: String = "",
    val clientSecret: String = "",
    val refreshToken: String = "",
    val tokenExpiryMs: Long = 0L,
    val isEnabled: Boolean = true
) {
    val label: String
        get() = displayName.ifBlank { type.label }

    val usesItemIds: Boolean
        get() = type == CloudAccountType.GOOGLE_DRIVE || type == CloudAccountType.ONEDRIVE
}

data class RemoteRoot(
    val accountId: String,
    val mountName: String,
    val rootPathOrId: String,
    val mountId: String = "",
    val kind: CloudKind = CloudKind.OTHER,
    val isPrimary: Boolean = false
)

data class LocationRef(
    val source: StorageSource,
    val accountId: String = "",
    val mountName: String = "",
    val path: String = "/",
    val category: LibraryCategory? = null
) {
    val key: String get() = "${source.name}|$accountId|$mountName|$path|${category?.name.orEmpty()}"

    val isKoofrVirtualRoot: Boolean
        get() = source == StorageSource.REMOTE && mountName.isBlank() && path == "__mounts__"

    fun displayTitle(localDownloadsPath: String, accounts: List<CloudAccount> = emptyList()): String {
        return when (source) {
            StorageSource.CATEGORY -> category?.label ?: "Library"
            StorageSource.LOCAL -> {
                val trimmed = path.trimEnd('/')
                val home = System.getProperty("user.home").orEmpty().trimEnd('/')
                when {
                    trimmed == localDownloadsPath.trimEnd('/') -> "Downloads"
                    trimmed == home -> "Home"
                    trimmed.isEmpty() -> "Macintosh HD"
                    else -> trimmed.substringAfterLast('/')
                }
            }
            StorageSource.REMOTE -> {
                val acc = accounts.firstOrNull { it.id == accountId }
                when {
                    isKoofrVirtualRoot -> acc?.label ?: "Koofr"
                    path == "/" || path.isBlank() || path == "root" -> {
                        if (mountName.isNotBlank()) mountName else (acc?.label ?: "Cloud")
                    }
                    acc?.usesItemIds == true -> mountName.ifBlank { acc.label }
                    else -> path.trimEnd('/').substringAfterLast('/').ifBlank { acc?.label ?: "Cloud" }
                }
            }
        }
    }
}

data class FileNode(
    val id: String,
    val source: StorageSource,
    val accountId: String = "",
    val mountName: String = "",
    val path: String,
    val remoteId: String = "",
    val name: String,
    val isDir: Boolean,
    val sizeBytes: Long = 0L,
    val lastModifiedMs: Long = 0L,
    val eTag: String = "",
    val mimeType: String = "",
    val thumbnailUrl: String = "",
    val webUrl: String = ""
) {
    val extension: String
        get() = if (isDir) "" else name.substringAfterLast('.', "").lowercase(Locale.ROOT)

    val isHidden: Boolean
        get() = name.startsWith(".")

    val isOfficeDoc: Boolean
        get() = extension in setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "rtf", "csv") ||
            mimeType.startsWith("application/vnd.google-apps.")

    val isPdf: Boolean
        get() = extension == "pdf" || mimeType == "application/pdf"

    val isImage: Boolean
        get() = extension in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "heic", "heif", "dng", "tiff", "tif") ||
            mimeType.startsWith("image/")

    val isVideo: Boolean
        get() = extension in setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v") ||
            mimeType.startsWith("video/")

    val isAudio: Boolean
        get() = extension in setOf("mp3", "wav", "m4a", "flac", "ogg", "aac", "opus") ||
            mimeType.startsWith("audio/")

    val isZipArchive: Boolean
        get() = extension == "zip"

    val isAnyArchive: Boolean
        get() = extension in setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")

    val isInstaller: Boolean
        get() = extension in setOf("dmg", "pkg", "app")

    val isPrintable: Boolean
        get() = extension in setOf(
            "pdf", "png", "jpg", "jpeg", "webp", "gif", "bmp",
            "docx", "pptx", "xlsx", "xls", "txt", "md", "csv", "log"
        )

    val isGeminiFriendly: Boolean
        get() = extension in setOf(
            "pdf", "txt", "md", "csv", "tsv", "doc", "docx", "rtf", "xls", "xlsx",
            "ppt", "pptx", "png", "jpg", "jpeg", "webp", "html", "json", "xml",
            "py", "js", "kt", "java", "c", "cpp", "sql", "sh", "swift"
        )

    val kindLabel: String
        get() = when {
            isDir -> "Folder"
            mimeType == "application/vnd.google-apps.document" -> "Google Doc"
            mimeType == "application/vnd.google-apps.spreadsheet" -> "Google Sheet"
            mimeType == "application/vnd.google-apps.presentation" -> "Google Slides"
            extension == "pdf" -> "PDF"
            extension in setOf("doc", "docx", "odt", "rtf") -> "Word"
            extension in setOf("xls", "xlsx", "csv", "ods") -> "Sheet"
            extension in setOf("ppt", "pptx", "odp") -> "Slides"
            isImage -> "Image"
            isVideo -> "Video"
            isAudio -> "Audio"
            extension in setOf("txt", "md", "log") -> "Text"
            isAnyArchive -> "Archive"
            isInstaller -> "macOS Installer"
            extension.isNotBlank() -> extension.uppercase(Locale.ROOT)
            else -> "File"
        }

    fun targetFolderLocation(): LocationRef {
        return when (source) {
            StorageSource.LOCAL -> LocationRef(StorageSource.LOCAL, "", "", path)
            StorageSource.REMOTE -> LocationRef(
                StorageSource.REMOTE,
                accountId,
                mountName,
                if (remoteId.isNotBlank()) remoteId else if (path.endsWith("/")) path else "$path/"
            )
            StorageSource.CATEGORY -> LocationRef(StorageSource.LOCAL, "", "", path)
        }
    }
}

data class PhotoItem(
    val id: String,
    val localPath: String = "",
    val remoteUrl: String = "",
    val authHeader: String? = null,
    val name: String,
    val bucketName: String = "Pictures",
    val dateTakenMs: Long = 0L,
    val dateCreatedSource: String = "",
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val mimeType: String = "image/jpeg",
    val isVideo: Boolean = false,
    val isRemote: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val cameraModel: String = "",
    val sourceNode: FileNode? = null
) {
    val favoriteKey: String get() = if (isRemote) "rem|$id" else "loc|$localPath"
    val hasGps: Boolean
        get() = latitude != null && longitude != null && !(latitude == 0.0 && longitude == 0.0)
}

data class PhotoGeoRecord(
    val lat: Double?,
    val lon: Double?,
    val camera: String = "",
    val dateCreatedMs: Long = 0L,
    val dateSource: String = ""
)

data class PhotoAlbum(
    val name: String,
    val cover: PhotoItem,
    val count: Int,
    val items: List<PhotoItem>
)

data class PhotoExifInfo(
    val fileName: String,
    val dimensions: String,
    val sizeText: String,
    val dateTaken: String,
    val camera: String,
    val lensSettings: String,
    val path: String,
    val latitude: Double? = null,
    val longitude: Double? = null
)

data class PinnedItem(
    val id: String,
    val label: String,
    val source: StorageSource,
    val accountId: String = "",
    val mountName: String = "",
    val path: String,
    val remoteId: String = "",
    val isDir: Boolean
) {
    fun toLocationRef(): LocationRef = LocationRef(
        source = if (source == StorageSource.CATEGORY) StorageSource.LOCAL else source,
        accountId = accountId,
        mountName = mountName,
        path = if (remoteId.isNotBlank() && isDir) remoteId else path
    )

    fun toFileNode(): FileNode = FileNode(
        id = "pin_node|$id",
        source = source,
        accountId = accountId,
        mountName = mountName,
        path = path,
        remoteId = remoteId,
        name = label,
        isDir = isDir
    )
}

data class PendingEdit(
    val accountId: String,
    val mountName: String,
    val remotePath: String,
    val remoteId: String = "",
    val localFilePath: String,
    val baselineModifiedMs: Long,
    val baselineSize: Long,
    val remoteETag: String = "",
    val mimeType: String = "application/octet-stream"
) {
    val displayName: String get() = remotePath.trimEnd('/').substringAfterLast('/')
}

data class TrashEntry(
    val trashId: String,
    val originalPath: String,
    val fileName: String,
    val isDir: Boolean,
    val sizeBytes: Long,
    val deletedAtMs: Long
)

data class StorageCategoryStat(
    val category: LibraryCategory,
    val bytes: Long,
    val count: Int
)

data class DuplicateGroup(
    val hashShort: String,
    val sizeEach: Long,
    val files: List<FileNode>
)

data class StorageAnalysisReport(
    val totalBytes: Long,
    val freeBytes: Long,
    val usedBytes: Long,
    val categories: List<StorageCategoryStat>,
    val largestFiles: List<FileNode>,
    val duplicateGroups: List<DuplicateGroup>,
    val scannedCount: Int
)

data class MacAppInfo(
    val appName: String,
    val bundleId: String,
    val versionName: String,
    val appPath: String,
    val sizeBytes: Long,
    val isSystem: Boolean,
    val icon: ImageBitmap? = null
)

data class ClipboardState(
    val op: ClipboardOp,
    val items: List<FileNode>
)

data class BreadcrumbSegment(
    val label: String,
    val location: LocationRef
)

data class BrowserTab(
    val id: String = UUID.randomUUID().toString().take(8),
    val location: LocationRef,
    val backStack: List<LocationRef> = emptyList(),
    val rawItems: List<FileNode> = emptyList(),
    val searchActive: Boolean = false,
    val searchQuery: String = "",
    val searchScope: SearchScope = SearchScope.FOLDER,
    val globalSearchResults: List<FileNode> = emptyList(),
    val typeFilter: FileTypeFilter = FileTypeFilter.ALL,
    val inspectorNode: FileNode? = null
)

data class HubConfig(
    val printPortalUrl: String = "",
    val printMode: PrintMode = PrintMode.EMBEDDED,
    val defaultUploadAccountId: String = "",
    val defaultUploadMount: String = "",
    val viewMode: DesktopViewMode = DesktopViewMode.LIST,
    val sortField: SortField = SortField.NAME,
    val sortAscending: Boolean = true,
    val accentStyle: AccentStyle = AccentStyle.FINDER_BLUE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val mapLayerStyle: MapLayerStyle = MapLayerStyle.STREET,
    val useRecycleBin: Boolean = true,
    val showHiddenFiles: Boolean = false,
    val photoGridColumns: Int = 5
)

data class DeviceCodePrompt(
    val accountName: String,
    val userCode: String,
    val verificationUri: String,
    val status: String
)

object Formatters {
    private val dateFmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    private val dayFmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault())
    private val monthFmt = SimpleDateFormat("MMM yyyy", Locale.getDefault())
    private val fullDateFmt = SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.getDefault())

    fun bytes(size: Long): String {
        if (size <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(size.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = size / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) "$size B" else String.format(Locale.getDefault(), "%.1f %s", value, units[digitGroups])
    }

    fun date(millis: Long): String = if (millis <= 0L) "—" else dateFmt.format(Date(millis))
    fun fullDate(millis: Long): String = if (millis <= 0L) "Unknown" else fullDateFmt.format(Date(millis))
    fun monthLabel(millis: Long): String = if (millis <= 0L) "Older" else monthFmt.format(Date(millis))

    fun photoDayGroup(millis: Long): String {
        if (millis <= 0L) return "Unknown date"
        val nowDay = System.currentTimeMillis() / 86_400_000L
        val targetDay = millis / 86_400_000L
        return when {
            targetDay == nowDay -> "Today"
            targetDay == nowDay - 1L -> "Yesterday"
            else -> dayFmt.format(Date(millis))
        }
    }

    fun cloudKindFrom(name: String, typeHint: String = ""): CloudKind {
        val hay = "$name $typeHint".lowercase(Locale.ROOT)
        return when {
            "google" in hay || "gdrive" in hay -> CloudKind.GDRIVE
            "onedrive" in hay || "microsoft" in hay -> CloudKind.ONEDRIVE
            "dropbox" in hay -> CloudKind.DROPBOX
            hay.trim() == "koofr" || "device" == typeHint.lowercase(Locale.ROOT) || "primary" in hay -> CloudKind.KOOFR
            else -> CloudKind.OTHER
        }
    }

    fun serializeAccounts(accounts: List<CloudAccount>): String {
        val arr = JSONArray()
        accounts.forEach { a ->
            arr.put(
                JSONObject()
                    .put("id", a.id)
                    .put("type", a.type.name)
                    .put("displayName", a.displayName)
                    .put("baseUrl", a.baseUrl)
                    .put("username", a.username)
                    .put("secret", a.secret)
                    .put("port", a.port)
                    .put("rootPath", a.rootPath)
                    .put("tenant", a.tenant)
                    .put("clientId", a.clientId)
                    .put("clientSecret", a.clientSecret)
                    .put("refreshToken", a.refreshToken)
                    .put("tokenExpiryMs", a.tokenExpiryMs)
                    .put("isEnabled", a.isEnabled)
            )
        }
        return arr.toString()
    }

    fun deserializeAccounts(raw: String): List<CloudAccount> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val type = runCatching { CloudAccountType.valueOf(o.getString("type")) }.getOrDefault(CloudAccountType.WEBDAV)
                CloudAccount(
                    id = o.getString("id"),
                    type = type,
                    displayName = o.optString("displayName", ""),
                    baseUrl = o.optString("baseUrl", ""),
                    username = o.optString("username", ""),
                    secret = o.optString("secret", ""),
                    port = o.optInt("port", type.defaultPort),
                    rootPath = o.optString("rootPath", "/"),
                    tenant = o.optString("tenant", "common"),
                    clientId = o.optString("clientId", ""),
                    clientSecret = o.optString("clientSecret", ""),
                    refreshToken = o.optString("refreshToken", ""),
                    tokenExpiryMs = o.optLong("tokenExpiryMs", 0L),
                    isEnabled = o.optBoolean("isEnabled", true)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun serializePins(pins: List<PinnedItem>): String {
        val arr = JSONArray()
        pins.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("label", p.label)
                    .put("source", p.source.name)
                    .put("accountId", p.accountId)
                    .put("mountName", p.mountName)
                    .put("path", p.path)
                    .put("remoteId", p.remoteId)
                    .put("isDir", p.isDir)
            )
        }
        return arr.toString()
    }

    fun deserializePins(raw: String): List<PinnedItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PinnedItem(
                    id = o.getString("id"),
                    label = o.getString("label"),
                    source = runCatching { StorageSource.valueOf(o.getString("source")) }.getOrDefault(StorageSource.LOCAL),
                    accountId = o.optString("accountId", ""),
                    mountName = o.optString("mountName", ""),
                    path = o.getString("path"),
                    remoteId = o.optString("remoteId", ""),
                    isDir = o.optBoolean("isDir", true)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun serializePendingEdits(edits: List<PendingEdit>): String {
        val arr = JSONArray()
        edits.forEach { e ->
            arr.put(
                JSONObject()
                    .put("accountId", e.accountId)
                    .put("mountName", e.mountName)
                    .put("remotePath", e.remotePath)
                    .put("remoteId", e.remoteId)
                    .put("localFilePath", e.localFilePath)
                    .put("baselineModifiedMs", e.baselineModifiedMs)
                    .put("baselineSize", e.baselineSize)
                    .put("remoteETag", e.remoteETag)
                    .put("mimeType", e.mimeType)
            )
        }
        return arr.toString()
    }

    fun deserializePendingEdits(raw: String): List<PendingEdit> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PendingEdit(
                    accountId = o.optString("accountId", ""),
                    mountName = o.optString("mountName", ""),
                    remotePath = o.getString("remotePath"),
                    remoteId = o.optString("remoteId", ""),
                    localFilePath = o.getString("localFilePath"),
                    baselineModifiedMs = o.optLong("baselineModifiedMs", 0L),
                    baselineSize = o.optLong("baselineSize", 0L),
                    remoteETag = o.optString("remoteETag", ""),
                    mimeType = o.optString("mimeType", "application/octet-stream")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun serializeTrash(items: List<TrashEntry>): String {
        val arr = JSONArray()
        items.forEach { t ->
            arr.put(
                JSONObject()
                    .put("trashId", t.trashId)
                    .put("originalPath", t.originalPath)
                    .put("fileName", t.fileName)
                    .put("isDir", t.isDir)
                    .put("sizeBytes", t.sizeBytes)
                    .put("deletedAtMs", t.deletedAtMs)
            )
        }
        return arr.toString()
    }

    fun deserializeTrash(raw: String): List<TrashEntry> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                TrashEntry(
                    trashId = o.getString("trashId"),
                    originalPath = o.getString("originalPath"),
                    fileName = o.getString("fileName"),
                    isDir = o.optBoolean("isDir", false),
                    sizeBytes = o.optLong("sizeBytes", 0L),
                    deletedAtMs = o.optLong("deletedAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun serializeStringSet(items: Set<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    fun deserializeStringSet(raw: String): Set<String> {
        if (raw.isBlank()) return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }.toSet()
        }.getOrDefault(emptySet())
    }

    fun serializeGeoCache(map: Map<String, PhotoGeoRecord>): String {
        val root = JSONObject()
        map.forEach { (key, rec) ->
            val o = JSONObject()
            if (rec.lat != null && rec.lon != null) {
                o.put("lat", rec.lat)
                o.put("lon", rec.lon)
            }
            if (rec.camera.isNotBlank()) o.put("cam", rec.camera)
            if (rec.dateCreatedMs > 0L) o.put("dt", rec.dateCreatedMs)
            if (rec.dateSource.isNotBlank()) o.put("src", rec.dateSource)
            root.put(key, o)
        }
        return root.toString()
    }

    fun deserializeGeoCache(raw: String): MutableMap<String, PhotoGeoRecord> {
        val out = mutableMapOf<String, PhotoGeoRecord>()
        if (raw.isBlank()) return out
        runCatching {
            val root = JSONObject(raw)
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = root.optJSONObject(k) ?: continue
                val lat = if (o.has("lat") && !o.isNull("lat")) o.optDouble("lat") else null
                val lon = if (o.has("lon") && !o.isNull("lon")) o.optDouble("lon") else null
                out[k] = PhotoGeoRecord(
                    lat = lat,
                    lon = lon,
                    camera = o.optString("cam", ""),
                    dateCreatedMs = o.optLong("dt", 0L),
                    dateSource = o.optString("src", "")
                )
            }
        }
        return out
    }
}
