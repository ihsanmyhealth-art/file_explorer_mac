package com.example.koofrhub.macos

import com.sun.net.httpserver.HttpServer
import org.json.JSONObject
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLDecoder
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

object ActionRouter {
    const val GEMINI_WEB_URL = "https://gemini.google.com/app"

    val cacheDir: File by lazy {
        File(System.getProperty("user.home"), "Library/Caches/KoofrHubMac").apply { mkdirs() }
    }

    fun mimeTypeFor(file: File): String {
        return when (file.extension.lowercase()) {
            "pdf" -> "application/pdf"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "doc" -> "application/msword"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "xls" -> "application/vnd.ms-excel"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "ppt" -> "application/vnd.ms-powerpoint"
            "txt", "md", "log" -> "text/plain"
            "csv" -> "text/csv"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "heic", "heif" -> "image/heic"
            "gif" -> "image/gif"
            "mp4", "m4v" -> "video/mp4"
            "mov" -> "video/quicktime"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "zip" -> "application/zip"
            else -> "application/octet-stream"
        }
    }

    fun copyToClipboard(text: String) {
        runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        }
    }

    fun openWithDefaultApp(localFile: File) {
        if (!localFile.exists()) return
        runCatching {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(localFile)
            } else {
                ProcessBuilder("open", localFile.absolutePath).start()
            }
        }.onFailure {
            runCatching { ProcessBuilder("open", localFile.absolutePath).start() }
        }
    }

    fun openWithChooser(localFile: File) {
        if (!localFile.exists()) return
        val appDialog = FileDialog(null as Frame?, "Choose Application to Open \"${localFile.name}\"", FileDialog.LOAD).apply {
            directory = "/Applications"
            isVisible = true
        }
        val dir = appDialog.directory
        val file = appDialog.file
        if (!dir.isNullOrBlank() && !file.isNullOrBlank()) {
            val chosenApp = File(dir, file)
            runCatching {
                ProcessBuilder("open", "-a", chosenApp.absolutePath, localFile.absolutePath).start()
            }.onFailure {
                openWithDefaultApp(localFile)
            }
        }
    }

    fun revealInFinder(localFile: File) {
        if (!localFile.exists()) return
        runCatching { ProcessBuilder("open", "-R", localFile.absolutePath).start() }
    }

    fun openInBrowser(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return false
        val normalized = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else "https://$trimmed"
        return runCatching {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI(normalized))
            } else {
                ProcessBuilder("open", normalized).start()
            }
            true
        }.getOrDefault(false)
    }

    fun openInMaps(lat: Double, lon: Double) {
        openInBrowser("https://maps.apple.com/?ll=$lat,$lon&q=$lat,$lon")
    }

    fun pickFilesNative(title: String = "Select Files to Import"): List<File> {
        val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD).apply {
            isMultipleMode = true
            isVisible = true
        }
        return dialog.files?.toList().orEmpty()
    }

    fun pickFolderNative(title: String = "Select Folder"): File? {
        System.setProperty("apple.awt.fileDialogForDirectories", "true")
        return try {
            val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD).apply {
                isMultipleMode = false
                isVisible = true
            }
            val dir = dialog.directory ?: return null
            val file = dialog.file ?: return File(dir)
            File(dir, file)
        } finally {
            System.setProperty("apple.awt.fileDialogForDirectories", "false")
        }
    }

    fun openPrintToolEmbedded(localFile: File?) {
        val url = PrintToolBridgeServer.launchWithFile(localFile)
        openInBrowser(url)
    }

    fun editCacheFile(accountId: String, mountName: String, remotePathOrId: String): File {
        val safeName = "${accountId}_${mountName}_${remotePathOrId.trim('/').replace("/", "__")}"
            .map { if (it.isLetterOrDigit() || it in setOf('.', '-', '_')) it else '_' }
            .joinToString("")
        return File(File(cacheDir, "editing").apply { mkdirs() }, safeName.takeLast(120))
    }

    fun shareCacheFile(fileName: String): File {
        val safe = fileName.map { if (it in setOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')) '_' else it }.joinToString("")
        return File(File(cacheDir, "share").apply { mkdirs() }, safe)
    }

    fun hasLocalChanges(edit: PendingEdit): Boolean {
        val f = File(edit.localFilePath)
        return f.exists() && (f.lastModified() > edit.baselineModifiedMs || f.length() != edit.baselineSize)
    }
}

object PrintToolBridgeServer {
    private data class OutputSession(val mode: String, val fileName: String, val file: File, val out: BufferedOutputStream)

    private var server: HttpServer? = null
    private var port: Int = 0
    @Volatile private var pendingFile: File? = null
    private val sessions = ConcurrentHashMap<String, OutputSession>()

    private val bridgeShimScript = """
<script>
(function() {
  if (window.AndroidPrintBridge) return;
  function syncGet(path) {
    const xhr = new XMLHttpRequest();
    xhr.open('GET', path, false);
    xhr.send(null);
    return xhr.status >= 200 && xhr.status < 300 ? xhr.responseText : '';
  }
  function syncPost(path, body) {
    const xhr = new XMLHttpRequest();
    xhr.open('POST', path, false);
    xhr.setRequestHeader('Content-Type', 'application/json;charset=UTF-8');
    xhr.send(JSON.stringify(body || {}));
    return xhr.status >= 200 && xhr.status < 300 ? xhr.responseText : '';
  }
  window.AndroidPrintBridge = {
    hasPendingFile: () => syncGet('/bridge/hasPending') === 'true',
    getPendingFileName: () => syncGet('/bridge/pendingName'),
    getPendingFileMime: () => syncGet('/bridge/pendingMime'),
    getPendingFileSize: () => Number(syncGet('/bridge/pendingSize') || '0'),
    getPendingFileChunk: (offset, length) => syncGet('/bridge/pendingChunk?offset=' + offset + '&length=' + length),
    clearPendingFile: () => { syncPost('/bridge/clearPending', {}); },
    openExternalUrl: (url) => { syncPost('/bridge/openUrl', { url: url }); },
    notifyError: (msg) => { console.error('PrintTool:', msg); },
    beginOutput: (mode, fileName) => syncPost('/bridge/beginOutput', { mode: mode, fileName: fileName }),
    appendOutputChunk: (token, b64) => syncPost('/bridge/appendChunk', { token: token, data: b64 }) === 'true',
    finishOutput: (token) => syncPost('/bridge/finishOutput', { token: token }) === 'true',
    abortOutput: (token) => { syncPost('/bridge/abortOutput', { token: token }); }
  };
  window.addEventListener('load', () => {
    setTimeout(() => {
      if (window.__loadPendingAndroidFileIfAny) window.__loadPendingAndroidFileIfAny();
    }, 350);
  });
})();
</script>
""".trimIndent()

    @Synchronized
    fun ensureStarted(): Int {
        if (server != null && port > 0) return port
        val srv = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        srv.executor = Executors.newCachedThreadPool()

        srv.createContext("/") { ex ->
            val rawHtml = this::class.java.classLoader.getResourceAsStream("print_tool.html")
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: "<html><body><h3>print_tool.html not found in resources</h3></body></html>"
            val injected = if (rawHtml.contains("</head>", ignoreCase = true)) {
                rawHtml.replaceFirst("</head>", "$bridgeShimScript\n</head>", ignoreCase = true)
            } else {
                bridgeShimScript + rawHtml
            }
            val bytes = injected.toByteArray(Charsets.UTF_8)
            ex.responseHeaders.add("Content-Type", "text/html; charset=UTF-8")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }

        srv.createContext("/bridge/hasPending") { ex ->
            respondText(ex, if (pendingFile?.exists() == true) "true" else "false")
        }
        srv.createContext("/bridge/pendingName") { ex ->
            respondText(ex, pendingFile?.name.orEmpty())
        }
        srv.createContext("/bridge/pendingMime") { ex ->
            respondText(ex, pendingFile?.let { ActionRouter.mimeTypeFor(it) } ?: "application/octet-stream")
        }
        srv.createContext("/bridge/pendingSize") { ex ->
            respondText(ex, (pendingFile?.length() ?: 0L).toString())
        }
        srv.createContext("/bridge/pendingChunk") { ex ->
            val params = parseQuery(ex.requestURI.rawQuery.orEmpty())
            val offset = params["offset"]?.toLongOrNull() ?: 0L
            val length = params["length"]?.toIntOrNull() ?: 0
            val f = pendingFile
            val encoded = if (f != null && f.exists() && length > 0) {
                runCatching {
                    RandomAccessFile(f, "r").use { raf ->
                        raf.seek(offset)
                        val buf = ByteArray(length)
                        val read = raf.read(buf)
                        if (read <= 0) "" else Base64.getEncoder().encodeToString(buf.copyOf(read))
                    }
                }.getOrDefault("")
            } else ""
            respondText(ex, encoded)
        }
        srv.createContext("/bridge/clearPending") { ex ->
            pendingFile = null
            respondText(ex, "ok")
        }
        srv.createContext("/bridge/openUrl") { ex ->
            val body = JSONObject(ex.requestBody.bufferedReader(Charsets.UTF_8).readText())
            ActionRouter.openInBrowser(body.optString("url"))
            respondText(ex, "ok")
        }
        srv.createContext("/bridge/beginOutput") { ex ->
            val body = JSONObject(ex.requestBody.bufferedReader(Charsets.UTF_8).readText())
            val mode = body.optString("mode", "print")
            val fileName = body.optString("fileName", "document.pdf")
            val token = UUID.randomUUID().toString()
            val safe = fileName.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "document" }
            val outFile = File(LocalRepository.printQueueDir, "${safe}_${System.currentTimeMillis() % 100000}.pdf")
            sessions[token] = OutputSession(mode, fileName, outFile, BufferedOutputStream(FileOutputStream(outFile)))
            respondText(ex, token)
        }
        srv.createContext("/bridge/appendChunk") { ex ->
            val body = JSONObject(ex.requestBody.bufferedReader(Charsets.UTF_8).readText())
            val token = body.optString("token")
            val data = body.optString("data")
            val s = sessions[token]
            val ok = if (s != null && data.isNotEmpty()) {
                runCatching {
                    s.out.write(Base64.getDecoder().decode(data))
                    true
                }.getOrDefault(false)
            } else false
            respondText(ex, if (ok) "true" else "false")
        }
        srv.createContext("/bridge/finishOutput") { ex ->
            val body = JSONObject(ex.requestBody.bufferedReader(Charsets.UTF_8).readText())
            val token = body.optString("token")
            val s = sessions.remove(token)
            val ok = if (s != null) {
                runCatching {
                    s.out.flush()
                    s.out.close()
                    if (s.mode == "print" && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.PRINT)) {
                        runCatching { Desktop.getDesktop().print(s.file) }.onFailure { ActionRouter.openWithDefaultApp(s.file) }
                    } else {
                        ActionRouter.openWithDefaultApp(s.file)
                    }
                    true
                }.getOrDefault(false)
            } else false
            respondText(ex, if (ok) "true" else "false")
        }
        srv.createContext("/bridge/abortOutput") { ex ->
            val body = JSONObject(ex.requestBody.bufferedReader(Charsets.UTF_8).readText())
            sessions.remove(body.optString("token"))?.let {
                runCatching { it.out.close() }
                runCatching { it.file.delete() }
            }
            respondText(ex, "ok")
        }

        srv.start()
        server = srv
        port = srv.address.port
        return port
    }

    fun launchWithFile(file: File?): String {
        val p = ensureStarted()
        pendingFile = if (file != null && file.exists()) file else null
        return "http://127.0.0.1:$p/?t=${System.currentTimeMillis()}"
    }

    private fun respondText(ex: com.sun.net.httpserver.HttpExchange, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        ex.responseHeaders.add("Content-Type", "text/plain; charset=UTF-8")
        ex.sendResponseHeaders(200, bytes.size.toLong())
        ex.responseBody.use { it.write(bytes) }
    }

    private fun parseQuery(raw: String): Map<String, String> =
        raw.split("&").mapNotNull { kv ->
            val idx = kv.indexOf('=')
            if (idx > 0) kv.substring(0, idx) to URLDecoder.decode(kv.substring(idx + 1), "UTF-8") else null
        }.toMap()
}
