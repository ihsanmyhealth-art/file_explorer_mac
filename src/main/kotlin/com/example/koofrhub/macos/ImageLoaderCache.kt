package com.example.koofrhub.macos

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jetbrains.skia.Image as SkiaImage
import java.io.File
import java.util.Collections
import java.util.concurrent.TimeUnit

object ImageLoaderCache {
    private val cache: MutableMap<String, ImageBitmap> = Collections.synchronizedMap(
        object : LinkedHashMap<String, ImageBitmap>(180, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean {
                return size > 240
            }
        }
    )

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    suspend fun loadPhotoBitmap(item: PhotoItem): ImageBitmap? {
        val key = "${item.id}|${item.localPath}|${item.remoteUrl}"
        cache[key]?.let { return it }

        return withContext(Dispatchers.IO) {
            val bytes = when {
                !item.isRemote && item.localPath.isNotBlank() -> {
                    val f = File(item.localPath)
                    if (f.exists() && f.isFile && f.length() in 1L..(40L * 1024L * 1024L)) {
                        runCatching { f.readBytes() }.getOrNull()
                    } else null
                }
                item.isRemote && item.remoteUrl.isNotBlank() -> {
                    runCatching {
                        val reqB = Request.Builder().url(item.remoteUrl).get()
                        if (!item.authHeader.isNullOrBlank()) {
                            reqB.header("Authorization", item.authHeader)
                        }
                        httpClient.newCall(reqB.build()).execute().use { res ->
                            if (res.isSuccessful) res.body?.bytes() else null
                        }
                    }.getOrNull()
                }
                else -> null
            } ?: return@withContext null

            runCatching {
                val bmp = SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
                cache[key] = bmp
                bmp
            }.getOrNull()
        }
    }

    suspend fun loadFileBitmap(file: File): ImageBitmap? {
        val key = "file|${file.absolutePath}|${file.lastModified()}"
        cache[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            if (!file.exists() || !file.isFile || file.length() !in 1L..(40L * 1024L * 1024L)) return@withContext null
            runCatching {
                val bmp = SkiaImage.makeFromEncoded(file.readBytes()).toComposeImageBitmap()
                cache[key] = bmp
                bmp
            }.getOrNull()
        }
    }

    suspend fun loadUrlBitmap(url: String, diskFile: File? = null): ImageBitmap? {
        cache[url]?.let { return it }
        return withContext(Dispatchers.IO) {
            if (diskFile != null && diskFile.exists() && diskFile.length() > 0L) {
                val fromDisk = runCatching {
                    SkiaImage.makeFromEncoded(diskFile.readBytes()).toComposeImageBitmap()
                }.getOrNull()
                if (fromDisk != null) {
                    cache[url] = fromDisk
                    return@withContext fromDisk
                }
            }
            val bytes = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "KoofrHubMac/1.0 (personal-photo-explorer; macos)")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { res ->
                    if (res.isSuccessful) res.body?.bytes() else null
                }
            }.getOrNull() ?: return@withContext null

            if (diskFile != null) {
                runCatching {
                    diskFile.parentFile?.mkdirs()
                    diskFile.writeBytes(bytes)
                }
            }
            runCatching {
                val bmp = SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
                cache[url] = bmp
                bmp
            }.getOrNull()
        }
    }
}

@Composable
fun rememberPhotoBitmap(item: PhotoItem): ImageBitmap? {
    var bmp by remember(item.id, item.localPath, item.remoteUrl) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(item.id, item.localPath, item.remoteUrl, item.authHeader) {
        bmp = ImageLoaderCache.loadPhotoBitmap(item)
    }
    return bmp
}
