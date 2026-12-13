package com.example.koofrhub.macos

import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class SecretStore {
    val appSupportDir: File = File(
        System.getProperty("user.home"),
        "Library/Application Support/KoofrHubMac"
    ).apply { mkdirs() }

    private val keyFile = File(appSupportDir, ".master.key")
    private val stateFile = File(appSupportDir, "hub_state.json")
    private val aad = "com.example.koofrhub.macos.v1".toByteArray(Charsets.UTF_8)

    private val secretKey: SecretKey by lazy {
        if (keyFile.exists() && keyFile.length() == 32L) {
            SecretKeySpec(keyFile.readBytes(), "AES")
        } else {
            val kg = KeyGenerator.getInstance("AES").apply { init(256) }
            val generated = kg.generateKey()
            keyFile.writeBytes(generated.encoded)
            runCatching {
                Files.setPosixFilePermissions(
                    keyFile.toPath(),
                    PosixFilePermissions.fromString("rw-------")
                )
            }
            generated
        }
    }

    private fun readRoot(): JSONObject {
        if (!stateFile.exists()) return JSONObject()
        return runCatching { JSONObject(stateFile.readText(Charsets.UTF_8)) }.getOrDefault(JSONObject())
    }

    private fun writeRoot(root: JSONObject) {
        val tmp = File(appSupportDir, "hub_state.json.tmp")
        tmp.writeText(root.toString(2), Charsets.UTF_8)
        tmp.renameTo(stateFile)
    }

    fun loadConfig(): HubConfig {
        val p = readRoot()
        val rawUrl = p.optString("print_url", "")
        val mode = p.optString("print_mode", "").let {
            runCatching { PrintMode.valueOf(it) }.getOrNull()
        } ?: if (rawUrl.isBlank()) PrintMode.EMBEDDED else PrintMode.HOSTED
        return HubConfig(
            printPortalUrl = rawUrl,
            printMode = mode,
            defaultUploadAccountId = p.optString("default_upload_acc", ""),
            defaultUploadMount = p.optString("default_upload_mount", ""),
            viewMode = p.optString("view_mode", "").let {
                runCatching { DesktopViewMode.valueOf(it) }.getOrNull()
            } ?: DesktopViewMode.LIST,
            sortField = p.optString("sort_field", "").let {
                runCatching { SortField.valueOf(it) }.getOrNull()
            } ?: SortField.NAME,
            sortAscending = p.optBoolean("sort_asc", true),
            accentStyle = p.optString("accent_style", "").let {
                runCatching { AccentStyle.valueOf(it) }.getOrNull()
            } ?: AccentStyle.FINDER_BLUE,
            themeMode = p.optString("theme_mode", "").let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            mapLayerStyle = p.optString("map_layer", "").let {
                runCatching { MapLayerStyle.valueOf(it) }.getOrNull()
            } ?: MapLayerStyle.STREET,
            useRecycleBin = p.optBoolean("use_recycle_bin", true),
            showHiddenFiles = p.optBoolean("show_hidden_files", false),
            photoGridColumns = p.optInt("photo_grid_cols", 5).coerceIn(3, 8)
        )
    }

    fun saveConfig(config: HubConfig) {
        val root = readRoot()
        root.put("print_url", config.printPortalUrl.trim())
        root.put("print_mode", config.printMode.name)
        root.put("default_upload_acc", config.defaultUploadAccountId)
        root.put("default_upload_mount", config.defaultUploadMount)
        root.put("view_mode", config.viewMode.name)
        root.put("sort_field", config.sortField.name)
        root.put("sort_asc", config.sortAscending)
        root.put("accent_style", config.accentStyle.name)
        root.put("theme_mode", config.themeMode.name)
        root.put("map_layer", config.mapLayerStyle.name)
        root.put("use_recycle_bin", config.useRecycleBin)
        root.put("show_hidden_files", config.showHiddenFiles)
        root.put("photo_grid_cols", config.photoGridColumns.coerceIn(3, 8))
        writeRoot(root)
    }

    fun loadAccounts(): List<CloudAccount> {
        val enc = readRoot().optString("accounts_enc", "")
        if (enc.isBlank()) return emptyList()
        val raw = runCatching { decrypt(enc) }.getOrDefault("")
        return Formatters.deserializeAccounts(raw)
    }

    fun saveAccounts(accounts: List<CloudAccount>) {
        val root = readRoot()
        root.put("accounts_enc", encrypt(Formatters.serializeAccounts(accounts)))
        writeRoot(root)
    }

    fun loadPinnedItems(defaults: List<PinnedItem>): List<PinnedItem> {
        val root = readRoot()
        if (!root.has("pinned_items_json")) return defaults
        return Formatters.deserializePins(root.optString("pinned_items_json", ""))
    }

    fun savePinnedItems(items: List<PinnedItem>) {
        val root = readRoot()
        root.put("pinned_items_json", Formatters.serializePins(items))
        writeRoot(root)
    }

    fun loadPendingEdits(): List<PendingEdit> =
        Formatters.deserializePendingEdits(readRoot().optString("pending_edits_json", ""))

    fun savePendingEdits(edits: List<PendingEdit>) {
        val root = readRoot()
        root.put("pending_edits_json", Formatters.serializePendingEdits(edits))
        writeRoot(root)
    }

    fun loadTrash(): List<TrashEntry> =
        Formatters.deserializeTrash(readRoot().optString("trash_manifest_json", ""))

    fun saveTrash(entries: List<TrashEntry>) {
        val root = readRoot()
        root.put("trash_manifest_json", Formatters.serializeTrash(entries))
        writeRoot(root)
    }

    fun loadFavoritePhotos(): Set<String> =
        Formatters.deserializeStringSet(readRoot().optString("favorite_photos_json", ""))

    fun saveFavoritePhotos(keys: Set<String>) {
        val root = readRoot()
        root.put("favorite_photos_json", Formatters.serializeStringSet(keys))
        writeRoot(root)
    }

    fun loadCustomPhotoFolders(): List<String> =
        Formatters.deserializeStringSet(readRoot().optString("custom_photo_folders", "")).toList()

    fun saveCustomPhotoFolders(paths: List<String>) {
        val root = readRoot()
        root.put("custom_photo_folders", Formatters.serializeStringSet(paths.toSet()))
        writeRoot(root)
    }

    private fun encrypt(plain: String): String {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        cipher.updateAAD(aad)
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(iv + encrypted)
    }

    private fun decrypt(encoded: String): String {
        val all = Base64.getDecoder().decode(encoded)
        val iv = all.copyOfRange(0, 12)
        val body = all.copyOfRange(12, all.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        cipher.updateAAD(aad)
        return String(cipher.doFinal(body), Charsets.UTF_8)
    }
}
