package com.example.koofrhub.macos

import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.SftpATTRS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPSClient
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.File
import java.io.FileInputStream
import java.io.StringReader
import java.net.ServerSocket
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Locale
import java.util.TimeZone
import java.util.Vector
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

interface RemoteStorageClient {
    val account: CloudAccount
    suspend fun discoverRoots(): List<RemoteRoot>
    suspend fun list(mountName: String, folderPathOrId: String): List<FileNode>
    suspend fun downloadTo(mountName: String, node: FileNode, destFile: File): File
    suspend fun uploadFrom(localFile: File, mountName: String, targetFolderPathOrId: String, fileName: String): String
    suspend fun createFolder(mountName: String, parentPathOrId: String, name: String, ignoreExisting: Boolean = false): String

    suspend fun uploadEntry(
        localEntry: File,
        mountName: String,
        targetFolderPathOrId: String,
        targetName: String = localEntry.name,
        onProgress: (suspend (String) -> Unit)? = null
    ): String {
        if (!localEntry.exists()) error("Local path does not exist: ${localEntry.absolutePath}")
        if (!localEntry.isDirectory) {
            onProgress?.invoke("Uploading $targetName…")
            return uploadFrom(localEntry, mountName, targetFolderPathOrId, targetName)
        }
        onProgress?.invoke("Creating folder $targetName…")
        val remoteFolderRef = createFolder(mountName, targetFolderPathOrId, targetName, ignoreExisting = true)
        val children = withContext(Dispatchers.IO) {
            localEntry.listFiles()?.sortedBy { it.name.lowercase(Locale.ROOT) }.orEmpty()
        }
        for (child in children) {
            uploadEntry(child, mountName, remoteFolderRef, child.name, onProgress)
        }
        return remoteFolderRef
    }

    suspend fun downloadEntry(
        mountName: String,
        node: FileNode,
        destEntry: File,
        onProgress: (suspend (String) -> Unit)? = null
    ): File {
        if (!node.isDir) {
            onProgress?.invoke("Downloading ${node.name}…")
            return downloadTo(mountName, node, destEntry)
        }
        onProgress?.invoke("Downloading folder ${node.name}…")
        withContext(Dispatchers.IO) { destEntry.mkdirs() }
        val folderKey = if (node.remoteId.isNotBlank()) node.remoteId else node.path
        val children = list(mountName, folderKey)
        for (child in children) {
            downloadEntry(mountName, child, File(destEntry, child.name), onProgress)
        }
        return destEntry
    }
    suspend fun renameOrMove(mountName: String, node: FileNode, newParentPathOrId: String, newName: String)
    suspend fun delete(mountName: String, node: FileNode)
    suspend fun headETag(mountName: String, node: FileNode): String = ""
    suspend fun getWebUrl(mountName: String, node: FileNode): String? = node.webUrl.ifBlank { null }
    suspend fun search(mountName: String, folderPathOrId: String, query: String): List<FileNode> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return emptyList()
        val queue = ArrayDeque<Pair<String, Int>>()
        val start = if (folderPathOrId == "__mounts__") "/" else folderPathOrId.ifBlank { "/" }
        queue.add(start to 0)
        val visited = mutableSetOf<String>()
        val results = mutableListOf<FileNode>()
        while (queue.isNotEmpty() && visited.size < 25 && results.size < 150) {
            val (dir, depth) = queue.removeFirst()
            if (!visited.add(dir)) continue
            val children = runCatching { list(mountName, dir) }.getOrDefault(emptyList())
            for (c in children) {
                if (c.name.lowercase(Locale.ROOT).contains(q)) {
                    results.add(c)
                }
                if (c.isDir && depth < 3) {
                    val nextTarget = if (account.usesItemIds && c.remoteId.isNotBlank()) c.remoteId else c.path
                    queue.add(nextTarget to (depth + 1))
                }
            }
        }
        return results
    }
    fun authHeader(): String? = null
}

object RemoteClientFactory {
    fun create(
        account: CloudAccount,
        onAccountUpdated: (CloudAccount) -> Unit
    ): RemoteStorageClient {
        return when (account.type) {
            CloudAccountType.KOOFR -> KoofrClient(account)
            CloudAccountType.WEBDAV -> GenericWebDavClient(account)
            CloudAccountType.GOOGLE_DRIVE -> GoogleDriveClient(account, onAccountUpdated)
            CloudAccountType.ONEDRIVE -> OneDriveClient(account, onAccountUpdated)
            CloudAccountType.FTP -> FtpClientAdapter(account, useTls = false)
            CloudAccountType.FTPS -> FtpClientAdapter(account, useTls = true)
            CloudAccountType.SFTP -> SftpClientAdapter(account)
        }
    }
}

private val sharedHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()
}

private fun urlEncode(value: String): String =
    URLEncoder.encode(value, "UTF-8").replace("+", "%20")

private fun urlDecode(value: String): String =
    runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

private fun parseHttpOrIsoDate(value: String): Long {
    if (value.isBlank()) return 0L
    val patterns = listOf(
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'"
    )
    for (p in patterns) {
        val parsed = runCatching {
            val fmt = SimpleDateFormat(p, Locale.US)
            if (p.contains("'Z'")) fmt.timeZone = TimeZone.getTimeZone("UTC")
            fmt.parse(value)?.time
        }.getOrNull()
        if (parsed != null) return parsed
    }
    return 0L
}

private data class RawDavItem(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val eTag: String,
    val contentType: String
)

private fun parseDavPropfind(xml: String, basePathPrefix: String, requestedDir: String): List<RawDavItem> {
    val results = mutableListOf<RawDavItem>()
    val cleanPrefix = basePathPrefix.trimEnd('/')
    val normReq = if (requestedDir.startsWith("/")) requestedDir else "/$requestedDir"
    val normReqDir = if (normReq.endsWith("/")) normReq else "$normReq/"

    val factory = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
    }
    val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
    val responses = doc.getElementsByTagNameNS("*", "response")

    for (i in 0 until responses.length) {
        val resp = responses.item(i) as? Element ?: continue
        val href = resp.getElementsByTagNameNS("*", "href").item(0)?.textContent?.trim().orEmpty()
        val displayName = resp.getElementsByTagNameNS("*", "displayname").item(0)?.textContent?.trim().orEmpty()
        val sizeStr = resp.getElementsByTagNameNS("*", "getcontentlength").item(0)?.textContent?.trim().orEmpty()
        val eTag = resp.getElementsByTagNameNS("*", "getetag").item(0)?.textContent?.trim().orEmpty()
        val lastMod = resp.getElementsByTagNameNS("*", "getlastmodified").item(0)?.textContent?.trim().orEmpty()
        val cType = resp.getElementsByTagNameNS("*", "getcontenttype").item(0)?.textContent?.trim().orEmpty()
        val isDir = resp.getElementsByTagNameNS("*", "collection").length > 0

        val pathOnly = if (href.startsWith("http://") || href.startsWith("https://")) {
            runCatching { URI(href).rawPath.orEmpty() }.getOrDefault(href)
        } else href
        val decodedHref = urlDecode(pathOnly)
        val stripped = if (cleanPrefix.isNotEmpty() && decodedHref.startsWith(cleanPrefix, ignoreCase = true)) {
            decodedHref.substring(cleanPrefix.length)
        } else decodedHref
        val rel = stripped.ifEmpty { "/" }.let { if (it.startsWith("/")) it else "/$it" }
        val normRel = if (isDir && !rel.endsWith("/")) "$rel/" else rel
        if (normRel != normReqDir && normRel != "/") {
            val fallbackName = rel.trimEnd('/').substringAfterLast('/')
            val finalName = displayName.ifBlank { fallbackName }
            if (finalName.isNotBlank()) {
                results += RawDavItem(
                    name = finalName,
                    path = normRel,
                    isDir = isDir,
                    sizeBytes = sizeStr.toLongOrNull() ?: 0L,
                    lastModifiedMs = parseHttpOrIsoDate(lastMod),
                    eTag = eTag,
                    contentType = cType
                )
            }
        }
    }
    return results
}

private fun davPropfindBodyXml(): String = """
    <?xml version="1.0" encoding="utf-8"?>
    <d:propfind xmlns:d="DAV:">
      <d:prop>
        <d:resourcetype/>
        <d:getcontentlength/>
        <d:getlastmodified/>
        <d:getetag/>
        <d:getcontenttype/>
        <d:displayname/>
      </d:prop>
    </d:propfind>
""".trimIndent()

private fun encodeDavSegments(relPath: String): String {
    val parts = relPath.split("/").filter { it.isNotEmpty() }
    val joined = parts.joinToString("/") { urlEncode(it) }
    return if (relPath.endsWith("/") && joined.isNotEmpty()) "$joined/" else joined
}

private fun sanitizeBearerToken(raw: String): String {
    var t = raw.trim().replace("\r", "").replace("\n", "")
    if (t.startsWith("{") && t.contains("access_token")) {
        runCatching {
            val extracted = JSONObject(t).optString("access_token", "").trim()
            if (extracted.isNotBlank()) t = extracted
        }
    }
    if ((t.startsWith("\"") && t.endsWith("\"")) || (t.startsWith("'") && t.endsWith("'"))) {
        t = t.substring(1, t.length - 1).trim()
    }
    if (t.startsWith("Bearer ", ignoreCase = true)) {
        t = t.substring(7).trim()
    }
    return t
}

private fun detectWrongTokenHint(token: String, provider: String): String {
    val trimmed = token.trim()
    return when {
        trimmed.startsWith("{") && (trimmed.contains("installed") || trimmed.contains("client_id")) ->
            "You pasted a credentials JSON file instead of an access token. Use Client ID + Client Secret and click Sign in."
        provider == "Google Drive" && trimmed.startsWith("eyJ") && trimmed.count { it == '.' } == 2 ->
            "That looks like a JWT/ID token rather than a Google Drive OAuth access token (which starts with ya29.). Click Reconnect."
        else -> ""
    }
}

private fun extractJsonErrorMessage(rawBody: String): Pair<String, String> {
    val trimmed = rawBody.trim()
    if (!trimmed.startsWith("{")) {
        return trimmed.replace(Regex("\\s+"), " ").take(180) to ""
    }
    return runCatching {
        val root = JSONObject(trimmed)
        val errObj = root.optJSONObject("error")
        if (errObj != null) {
            val msg = errObj.optString("message", "").replace(Regex("\\s+"), " ").trim()
            val status = errObj.optString("status", errObj.optString("code", "")).trim()
            val reason = errObj.optJSONArray("errors")?.optJSONObject(0)?.optString("reason", "").orEmpty().trim()
            val detail = listOf(status, reason).filter { it.isNotBlank() && it != msg }.distinct().joinToString("/")
            (msg.ifBlank { trimmed.take(160) }) to detail
        } else {
            val errStr = root.optString("error", "").trim()
            val desc = root.optString("error_description", "").replace(Regex("\\s+"), " ").trim()
            val main = desc.ifBlank { errStr.ifBlank { trimmed.take(160) } }
            main to (if (desc.isNotBlank()) errStr else "")
        }
    }.getOrElse {
        trimmed.replace(Regex("\\s+"), " ").take(180) to ""
    }
}

private fun formatGoogleApiError(code: Int, rawBody: String, op: String, hasRefreshToken: Boolean): String {
    val (msg, detail) = extractJsonErrorMessage(rawBody)
    val hint = when {
        code == 401 && hasRefreshToken -> "Session expired or revoked — click Reconnect to sign in again."
        code == 401 -> "Token expired or invalid — click Reconnect (with Client ID) or paste a fresh ya29. token."
        code == 403 && detail.contains("accessNotConfigured", ignoreCase = true) -> "Enable Google Drive API in your Google Cloud project."
        code == 403 && msg.contains("has not been used", ignoreCase = true) -> "Enable Google Drive API in your Google Cloud project."
        code == 403 && detail.contains("insufficient", ignoreCase = true) -> "Missing Drive permission — click Reconnect and allow Drive access."
        else -> ""
    }
    val reasonTag = if (detail.isNotBlank()) " [$detail]" else ""
    return listOf("Google Drive $code ($op)$reasonTag: ${msg.take(140)}", hint)
        .filter { it.isNotBlank() }
        .joinToString(" ")
}

private fun formatGraphApiError(code: Int, rawBody: String, op: String, hasRefreshToken: Boolean): String {
    val (msg, detail) = extractJsonErrorMessage(rawBody)
    val hint = when {
        code == 401 && hasRefreshToken -> "Session expired — click Reconnect to sign in again."
        code == 401 -> "Token expired or invalid — click Reconnect or paste a fresh token."
        else -> ""
    }
    val reasonTag = if (detail.isNotBlank()) " [$detail]" else ""
    return listOf("OneDrive $code ($op)$reasonTag: ${msg.take(140)}", hint)
        .filter { it.isNotBlank() }
        .joinToString(" ")
}

private fun formatOAuthError(provider: String, code: Int, rawBody: String): String {
    val (msg, detail) = extractJsonErrorMessage(rawBody)
    val hint = when {
        detail.equals("invalid_grant", ignoreCase = true) -> "Sign-in expired or was revoked — click Reconnect to sign in again."
        detail.equals("invalid_client", ignoreCase = true) -> "Check your OAuth Client ID and Client Secret."
        else -> ""
    }
    val tag = if (detail.isNotBlank()) " [$detail]" else ""
    return listOf("$provider auth error ($code)$tag: ${msg.take(140)}", hint)
        .filter { it.isNotBlank() }
        .joinToString(" ")
}

private val remoteImageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

// =========================================================================
// 1. KOOFR (WebDAV /dav/ + REST /api/v2/mounts auto-discovery)
// =========================================================================
class KoofrClient(override val account: CloudAccount) : RemoteStorageClient {
    private val davRoot = "https://app.koofr.net/dav"
    private val apiBase = "https://app.koofr.net/api/v2"
    private val basicAuth = Credentials.basic(account.username, account.secret, Charsets.UTF_8)

    @Volatile
    private var cachedRoots: List<RemoteRoot> = emptyList()

    override fun authHeader(): String = basicAuth

    override suspend fun discoverRoots(): List<RemoteRoot> = withContext(Dispatchers.IO) {
        val davDirs = runCatching { propfind("/", "/") }.getOrDefault(emptyList()).filter { it.isDir }
        val restMounts = runCatching { fetchRestMounts() }.getOrDefault(emptyList())

        val roots = mutableListOf<RemoteRoot>()
        if (davDirs.isNotEmpty()) {
            for (d in davDirs) {
                val davName = d.name.ifBlank { d.path.trim('/') }
                val match = restMounts.firstOrNull {
                    it.name.equals(davName, ignoreCase = true) ||
                        it.name.replace(" ", "").equals(davName.replace(" ", ""), ignoreCase = true)
                } ?: restMounts.firstOrNull { it.isPrimary && davName.equals("Koofr", ignoreCase = true) }
                roots += RemoteRoot(
                    accountId = account.id,
                    mountName = davName,
                    rootPathOrId = "/",
                    mountId = match?.id.orEmpty(),
                    kind = if (match?.isPrimary == true) CloudKind.KOOFR else Formatters.cloudKindFrom(davName, match?.type.orEmpty()),
                    isPrimary = match?.isPrimary == true || davName.equals("Koofr", ignoreCase = true)
                )
            }
        } else {
            restMounts.forEach { m ->
                roots += RemoteRoot(
                    accountId = account.id,
                    mountName = m.name,
                    rootPathOrId = "/",
                    mountId = m.id,
                    kind = if (m.isPrimary) CloudKind.KOOFR else Formatters.cloudKindFrom(m.name, m.type),
                    isPrimary = m.isPrimary
                )
            }
        }
        if (roots.isEmpty()) {
            roots += RemoteRoot(account.id, "Koofr", "/", "", CloudKind.KOOFR, true)
        }
        cachedRoots = roots.sortedWith(
            compareByDescending<RemoteRoot> { it.isPrimary }
                .thenBy { it.mountName.lowercase(Locale.ROOT) }
        )
        cachedRoots
    }

    override suspend fun list(mountName: String, folderPathOrId: String): List<FileNode> = withContext(Dispatchers.IO) {
        if (mountName.isBlank() || folderPathOrId == "__mounts__") {
            val roots = if (cachedRoots.isNotEmpty()) cachedRoots else discoverRoots()
            return@withContext roots.map { r ->
                FileNode(
                    id = "koofr_mount|${account.id}|${r.mountName}",
                    source = StorageSource.REMOTE,
                    accountId = account.id,
                    mountName = r.mountName,
                    path = "/",
                    name = r.mountName,
                    isDir = true
                )
            }
        }
        val clean = if (folderPathOrId.startsWith("/")) folderPathOrId else "/$folderPathOrId"
        val norm = if (clean.endsWith("/")) clean else "$clean/"
        val fullRel = "/$mountName$norm"
        propfind(fullRel, fullRel).map { raw ->
            val inside = raw.path.removePrefix("/$mountName").ifEmpty { "/" }
            val normInside = if (raw.isDir && !inside.endsWith("/")) "$inside/" else inside
            val encodedUrl = "$davRoot/${encodeDavSegments("/$mountName$normInside")}"
            val ext = raw.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            FileNode(
                id = "rem|${account.id}|$mountName|$normInside",
                source = StorageSource.REMOTE,
                accountId = account.id,
                mountName = mountName,
                path = normInside,
                name = raw.name,
                isDir = raw.isDir,
                sizeBytes = raw.sizeBytes,
                lastModifiedMs = raw.lastModifiedMs,
                eTag = raw.eTag,
                mimeType = raw.contentType,
                thumbnailUrl = if (!raw.isDir && ext in remoteImageExts) encodedUrl else ""
            )
        }
    }

    override suspend fun downloadTo(mountName: String, node: FileNode, destFile: File): File = withContext(Dispatchers.IO) {
        destFile.parentFile?.mkdirs()
        val url = "$davRoot/${encodeDavSegments("/$mountName${node.path}")}"
        val req = Request.Builder().url(url).header("Authorization", basicAuth).get().build()
        sharedHttpClient.newCall(req).execute().use { res ->
            checkDavStatus(res.code, "GET ${node.path}")
            val body = res.body ?: error("Empty response body.")
            destFile.outputStream().use { out -> body.byteStream().copyTo(out) }
        }
        destFile
    }

    override suspend fun uploadFrom(localFile: File, mountName: String, targetFolderPathOrId: String, fileName: String): String = withContext(Dispatchers.IO) {
        require(mountName.isNotBlank()) { "Open a Koofr, OneDrive, or Google Drive mount first." }
        val base = targetFolderPathOrId.trimEnd('/')
        val rel = "$base/$fileName".replace("//", "/")
        val url = "$davRoot/${encodeDavSegments("/$mountName$rel")}"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", basicAuth)
            .put(localFile.asRequestBody("application/octet-stream".toMediaType()))
            .build()
        sharedHttpClient.newCall(req).execute().use { res ->
            checkDavStatus(res.code, "PUT $rel")
            res.header("ETag").orEmpty()
        }
    }

    override suspend fun createFolder(mountName: String, parentPathOrId: String, name: String, ignoreExisting: Boolean): String = withContext(Dispatchers.IO) {
        val base = parentPathOrId.trimEnd('/')
        val rel = "$base/$name/".replace("//", "/")
        val url = "$davRoot/${encodeDavSegments("/$mountName$rel")}"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", basicAuth)
            .method("MKCOL", ByteArray(0).toRequestBody(null))
            .build()
        sharedHttpClient.newCall(req).execute().use { res ->
            if (!(ignoreExisting && res.code == 405)) {
                checkDavStatus(res.code, "MKCOL $rel")
            }
        }
        rel
    }

    override suspend fun renameOrMove(mountName: String, node: FileNode, newParentPathOrId: String, newName: String) = withContext(Dispatchers.IO) {
        val srcUrl = "$davRoot/${encodeDavSegments("/$mountName${node.path}")}"
        val base = newParentPathOrId.trimEnd('/')
        val suffix = if (node.isDir) "/" else ""
        val dstRel = "$base/$newName$suffix".replace("//", "/")
        val dstUrl = "$davRoot/${encodeDavSegments("/$mountName$dstRel")}"
        val req = Request.Builder()
            .url(srcUrl)
            .header("Authorization", basicAuth)
            .header("Destination", dstUrl)
            .header("Overwrite", "T")
            .method("MOVE", ByteArray(0).toRequestBody(null))
            .build()
        sharedHttpClient.newCall(req).execute().use { res ->
            checkDavStatus(res.code, "MOVE ${node.path} -> $dstRel")
        }
    }

    override suspend fun delete(mountName: String, node: FileNode) = withContext(Dispatchers.IO) {
        val url = "$davRoot/${encodeDavSegments("/$mountName${node.path}")}"
        val req = Request.Builder().url(url).header("Authorization", basicAuth).delete().build()
        sharedHttpClient.newCall(req).execute().use { res ->
            checkDavStatus(res.code, "DELETE ${node.path}")
        }
    }

    override suspend fun headETag(mountName: String, node: FileNode): String = withContext(Dispatchers.IO) {
        val url = "$davRoot/${encodeDavSegments("/$mountName${node.path}")}"
        val req = Request.Builder().url(url).header("Authorization", basicAuth).head().build()
        sharedHttpClient.newCall(req).execute().use { res ->
            if (res.code == 404) "" else res.header("ETag").orEmpty()
        }
    }

    override suspend fun getWebUrl(mountName: String, node: FileNode): String = withContext(Dispatchers.IO) {
        val roots = if (cachedRoots.isNotEmpty()) cachedRoots else discoverRoots()
        val match = roots.firstOrNull { it.mountName.equals(mountName, ignoreCase = true) } ?: roots.firstOrNull { it.isPrimary }
        val mountId = match?.mountId.orEmpty()
        if (mountId.isBlank()) return@withContext "https://app.koofr.net"
        val folder = if (node.isDir) node.path else node.path.substringBeforeLast('/', "/").ifEmpty { "/" }
        val encoded = URLEncoder.encode(folder, "UTF-8").replace("+", "%20")
        "https://app.koofr.net/app/storage/$mountId?path=$encoded"
    }

    private data class RestMount(val id: String, val name: String, val type: String, val isPrimary: Boolean)

    private fun fetchRestMounts(): List<RestMount> {
        val req = Request.Builder()
            .url("$apiBase/mounts")
            .header("Authorization", basicAuth)
            .header("Accept", "application/json")
            .get()
            .build()
        sharedHttpClient.newCall(req).execute().use { res ->
            checkDavStatus(res.code, "GET /api/v2/mounts")
            val raw = res.body?.string().orEmpty()
            val arr = JSONObject(raw).getJSONArray("mounts")
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                RestMount(o.optString("id"), o.optString("name"), o.optString("type"), o.optBoolean("isPrimary", false))
            }
        }
    }

    private fun propfind(fullDavRel: String, requestedDir: String): List<RawDavItem> {
        val url = if (fullDavRel == "/") "$davRoot/" else "$davRoot/${encodeDavSegments(fullDavRel)}"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", basicAuth)
            .header("Depth", "1")
            .method("PROPFIND", davPropfindBodyXml().toRequestBody("application/xml; charset=utf-8".toMediaType()))
            .build()
        sharedHttpClient.newCall(req).execute().use { res ->
            checkDavStatus(res.code, "PROPFIND $fullDavRel")
            return parseDavPropfind(res.body?.string().orEmpty(), "/dav", requestedDir)
        }
    }

    private fun checkDavStatus(code: Int, op: String) {
        when {
            code in 200..299 -> return
            code == 401 -> error("401 Unauthorized ($op). Check Koofr email and dedicated App Password.")
            code == 403 -> error("403 Forbidden ($op).")
            code == 404 -> error("404 Not Found ($op).")
            code == 429 -> error("429 Rate-limited ($op). Stop retrying and wait ~1 hour.")
            else -> error("HTTP $code during $op")
        }
    }
}

// =========================================================================
// 2. GENERIC WEBDAV
// =========================================================================
class GenericWebDavClient(override val account: CloudAccount) : RemoteStorageClient {
    private val cleanBaseUrl = account.baseUrl.trim().trimEnd('/')
    private val basePathPrefix: String = runCatching { URI(cleanBaseUrl).rawPath.orEmpty() }.getOrDefault("")
    private val basicAuth = if (account.username.isNotBlank() || account.secret.isNotBlank()) {
        Credentials.basic(account.username, account.secret, Charsets.UTF_8)
    } else null

    override fun authHeader(): String? = basicAuth

    override suspend fun discoverRoots(): List<RemoteRoot> = listOf(
        RemoteRoot(account.id, account.label, account.rootPath.ifBlank { "/" }, "", CloudKind.OTHER, true)
    )

    private fun buildUrl(relPath: String): String {
        val norm = if (relPath.startsWith("/")) relPath else "/$relPath"
        val enc = encodeDavSegments(norm)
        return if (enc.isEmpty()) "$cleanBaseUrl/" else "$cleanBaseUrl/$enc"
    }

    override suspend fun list(mountName: String, folderPathOrId: String): List<FileNode> = withContext(Dispatchers.IO) {
        val norm = (if (folderPathOrId.startsWith("/")) folderPathOrId else "/$folderPathOrId").let {
            if (it.endsWith("/")) it else "$it/"
        }
        val b = Request.Builder()
            .url(buildUrl(norm))
            .header("Depth", "1")
            .method("PROPFIND", davPropfindBodyXml().toRequestBody("application/xml; charset=utf-8".toMediaType()))
        if (basicAuth != null) b.header("Authorization", basicAuth)

        sharedHttpClient.newCall(b.build()).execute().use { res ->
            if (res.code !in 200..299) error("WebDAV HTTP ${res.code} on $norm")
            parseDavPropfind(res.body?.string().orEmpty(), basePathPrefix, norm).map { raw ->
                val url = buildUrl(raw.path)
                val ext = raw.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                FileNode(
                    id = "rem|${account.id}|$mountName|${raw.path}",
                    source = StorageSource.REMOTE,
                    accountId = account.id,
                    mountName = mountName.ifBlank { account.label },
                    path = raw.path,
                    name = raw.name,
                    isDir = raw.isDir,
                    sizeBytes = raw.sizeBytes,
                    lastModifiedMs = raw.lastModifiedMs,
                    eTag = raw.eTag,
                    mimeType = raw.contentType,
                    thumbnailUrl = if (!raw.isDir && ext in remoteImageExts) url else ""
                )
            }
        }
    }

    override suspend fun downloadTo(mountName: String, node: FileNode, destFile: File): File = withContext(Dispatchers.IO) {
        destFile.parentFile?.mkdirs()
        val b = Request.Builder().url(buildUrl(node.path)).get()
        if (basicAuth != null) b.header("Authorization", basicAuth)
        sharedHttpClient.newCall(b.build()).execute().use { res ->
            if (res.code !in 200..299) error("WebDAV GET HTTP ${res.code}")
            val body = res.body ?: error("Empty response.")
            destFile.outputStream().use { out -> body.byteStream().copyTo(out) }
        }
        destFile
    }

    override suspend fun uploadFrom(localFile: File, mountName: String, targetFolderPathOrId: String, fileName: String): String = withContext(Dispatchers.IO) {
        val base = targetFolderPathOrId.trimEnd('/')
        val rel = "$base/$fileName".replace("//", "/")
        val b = Request.Builder().url(buildUrl(rel)).put(localFile.asRequestBody("application/octet-stream".toMediaType()))
        if (basicAuth != null) b.header("Authorization", basicAuth)
        sharedHttpClient.newCall(b.build()).execute().use { res ->
            if (res.code !in 200..299) error("WebDAV PUT HTTP ${res.code}")
            res.header("ETag").orEmpty()
        }
    }

    override suspend fun createFolder(mountName: String, parentPathOrId: String, name: String, ignoreExisting: Boolean): String = withContext(Dispatchers.IO) {
        val base = parentPathOrId.trimEnd('/')
        val rel = "$base/$name/".replace("//", "/")
        val b = Request.Builder().url(buildUrl(rel)).method("MKCOL", ByteArray(0).toRequestBody(null))
        if (basicAuth != null) b.header("Authorization", basicAuth)
        sharedHttpClient.newCall(b.build()).execute().use { res ->
            if (res.code !in 200..299 && !(ignoreExisting && res.code == 405)) {
                error("WebDAV MKCOL HTTP ${res.code}")
            }
        }
        rel
    }

    override suspend fun renameOrMove(mountName: String, node: FileNode, newParentPathOrId: String, newName: String) = withContext(Dispatchers.IO) {
        val base = newParentPathOrId.trimEnd('/')
        val suffix = if (node.isDir) "/" else ""
        val dstRel = "$base/$newName$suffix".replace("//", "/")
        val b = Request.Builder()
            .url(buildUrl(node.path))
            .header("Destination", buildUrl(dstRel))
            .header("Overwrite", "T")
            .method("MOVE", ByteArray(0).toRequestBody(null))
        if (basicAuth != null) b.header("Authorization", basicAuth)
        sharedHttpClient.newCall(b.build()).execute().use { res ->
            if (res.code !in 200..299) error("WebDAV MOVE HTTP ${res.code}")
        }
    }

    override suspend fun delete(mountName: String, node: FileNode) = withContext(Dispatchers.IO) {
        val b = Request.Builder().url(buildUrl(node.path)).delete()
        if (basicAuth != null) b.header("Authorization", basicAuth)
        sharedHttpClient.newCall(b.build()).execute().use { res ->
            if (res.code !in 200..299) error("WebDAV DELETE HTTP ${res.code}")
        }
    }

    override suspend fun headETag(mountName: String, node: FileNode): String = withContext(Dispatchers.IO) {
        val b = Request.Builder().url(buildUrl(node.path)).head()
        if (basicAuth != null) b.header("Authorization", basicAuth)
        sharedHttpClient.newCall(b.build()).execute().use { res ->
            if (res.code == 404) "" else res.header("ETag").orEmpty()
        }
    }
}

// =========================================================================
// 3. GOOGLE DRIVE (REST API v3 + OAuth 2.0 PKCE Loopback + Auto-Refresh)
// =========================================================================
class GoogleDriveClient(
    override var account: CloudAccount,
    private val onAccountUpdated: (CloudAccount) -> Unit
) : RemoteStorageClient {
    private val apiBase = "https://www.googleapis.com/drive/v3"
    private val uploadBase = "https://www.googleapis.com/upload/drive/v3"

    override fun authHeader(): String = "Bearer ${sanitizeBearerToken(account.secret)}"

    override suspend fun discoverRoots(): List<RemoteRoot> = listOf(
        RemoteRoot(account.id, account.label, "root", "root", CloudKind.GDRIVE, true)
    )

    private val tokenMutex = Mutex()

    private val hasRefreshCreds: Boolean
        get() = account.refreshToken.isNotBlank() && account.clientId.isNotBlank()

    private suspend fun ensureFreshToken(forceRefresh: Boolean = false, failedToken: String? = null): String =
        tokenMutex.withLock {
            withContext(Dispatchers.IO) {
                val currentToken = sanitizeBearerToken(account.secret)
                val now = System.currentTimeMillis()
                val looksExpired = account.tokenExpiryMs > 0L && now >= account.tokenExpiryMs - 60_000L
                if (forceRefresh && failedToken != null && currentToken.isNotBlank() && currentToken != failedToken && !looksExpired) {
                    return@withContext currentToken
                }
                if (!forceRefresh && currentToken.isNotBlank() && !looksExpired) {
                    return@withContext currentToken
                }
                if (!hasRefreshCreds) {
                    return@withContext currentToken
                }
                val formBuilder = FormBody.Builder()
                    .add("client_id", account.clientId.trim())
                    .add("refresh_token", account.refreshToken.trim())
                    .add("grant_type", "refresh_token")
                if (account.clientSecret.isNotBlank()) {
                    formBuilder.add("client_secret", account.clientSecret.trim())
                }

                val req = Request.Builder()
                    .url("https://oauth2.googleapis.com/token")
                    .post(formBuilder.build())
                    .build()
                sharedHttpClient.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code !in 200..299) {
                        error(formatOAuthError("Google Drive", res.code, body))
                    }
                    val json = JSONObject(body)
                    val newAccess = sanitizeBearerToken(json.getString("access_token"))
                    val newRefresh = json.optString("refresh_token", account.refreshToken)
                    val expiresIn = json.optLong("expires_in", 3600L)
                    account = account.copy(
                        secret = newAccess,
                        refreshToken = newRefresh,
                        tokenExpiryMs = System.currentTimeMillis() + expiresIn * 1000L
                    )
                    onAccountUpdated(account)
                    newAccess
                }
            }
        }

    private suspend fun <T> executeWithAuth(
        opName: String,
        buildReq: (String) -> Request,
        handle: (code: Int, body: String) -> T
    ): T = withContext(Dispatchers.IO) {
        var token = ensureFreshToken(forceRefresh = false)
        if (token.isBlank()) {
            error("Google Drive is not signed in. Click Reconnect or edit account to sign in.")
        }
        var res = sharedHttpClient.newCall(buildReq(token)).execute()
        var code = res.code
        var body = res.use { it.body?.string().orEmpty() }

        if (code == 401 && hasRefreshCreds) {
            token = ensureFreshToken(forceRefresh = true, failedToken = token)
            res = sharedHttpClient.newCall(buildReq(token)).execute()
            code = res.code
            body = res.use { it.body?.string().orEmpty() }
        }

        if (code !in 200..299) {
            val extraHint = if (code == 401) detectWrongTokenHint(token, "Google Drive") else ""
            val msg = formatGoogleApiError(code, body, opName, hasRefreshCreds)
            error(if (extraHint.isNotBlank()) "$msg $extraHint" else msg)
        }
        handle(code, body)
    }

    override suspend fun list(mountName: String, folderPathOrId: String): List<FileNode> {
        val parentId = folderPathOrId.ifBlank { "root" }.let { if (it == "/") "root" else it }
        val q = "'$parentId' in parents and trashed = false"
        val fields = "files(id,name,mimeType,size,modifiedTime,thumbnailLink,webViewLink,md5Checksum)"
        val url = "$apiBase/files?q=${urlEncode(q)}&fields=${urlEncode(fields)}&pageSize=200&orderBy=folder,name&supportsAllDrives=true&includeItemsFromAllDrives=true"
        return executeWithAuth(
            opName = "list",
            buildReq = { token -> Request.Builder().url(url).header("Authorization", "Bearer $token").get().build() }
        ) { _, body ->
            val filesArr = JSONObject(body).optJSONArray("files") ?: JSONArray()
            (0 until filesArr.length()).map { i ->
                val o = filesArr.getJSONObject(i)
                val mime = o.optString("mimeType", "")
                val isDir = mime == "application/vnd.google-apps.folder"
                val id = o.getString("id")
                val name = o.optString("name", "Untitled")
                FileNode(
                    id = "rem|${account.id}|$id",
                    source = StorageSource.REMOTE,
                    accountId = account.id,
                    mountName = name,
                    path = "$parentId/$name",
                    remoteId = id,
                    name = name,
                    isDir = isDir,
                    sizeBytes = o.optString("size", "0").toLongOrNull() ?: 0L,
                    lastModifiedMs = parseHttpOrIsoDate(o.optString("modifiedTime", "")),
                    eTag = o.optString("md5Checksum", ""),
                    mimeType = mime,
                    thumbnailUrl = o.optString("thumbnailLink", ""),
                    webUrl = o.optString("webViewLink", "")
                )
            }
        }
    }

    override suspend fun downloadTo(mountName: String, node: FileNode, destFile: File): File = withContext(Dispatchers.IO) {
        val id = node.remoteId.ifBlank { error("Missing Google Drive file ID.") }
        val (url, finalFile) = when (node.mimeType) {
            "application/vnd.google-apps.document" -> {
                val f = if (destFile.extension.isBlank()) File(destFile.parentFile, "${destFile.name}.docx") else destFile
                "$apiBase/files/$id/export?mimeType=${urlEncode("application/vnd.openxmlformats-officedocument.wordprocessingml.document")}" to f
            }
            "application/vnd.google-apps.spreadsheet" -> {
                val f = if (destFile.extension.isBlank()) File(destFile.parentFile, "${destFile.name}.xlsx") else destFile
                "$apiBase/files/$id/export?mimeType=${urlEncode("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")}" to f
            }
            "application/vnd.google-apps.presentation" -> {
                val f = if (destFile.extension.isBlank()) File(destFile.parentFile, "${destFile.name}.pptx") else destFile
                "$apiBase/files/$id/export?mimeType=${urlEncode("application/vnd.openxmlformats-officedocument.presentationml.presentation")}" to f
            }
            else -> "$apiBase/files/$id?alt=media" to destFile
        }
        finalFile.parentFile?.mkdirs()

        var token = ensureFreshToken(forceRefresh = false)
        if (token.isBlank()) error("Google Drive is not signed in. Click Reconnect or edit account.")

        var res = sharedHttpClient.newCall(Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()).execute()
        if (res.code == 401 && hasRefreshCreds) {
            res.close()
            token = ensureFreshToken(forceRefresh = true, failedToken = token)
            res = sharedHttpClient.newCall(Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()).execute()
        }
        res.use { r ->
            if (r.code !in 200..299) {
                val errBody = runCatching { r.body?.string().orEmpty() }.getOrDefault("")
                val extraHint = if (r.code == 401) detectWrongTokenHint(token, "Google Drive") else ""
                val msg = formatGoogleApiError(r.code, errBody, "download", hasRefreshCreds)
                error(if (extraHint.isNotBlank()) "$msg $extraHint" else msg)
            }
            val body = r.body ?: error("Empty download body.")
            finalFile.outputStream().use { out -> body.byteStream().copyTo(out) }
        }
        finalFile
    }

    override suspend fun uploadFrom(localFile: File, mountName: String, targetFolderPathOrId: String, fileName: String): String = withContext(Dispatchers.IO) {
        if (targetFolderPathOrId.startsWith("UPDATE:")) {
            val fileId = targetFolderPathOrId.removePrefix("UPDATE:")
            val mimeType = ActionRouter.mimeTypeFor(localFile).toMediaType()
            return@withContext executeWithAuth(
                opName = "update",
                buildReq = { token ->
                    Request.Builder()
                        .url("$uploadBase/files/$fileId?uploadType=media")
                        .header("Authorization", "Bearer $token")
                        .patch(localFile.asRequestBody(mimeType))
                        .build()
                }
            ) { _, body -> JSONObject(body).optString("md5Checksum", "") }
        }
        val parentId = targetFolderPathOrId.ifBlank { "root" }.let { if (it == "/") "root" else it }
        val boundary = "koofrhub_${System.currentTimeMillis()}"
        val metaJson = JSONObject()
            .put("name", fileName)
            .put("parents", JSONArray().put(parentId))
            .toString()
        val tempFile = File.createTempFile("gd_mp_", ".tmp")
        try {
            tempFile.outputStream().use { out ->
                out.write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$metaJson\r\n".toByteArray(Charsets.UTF_8))
                out.write("--$boundary\r\nContent-Type: ${ActionRouter.mimeTypeFor(localFile)}\r\n\r\n".toByteArray(Charsets.UTF_8))
                localFile.inputStream().use { it.copyTo(out) }
                out.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
            }
            executeWithAuth(
                opName = "upload",
                buildReq = { token ->
                    Request.Builder()
                        .url("$uploadBase/files?uploadType=multipart&fields=id,md5Checksum")
                        .header("Authorization", "Bearer $token")
                        .post(tempFile.asRequestBody("multipart/related; boundary=$boundary".toMediaType()))
                        .build()
                }
            ) { _, body -> JSONObject(body).optString("md5Checksum", "") }
        } finally {
            tempFile.delete()
        }
    }

    override suspend fun createFolder(mountName: String, parentPathOrId: String, name: String, ignoreExisting: Boolean): String {
        val parentId = parentPathOrId.ifBlank { "root" }.let { if (it == "/") "root" else it }
        val meta = JSONObject()
            .put("name", name)
            .put("mimeType", "application/vnd.google-apps.folder")
            .put("parents", JSONArray().put(parentId))
            .toString()
        return executeWithAuth(
            opName = "createFolder",
            buildReq = { token ->
                Request.Builder()
                    .url("$apiBase/files?fields=id")
                    .header("Authorization", "Bearer $token")
                    .post(meta.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            }
        ) { _, body ->
            JSONObject(body).optString("id").ifBlank { error("Google Drive did not return created folder ID.") }
        }
    }

    override suspend fun renameOrMove(mountName: String, node: FileNode, newParentPathOrId: String, newName: String) {
        val id = node.remoteId.ifBlank { error("Missing Google Drive file ID.") }
        val meta = JSONObject().put("name", newName).toString()
        executeWithAuth(
            opName = "rename",
            buildReq = { token ->
                Request.Builder()
                    .url("$apiBase/files/$id")
                    .header("Authorization", "Bearer $token")
                    .patch(meta.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            }
        ) { _, _ -> }
    }

    override suspend fun delete(mountName: String, node: FileNode) {
        val id = node.remoteId.ifBlank { error("Missing Google Drive file ID.") }
        val meta = JSONObject().put("trashed", true).toString()
        executeWithAuth(
            opName = "trash",
            buildReq = { token ->
                Request.Builder()
                    .url("$apiBase/files/$id")
                    .header("Authorization", "Bearer $token")
                    .patch(meta.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            }
        ) { _, _ -> }
    }

    override suspend fun search(mountName: String, folderPathOrId: String, query: String): List<FileNode> {
        val qClean = query.trim()
        if (qClean.isEmpty()) return emptyList()
        val escaped = qClean.replace("\\", "\\\\").replace("'", "\\'")
        val q = "name contains '$escaped' and trashed = false"
        val fields = "files(id,name,mimeType,size,modifiedTime,thumbnailLink,webViewLink,md5Checksum)"
        val url = "$apiBase/files?q=${urlEncode(q)}&fields=${urlEncode(fields)}&pageSize=120&orderBy=folder,name&supportsAllDrives=true&includeItemsFromAllDrives=true"
        return executeWithAuth(
            opName = "search",
            buildReq = { token -> Request.Builder().url(url).header("Authorization", "Bearer $token").get().build() }
        ) { _, body ->
            val filesArr = JSONObject(body).optJSONArray("files") ?: JSONArray()
            (0 until filesArr.length()).map { i ->
                val o = filesArr.getJSONObject(i)
                val mime = o.optString("mimeType", "")
                val isDir = mime == "application/vnd.google-apps.folder"
                val id = o.getString("id")
                val name = o.optString("name", "Untitled")
                FileNode(
                    id = "rem|${account.id}|$id",
                    source = StorageSource.REMOTE,
                    accountId = account.id,
                    mountName = name,
                    path = "/$name",
                    remoteId = id,
                    name = name,
                    isDir = isDir,
                    sizeBytes = o.optString("size", "0").toLongOrNull() ?: 0L,
                    lastModifiedMs = parseHttpOrIsoDate(o.optString("modifiedTime", "")),
                    eTag = o.optString("md5Checksum", ""),
                    mimeType = mime,
                    thumbnailUrl = o.optString("thumbnailLink", ""),
                    webUrl = o.optString("webViewLink", "")
                )
            }
        }
    }

    override suspend fun headETag(mountName: String, node: FileNode): String {
        val id = node.remoteId.ifBlank { return "" }
        return runCatching {
            executeWithAuth(
                opName = "headETag",
                buildReq = { token ->
                    Request.Builder()
                        .url("$apiBase/files/$id?fields=md5Checksum")
                        .header("Authorization", "Bearer $token")
                        .get()
                        .build()
                }
            ) { _, body -> JSONObject(body).optString("md5Checksum", "") }
        }.getOrDefault("")
    }
}

// =========================================================================
// 4. ONEDRIVE (Microsoft Graph API v1.0 + Device Code Flow)
// =========================================================================
class OneDriveClient(
    override var account: CloudAccount,
    private val onAccountUpdated: (CloudAccount) -> Unit
) : RemoteStorageClient {
    private val graphBase = "https://graph.microsoft.com/v1.0/me/drive"

    override fun authHeader(): String = "Bearer ${sanitizeBearerToken(account.secret)}"

    override suspend fun discoverRoots(): List<RemoteRoot> = listOf(
        RemoteRoot(account.id, account.label, "root", "root", CloudKind.ONEDRIVE, true)
    )

    private val tokenMutex = Mutex()

    private val hasRefreshCreds: Boolean
        get() = account.refreshToken.isNotBlank() && account.clientId.isNotBlank()

    private suspend fun ensureFreshToken(forceRefresh: Boolean = false, failedToken: String? = null): String =
        tokenMutex.withLock {
            withContext(Dispatchers.IO) {
                val currentToken = sanitizeBearerToken(account.secret)
                val now = System.currentTimeMillis()
                val looksExpired = account.tokenExpiryMs > 0L && now >= account.tokenExpiryMs - 60_000L
                if (forceRefresh && failedToken != null && currentToken.isNotBlank() && currentToken != failedToken && !looksExpired) {
                    return@withContext currentToken
                }
                if (!forceRefresh && currentToken.isNotBlank() && !looksExpired) {
                    return@withContext currentToken
                }
                if (!hasRefreshCreds) {
                    return@withContext currentToken
                }
                val tenant = account.tenant.ifBlank { "common" }
                val form = FormBody.Builder()
                    .add("client_id", account.clientId.trim())
                    .add("refresh_token", account.refreshToken.trim())
                    .add("grant_type", "refresh_token")
                    .add("scope", "Files.ReadWrite offline_access")
                    .build()
                val req = Request.Builder()
                    .url("https://login.microsoftonline.com/$tenant/oauth2/v2.0/token")
                    .post(form)
                    .build()
                sharedHttpClient.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code !in 200..299) {
                        error(formatOAuthError("OneDrive", res.code, body))
                    }
                    val json = JSONObject(body)
                    val newAccess = sanitizeBearerToken(json.getString("access_token"))
                    val newRefresh = json.optString("refresh_token", account.refreshToken)
                    val expiresIn = json.optLong("expires_in", 3600L)
                    account = account.copy(
                        secret = newAccess,
                        refreshToken = newRefresh,
                        tokenExpiryMs = System.currentTimeMillis() + expiresIn * 1000L
                    )
                    onAccountUpdated(account)
                    newAccess
                }
            }
        }

    private suspend fun <T> executeWithAuth(
        opName: String,
        buildReq: (String) -> Request,
        handle: (code: Int, body: String) -> T
    ): T = withContext(Dispatchers.IO) {
        var token = ensureFreshToken(forceRefresh = false)
        if (token.isBlank()) {
            error("OneDrive is not signed in. Click Reconnect or edit account to sign in.")
        }
        var res = sharedHttpClient.newCall(buildReq(token)).execute()
        var code = res.code
        var body = res.use { it.body?.string().orEmpty() }

        if (code == 401 && hasRefreshCreds) {
            token = ensureFreshToken(forceRefresh = true, failedToken = token)
            res = sharedHttpClient.newCall(buildReq(token)).execute()
            code = res.code
            body = res.use { it.body?.string().orEmpty() }
        }

        if (code !in 200..299) {
            error(formatGraphApiError(code, body, opName, hasRefreshCreds))
        }
        handle(code, body)
    }

    override suspend fun list(mountName: String, folderPathOrId: String): List<FileNode> {
        val dl = '$'
        val qExpand = urlEncode("thumbnails(${dl}select=medium)")
        val url = if (folderPathOrId.isBlank() || folderPathOrId == "/" || folderPathOrId == "root") {
            "$graphBase/root/children?${dl}expand=$qExpand&${dl}top=200"
        } else {
            "$graphBase/items/$folderPathOrId/children?${dl}expand=$qExpand&${dl}top=200"
        }
        return executeWithAuth(
            opName = "list",
            buildReq = { token -> Request.Builder().url(url).header("Authorization", "Bearer $token").get().build() }
        ) { _, body ->
            val arr = JSONObject(body).optJSONArray("value") ?: JSONArray()
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val id = o.getString("id")
                val name = o.optString("name", "Untitled")
                val isDir = o.has("folder")
                val fileObj = o.optJSONObject("file")
                val thumbArr = o.optJSONArray("thumbnails")
                val thumbUrl = if (thumbArr != null && thumbArr.length() > 0) {
                    thumbArr.getJSONObject(0).optJSONObject("medium")?.optString("url", "").orEmpty()
                } else ""
                FileNode(
                    id = "rem|${account.id}|$id",
                    source = StorageSource.REMOTE,
                    accountId = account.id,
                    mountName = name,
                    path = "$folderPathOrId/$name",
                    remoteId = id,
                    name = name,
                    isDir = isDir,
                    sizeBytes = o.optLong("size", 0L),
                    lastModifiedMs = parseHttpOrIsoDate(o.optString("lastModifiedDateTime", "")),
                    eTag = o.optString("eTag", ""),
                    mimeType = fileObj?.optString("mimeType", "").orEmpty(),
                    thumbnailUrl = thumbUrl,
                    webUrl = o.optString("webUrl", "")
                )
            }
        }
    }

    override suspend fun downloadTo(mountName: String, node: FileNode, destFile: File): File = withContext(Dispatchers.IO) {
        val id = node.remoteId.ifBlank { error("Missing OneDrive item ID.") }
        destFile.parentFile?.mkdirs()
        val url = "$graphBase/items/$id/content"
        var token = ensureFreshToken(forceRefresh = false)
        if (token.isBlank()) error("OneDrive is not signed in. Click Reconnect or edit account.")

        var res = sharedHttpClient.newCall(Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()).execute()
        if (res.code == 401 && hasRefreshCreds) {
            res.close()
            token = ensureFreshToken(forceRefresh = true, failedToken = token)
            res = sharedHttpClient.newCall(Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()).execute()
        }
        res.use { r ->
            if (r.code !in 200..299) {
                val errBody = runCatching { r.body?.string().orEmpty() }.getOrDefault("")
                error(formatGraphApiError(r.code, errBody, "download", hasRefreshCreds))
            }
            val body = r.body ?: error("Empty download body.")
            destFile.outputStream().use { out -> body.byteStream().copyTo(out) }
        }
        destFile
    }

    override suspend fun uploadFrom(localFile: File, mountName: String, targetFolderPathOrId: String, fileName: String): String = withContext(Dispatchers.IO) {
        val isUpdate = targetFolderPathOrId.startsWith("UPDATE:")
        val endpoint = if (isUpdate) {
            "$graphBase/items/${targetFolderPathOrId.removePrefix("UPDATE:")}/content"
        } else if (targetFolderPathOrId.isBlank() || targetFolderPathOrId == "/" || targetFolderPathOrId == "root") {
            "$graphBase/root:/${urlEncode(fileName)}:/content"
        } else {
            "$graphBase/items/$targetFolderPathOrId:/${urlEncode(fileName)}:/content"
        }
        if (localFile.length() <= 4L * 1024L * 1024L) {
            val mimeType = ActionRouter.mimeTypeFor(localFile).toMediaType()
            return@withContext executeWithAuth(
                opName = "upload",
                buildReq = { token ->
                    Request.Builder()
                        .url(endpoint)
                        .header("Authorization", "Bearer $token")
                        .put(localFile.asRequestBody(mimeType))
                        .build()
                }
            ) { _, body -> JSONObject(body).optString("eTag", "") }
        } else {
            val sessionUrl = endpoint.replace(":/content", ":/createUploadSession")
            val payload = JSONObject().put("item", JSONObject().put("@microsoft.graph.conflictBehavior", "replace")).toString()
            val uploadUrl = executeWithAuth(
                opName = "uploadSession",
                buildReq = { token ->
                    Request.Builder()
                        .url(sessionUrl)
                        .header("Authorization", "Bearer $token")
                        .post(payload.toRequestBody("application/json".toMediaType()))
                        .build()
                }
            ) { _, body -> JSONObject(body).getString("uploadUrl") }

            val total = localFile.length()
            val chunkSize = 327680 * 8
            val buf = ByteArray(chunkSize)
            var offset = 0L
            var lastETag = ""
            FileInputStream(localFile).use { input ->
                while (offset < total) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    val end = offset + read - 1
                    val chunkBody = buf.copyOfRange(0, read).toRequestBody("application/octet-stream".toMediaType())
                    val chunkReq = Request.Builder()
                        .url(uploadUrl)
                        .header("Content-Range", "bytes $offset-$end/$total")
                        .put(chunkBody)
                        .build()
                    sharedHttpClient.newCall(chunkReq).execute().use { res ->
                        val b = res.body?.string().orEmpty()
                        if (res.code !in listOf(200, 201, 202)) {
                            error(formatGraphApiError(res.code, b, "uploadChunk", hasRefreshCreds))
                        }
                        if (res.code in 200..201) lastETag = runCatching { JSONObject(b).optString("eTag", "") }.getOrDefault("")
                    }
                    offset += read
                }
            }
            return@withContext lastETag
        }
    }

    override suspend fun createFolder(mountName: String, parentPathOrId: String, name: String, ignoreExisting: Boolean): String {
        val url = if (parentPathOrId.isBlank() || parentPathOrId == "/" || parentPathOrId == "root") {
            "$graphBase/root/children"
        } else "$graphBase/items/$parentPathOrId/children"
        val bodyJson = JSONObject()
            .put("name", name)
            .put("folder", JSONObject())
            .put("@microsoft.graph.conflictBehavior", "rename")
            .toString()
        return executeWithAuth(
            opName = "createFolder",
            buildReq = { token ->
                Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $token")
                    .post(bodyJson.toRequestBody("application/json".toMediaType()))
                    .build()
            }
        ) { _, body ->
            JSONObject(body).optString("id").ifBlank { error("OneDrive did not return created folder ID.") }
        }
    }

    override suspend fun renameOrMove(mountName: String, node: FileNode, newParentPathOrId: String, newName: String) {
        val id = node.remoteId.ifBlank { error("Missing OneDrive item ID.") }
        val bodyJson = JSONObject().put("name", newName).toString()
        executeWithAuth(
            opName = "rename",
            buildReq = { token ->
                Request.Builder()
                    .url("$graphBase/items/$id")
                    .header("Authorization", "Bearer $token")
                    .patch(bodyJson.toRequestBody("application/json".toMediaType()))
                    .build()
            }
        ) { _, _ -> }
    }

    override suspend fun delete(mountName: String, node: FileNode) {
        val id = node.remoteId.ifBlank { error("Missing OneDrive item ID.") }
        executeWithAuth(
            opName = "delete",
            buildReq = { token ->
                Request.Builder()
                    .url("$graphBase/items/$id")
                    .header("Authorization", "Bearer $token")
                    .delete()
                    .build()
            }
        ) { _, _ -> }
    }

    override suspend fun search(mountName: String, folderPathOrId: String, query: String): List<FileNode> {
        val qClean = query.trim()
        if (qClean.isEmpty()) return emptyList()
        val dl = '$'
        val encQ = urlEncode(qClean.replace("'", "''"))
        val url = "$graphBase/root/search(q='$encQ')?${dl}top=120"
        return executeWithAuth(
            opName = "search",
            buildReq = { token -> Request.Builder().url(url).header("Authorization", "Bearer $token").get().build() }
        ) { _, body ->
            val arr = JSONObject(body).optJSONArray("value") ?: JSONArray()
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val id = o.getString("id")
                val name = o.optString("name", "Untitled")
                val isDir = o.has("folder")
                val fileObj = o.optJSONObject("file")
                FileNode(
                    id = "rem|${account.id}|$id",
                    source = StorageSource.REMOTE,
                    accountId = account.id,
                    mountName = name,
                    path = "/$name",
                    remoteId = id,
                    name = name,
                    isDir = isDir,
                    sizeBytes = o.optLong("size", 0L),
                    lastModifiedMs = parseHttpOrIsoDate(o.optString("lastModifiedDateTime", "")),
                    eTag = o.optString("eTag", ""),
                    mimeType = fileObj?.optString("mimeType", "").orEmpty(),
                    webUrl = o.optString("webUrl", "")
                )
            }
        }
    }

    override suspend fun headETag(mountName: String, node: FileNode): String {
        val id = node.remoteId.ifBlank { return "" }
        val dl = '$'
        return runCatching {
            executeWithAuth(
                opName = "headETag",
                buildReq = { token ->
                    Request.Builder()
                        .url("$graphBase/items/$id?${dl}select=eTag")
                        .header("Authorization", "Bearer $token")
                        .get()
                        .build()
                }
            ) { _, body -> JSONObject(body).optString("eTag", "") }
        }.getOrDefault("")
    }
}

// =========================================================================
// 5. FTP / FTPS
// =========================================================================
class FtpClientAdapter(override val account: CloudAccount, private val useTls: Boolean) : RemoteStorageClient {
    override suspend fun discoverRoots(): List<RemoteRoot> = listOf(
        RemoteRoot(account.id, account.label, account.rootPath.ifBlank { "/" }, "", CloudKind.OTHER, true)
    )

    private inline fun <T> withClient(block: (FTPClient) -> T): T {
        val ftp = if (useTls) FTPSClient("TLS", false) else FTPClient()
        ftp.controlEncoding = "UTF-8"
        ftp.connectTimeout = 20_000
        try {
            val host = account.baseUrl.removePrefix("ftp://").removePrefix("ftps://").trim().trimEnd('/')
            ftp.connect(host, if (account.port > 0) account.port else 21)
            val ok = ftp.login(account.username.ifBlank { "anonymous" }, account.secret.ifBlank { "anonymous@" })
            if (!ok) error("FTP login failed for ${account.username}.")
            if (useTls && ftp is FTPSClient) {
                ftp.execPBSZ(0)
                ftp.execPROT("P")
            }
            ftp.enterLocalPassiveMode()
            ftp.setFileType(FTP.BINARY_FILE_TYPE)
            return block(ftp)
        } finally {
            runCatching { if (ftp.isConnected) { ftp.logout(); ftp.disconnect() } }
        }
    }

    override suspend fun list(mountName: String, folderPathOrId: String): List<FileNode> = withContext(Dispatchers.IO) {
        val norm = (if (folderPathOrId.startsWith("/")) folderPathOrId else "/$folderPathOrId").let {
            if (it.endsWith("/")) it else "$it/"
        }
        withClient { ftp ->
            ftp.listFiles(norm).filter { it.name != "." && it.name != ".." }.map { f ->
                val full = "$norm${f.name}${if (f.isDirectory) "/" else ""}".replace("//", "/")
                FileNode(
                    id = "rem|${account.id}|$full",
                    source = StorageSource.REMOTE,
                    accountId = account.id,
                    mountName = account.label,
                    path = full,
                    name = f.name,
                    isDir = f.isDirectory,
                    sizeBytes = f.size.coerceAtLeast(0L),
                    lastModifiedMs = f.timestamp?.timeInMillis ?: 0L
                )
            }
        }
    }

    override suspend fun downloadTo(mountName: String, node: FileNode, destFile: File): File = withContext(Dispatchers.IO) {
        destFile.parentFile?.mkdirs()
        withClient { ftp ->
            destFile.outputStream().use { out ->
                if (!ftp.retrieveFile(node.path, out)) error("FTP download failed: ${ftp.replyString}")
            }
        }
        destFile
    }

    override suspend fun uploadFrom(localFile: File, mountName: String, targetFolderPathOrId: String, fileName: String): String = withContext(Dispatchers.IO) {
        val rel = "${targetFolderPathOrId.trimEnd('/')}/$fileName".replace("//", "/")
        withClient { ftp ->
            localFile.inputStream().use { input ->
                if (!ftp.storeFile(rel, input)) error("FTP upload failed: ${ftp.replyString}")
            }
        }
        ""
    }

    override suspend fun createFolder(mountName: String, parentPathOrId: String, name: String, ignoreExisting: Boolean): String = withContext(Dispatchers.IO) {
        val rel = "${parentPathOrId.trimEnd('/')}/$name".replace("//", "/")
        withClient { ftp ->
            if (!ftp.makeDirectory(rel)) {
                val existsAsDir = ignoreExisting && ftp.changeWorkingDirectory(rel)
                if (!existsAsDir) error("FTP mkdir failed: ${ftp.replyString}")
            }
        }
        rel
    }

    override suspend fun renameOrMove(mountName: String, node: FileNode, newParentPathOrId: String, newName: String) = withContext(Dispatchers.IO) {
        val dst = "${newParentPathOrId.trimEnd('/')}/$newName".replace("//", "/")
        withClient { ftp ->
            if (!ftp.rename(node.path.trimEnd('/'), dst)) error("FTP rename failed: ${ftp.replyString}")
        }
    }

    override suspend fun delete(mountName: String, node: FileNode) = withContext(Dispatchers.IO) {
        withClient { ftp ->
            val ok = if (node.isDir) ftp.removeDirectory(node.path.trimEnd('/')) else ftp.deleteFile(node.path)
            if (!ok) error("FTP delete failed: ${ftp.replyString}")
        }
    }
}

// =========================================================================
// 6. SFTP
// =========================================================================
class SftpClientAdapter(override val account: CloudAccount) : RemoteStorageClient {
    override suspend fun discoverRoots(): List<RemoteRoot> = listOf(
        RemoteRoot(account.id, account.label, account.rootPath.ifBlank { "/" }, "", CloudKind.OTHER, true)
    )

    private inline fun <T> withSftp(block: (ChannelSftp) -> T): T {
        val jsch = JSch()
        val host = account.baseUrl.removePrefix("sftp://").trim().trimEnd('/')
        val port = if (account.port > 0) account.port else 22
        val session = jsch.getSession(account.username, host, port)
        session.setPassword(account.secret)
        session.setConfig("StrictHostKeyChecking", "no")
        session.timeout = 20_000
        session.connect(20_000)
        val channel = session.openChannel("sftp") as ChannelSftp
        try {
            channel.connect(20_000)
            return block(channel)
        } finally {
            runCatching { channel.disconnect() }
            runCatching { session.disconnect() }
        }
    }

    @Suppress("UNCHECKED_CAST")
    override suspend fun list(mountName: String, folderPathOrId: String): List<FileNode> = withContext(Dispatchers.IO) {
        val norm = (if (folderPathOrId.startsWith("/")) folderPathOrId else "/$folderPathOrId").let {
            if (it.endsWith("/")) it else "$it/"
        }
        withSftp { sftp ->
            val entries = sftp.ls(norm) as Vector<ChannelSftp.LsEntry>
            entries.filter { it.filename != "." && it.filename != ".." }.map { e ->
                val attrs: SftpATTRS = e.attrs
                val full = "$norm${e.filename}${if (attrs.isDir) "/" else ""}".replace("//", "/")
                FileNode(
                    id = "rem|${account.id}|$full",
                    source = StorageSource.REMOTE,
                    accountId = account.id,
                    mountName = account.label,
                    path = full,
                    name = e.filename,
                    isDir = attrs.isDir,
                    sizeBytes = attrs.size.coerceAtLeast(0L),
                    lastModifiedMs = attrs.mTime.toLong() * 1000L
                )
            }
        }
    }

    override suspend fun downloadTo(mountName: String, node: FileNode, destFile: File): File = withContext(Dispatchers.IO) {
        destFile.parentFile?.mkdirs()
        withSftp { sftp ->
            destFile.outputStream().use { out -> sftp.get(node.path, out) }
        }
        destFile
    }

    override suspend fun uploadFrom(localFile: File, mountName: String, targetFolderPathOrId: String, fileName: String): String = withContext(Dispatchers.IO) {
        val rel = "${targetFolderPathOrId.trimEnd('/')}/$fileName".replace("//", "/")
        withSftp { sftp ->
            localFile.inputStream().use { input -> sftp.put(input, rel) }
        }
        ""
    }

    override suspend fun createFolder(mountName: String, parentPathOrId: String, name: String, ignoreExisting: Boolean): String = withContext(Dispatchers.IO) {
        val rel = "${parentPathOrId.trimEnd('/')}/$name".replace("//", "/")
        withSftp { sftp ->
            try {
                sftp.mkdir(rel)
            } catch (e: Exception) {
                val existsAsDir = ignoreExisting && runCatching { sftp.stat(rel).isDir }.getOrDefault(false)
                if (!existsAsDir) throw e
            }
        }
        rel
    }

    override suspend fun renameOrMove(mountName: String, node: FileNode, newParentPathOrId: String, newName: String) = withContext(Dispatchers.IO) {
        val dst = "${newParentPathOrId.trimEnd('/')}/$newName".replace("//", "/")
        withSftp { sftp -> sftp.rename(node.path.trimEnd('/'), dst) }
    }

    override suspend fun delete(mountName: String, node: FileNode) = withContext(Dispatchers.IO) {
        withSftp { sftp ->
            if (node.isDir) sftp.rmdir(node.path.trimEnd('/')) else sftp.rm(node.path)
        }
    }
}

// =========================================================================
// OAUTH HELPERS (Google Drive PKCE Loopback + OneDrive Device Code Flow)
// =========================================================================
object OAuthHelper {
    data class TokenResult(val accessToken: String, val refreshToken: String, val expiresInSec: Long)

    suspend fun startOneDriveDeviceCode(clientId: String, tenant: String): Triple<String, String, Triple<String, Long, Long>> =
        withContext(Dispatchers.IO) {
            val cleanTenant = tenant.ifBlank { "common" }
            val form = FormBody.Builder()
                .add("client_id", clientId.trim())
                .add("scope", "Files.ReadWrite offline_access")
                .build()
            val req = Request.Builder()
                .url("https://login.microsoftonline.com/$cleanTenant/oauth2/v2.0/devicecode")
                .post(form)
                .build()
            sharedHttpClient.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.code !in 200..299) error(formatOAuthError("OneDrive", res.code, body))
                val j = JSONObject(body)
                Triple(
                    j.getString("user_code"),
                    j.getString("verification_uri"),
                    Triple(
                        j.getString("device_code"),
                        j.optLong("interval", 5L),
                        j.optLong("expires_in", 900L)
                    )
                )
            }
        }

    suspend fun pollOneDriveDeviceToken(
        clientId: String,
        tenant: String,
        deviceCode: String,
        intervalSec: Long,
        expiresInSec: Long
    ): TokenResult = withContext(Dispatchers.IO) {
        val cleanTenant = tenant.ifBlank { "common" }
        val deadline = System.currentTimeMillis() + expiresInSec * 1000L
        var delayMs = intervalSec.coerceAtLeast(3L) * 1000L
        while (System.currentTimeMillis() < deadline) {
            delay(delayMs)
            val form = FormBody.Builder()
                .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                .add("client_id", clientId.trim())
                .add("device_code", deviceCode)
                .build()
            val req = Request.Builder()
                .url("https://login.microsoftonline.com/$cleanTenant/oauth2/v2.0/token")
                .post(form)
                .build()
            sharedHttpClient.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.code in 200..299) {
                    val j = JSONObject(body)
                    return@withContext TokenResult(
                        accessToken = sanitizeBearerToken(j.getString("access_token")),
                        refreshToken = j.optString("refresh_token", ""),
                        expiresInSec = j.optLong("expires_in", 3600L)
                    )
                }
                val err = runCatching { JSONObject(body).optString("error", "") }.getOrDefault("")
                when (err) {
                    "authorization_pending" -> {}
                    "slow_down" -> delayMs += 5000L
                    "access_denied" -> error("Sign-in cancelled.")
                    "expired_token" -> error("Device code expired. Try again.")
                    else -> error(formatOAuthError("OneDrive", res.code, body))
                }
            }
        }
        error("Device code timed out.")
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(48)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun codeChallengeS256(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    suspend fun authorizeGoogleDrivePkce(
        clientId: String,
        clientSecret: String,
        openBrowser: (String) -> Unit
    ): TokenResult = withContext(Dispatchers.IO) {
        val verifier = generateCodeVerifier()
        val challenge = codeChallengeS256(verifier)
        ServerSocket(0).use { server ->
            server.soTimeout = 180_000
            val port = server.localPort
            val redirectUri = "http://127.0.0.1:$port/callback"
            val authUrl = "https://accounts.google.com/o/oauth2/v2/auth" +
                "?client_id=${urlEncode(clientId.trim())}" +
                "&redirect_uri=${urlEncode(redirectUri)}" +
                "&response_type=code" +
                "&scope=${urlEncode("https://www.googleapis.com/auth/drive")}" +
                "&access_type=offline&prompt=consent" +
                "&code_challenge=${urlEncode(challenge)}" +
                "&code_challenge_method=S256"

            withContext(Dispatchers.Main) { openBrowser(authUrl) }

            val deadline = System.currentTimeMillis() + 180_000L
            var code = ""
            var authError = ""
            while (System.currentTimeMillis() < deadline) {
                val remaining = (deadline - System.currentTimeMillis()).coerceAtLeast(1_000L)
                server.soTimeout = remaining.toInt()
                val socket = server.accept()
                var matchedCallback = false
                runCatching {
                    socket.use { s ->
                        val reader = s.getInputStream().bufferedReader(Charsets.UTF_8)
                        val reqLine = reader.readLine().orEmpty()
                        val pathWithQuery = reqLine.substringAfter(" ", "").substringBefore(" ")
                        if (pathWithQuery.startsWith("/callback")) {
                            matchedCallback = true
                            val queryPart = pathWithQuery.substringAfter("?", "")
                            val params = queryPart.split("&").mapNotNull { kv ->
                                val idx = kv.indexOf('=')
                                if (idx > 0) kv.substring(0, idx) to urlDecode(kv.substring(idx + 1)) else null
                            }.toMap()
                            code = params["code"].orEmpty()
                            authError = params["error"].orEmpty()
                            val okHtml = if (code.isNotBlank()) {
                                "<html><body style='font-family:-apple-system,sans-serif;text-align:center;padding:48px'><h2>Connected to Google Drive</h2><p>You can close this tab and return to Koofr Hub.</p></body></html>"
                            } else {
                                "<html><body style='font-family:-apple-system,sans-serif;text-align:center;padding:48px'><h2>Authorization failed</h2><p>$authError</p></body></html>"
                            }
                            val bytes = okHtml.toByteArray(Charsets.UTF_8)
                            val out = s.getOutputStream()
                            out.write("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=UTF-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                            out.write(bytes)
                            out.flush()
                        } else {
                            runCatching {
                                val out = s.getOutputStream()
                                out.write("HTTP/1.1 204 No Content\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                                out.flush()
                            }
                        }
                    }
                }
                if (matchedCallback) break
            }
            if (code.isBlank()) {
                val msg = if (authError.isNotBlank()) "Google authorization cancelled/denied ($authError)." else "Google authorization did not return a code."
                error(msg)
            }

            val formB = FormBody.Builder()
                .add("code", code)
                .add("client_id", clientId.trim())
                .add("redirect_uri", redirectUri)
                .add("grant_type", "authorization_code")
                .add("code_verifier", verifier)
            if (clientSecret.isNotBlank()) formB.add("client_secret", clientSecret.trim())

            val tokenReq = Request.Builder()
                .url("https://oauth2.googleapis.com/token")
                .post(formB.build())
                .build()
            sharedHttpClient.newCall(tokenReq).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.code !in 200..299) error(formatOAuthError("Google Drive", res.code, body))
                val j = JSONObject(body)
                TokenResult(
                    accessToken = sanitizeBearerToken(j.getString("access_token")),
                    refreshToken = j.optString("refresh_token", ""),
                    expiresInSec = j.optLong("expires_in", 3600L)
                )
            }
        }
    }
}
