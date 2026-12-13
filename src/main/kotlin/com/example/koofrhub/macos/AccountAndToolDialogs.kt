package com.example.koofrhub.macos

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private fun cleanManualToken(raw: String): String {
    var t = raw.trim().replace("\r", "").replace("\n", "")
    if (t.startsWith("{") && t.contains("access_token")) {
        runCatching {
            val extracted = org.json.JSONObject(t).optString("access_token", "").trim()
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

private fun accountAuthSummary(acc: CloudAccount): Pair<String, Boolean> {
    return when (acc.type) {
        CloudAccountType.KOOFR -> {
            if (acc.username.isNotBlank() && acc.secret.isNotBlank()) "App password saved" to true
            else "Missing email or app password" to false
        }
        CloudAccountType.WEBDAV -> {
            if (acc.baseUrl.isNotBlank()) "WebDAV URL configured" to true
            else "Missing server URL" to false
        }
        CloudAccountType.GOOGLE_DRIVE -> when {
            acc.refreshToken.isNotBlank() && acc.clientId.isNotBlank() -> {
                val expired = acc.tokenExpiryMs > 0L && System.currentTimeMillis() >= acc.tokenExpiryMs
                if (expired) "Signed in (will auto-refresh)" to true
                else "Connected (auto-refresh)" to true
            }
            acc.secret.isNotBlank() -> "Manual token (expires ~1 hr)" to false
            else -> "Not signed in" to false
        }
        CloudAccountType.ONEDRIVE -> when {
            acc.refreshToken.isNotBlank() && acc.clientId.isNotBlank() -> "Connected (auto-refresh)" to true
            acc.secret.isNotBlank() -> "Manual token (expires ~1 hr)" to false
            else -> "Not signed in" to false
        }
        CloudAccountType.FTP, CloudAccountType.FTPS, CloudAccountType.SFTP -> {
            if (acc.baseUrl.isNotBlank()) "${acc.baseUrl}:${acc.port}" to true
            else "Missing host address" to false
        }
    }
}

@Composable
private fun SecretOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    var revealed by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (revealed) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { revealed = !revealed }) {
                Icon(
                    if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (revealed) "Hide" else "Show",
                    modifier = Modifier.size(18.dp)
                )
            }
        },
        modifier = modifier
    )
}

@Composable
fun AddEditCloudAccountDialog(
    initial: CloudAccount?,
    onDismiss: () -> Unit,
    onSave: (CloudAccount) -> Unit,
    onRequestRemoveAccount: ((CloudAccount) -> Unit)?,
    onStartGooglePkce: (CloudAccount) -> Unit,
    onStartOneDriveDeviceCode: (CloudAccount) -> Unit
) {
    val palette = LocalFinderPalette.current
    var type by remember(initial) { mutableStateOf(initial?.type ?: CloudAccountType.KOOFR) }
    var displayName by remember(initial) { mutableStateOf(initial?.displayName.orEmpty()) }
    var baseUrl by remember(initial) { mutableStateOf(initial?.baseUrl.orEmpty()) }
    var username by remember(initial) { mutableStateOf(initial?.username.orEmpty()) }
    var secret by remember(initial) { mutableStateOf(initial?.secret.orEmpty()) }
    var portStr by remember(initial) { mutableStateOf((initial?.port ?: type.defaultPort).toString()) }
    var rootPath by remember(initial) { mutableStateOf(initial?.rootPath ?: "/") }
    var clientId by remember(initial) { mutableStateOf(initial?.clientId.orEmpty()) }
    var clientSecret by remember(initial) { mutableStateOf(initial?.clientSecret.orEmpty()) }
    var tenant by remember(initial) { mutableStateOf(initial?.tenant?.ifBlank { "common" } ?: "common") }
    var tokenCleared by remember(initial) { mutableStateOf(false) }

    fun buildAccount(): CloudAccount {
        val isOAuth = type == CloudAccountType.GOOGLE_DRIVE || type == CloudAccountType.ONEDRIVE
        val cleanedSecret = if (isOAuth) cleanManualToken(secret) else secret.trim()
        val clientIdChanged = initial != null && clientId.trim() != initial.clientId.trim()
        val manualTokenChanged = initial != null && cleanedSecret != initial.secret.trim()
        val keepRefresh = !tokenCleared && !clientIdChanged && !manualTokenChanged
        return CloudAccount(
            id = initial?.id ?: java.util.UUID.randomUUID().toString().take(8),
            type = type,
            displayName = displayName.trim().ifBlank { type.label },
            baseUrl = when (type) {
                CloudAccountType.KOOFR -> "https://app.koofr.net/dav"
                else -> baseUrl.trim()
            },
            username = username.trim(),
            secret = cleanedSecret,
            port = portStr.toIntOrNull() ?: type.defaultPort,
            rootPath = rootPath.trim().ifBlank { "/" },
            tenant = tenant.trim().ifBlank { "common" },
            clientId = clientId.trim(),
            clientSecret = clientSecret.trim(),
            refreshToken = if (keepRefresh) initial?.refreshToken.orEmpty() else "",
            tokenExpiryMs = if (keepRefresh) initial?.tokenExpiryMs ?: 0L else 0L,
            isEnabled = true
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (initial == null) "Add Cloud / Network Account" else "Edit ${initial.label}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (initial != null && onRequestRemoveAccount != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val (summary, ok) = accountAuthSummary(initial)
                        Text(
                            summary,
                            fontSize = 11.sp,
                            color = if (ok) palette.successGreen else palette.warningAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = { onRequestRemoveAccount(initial) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = palette.dangerRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove", color = palette.dangerRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CloudAccountType.values().forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                if (initial == null) portStr = t.defaultPort.toString()
                            },
                            label = { Text(t.label, fontSize = 11.5.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Label (e.g. Work Nextcloud)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                when (type) {
                    CloudAccountType.KOOFR -> {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Koofr Email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SecretOutlinedField(
                            value = secret,
                            onValueChange = { secret = it },
                            label = "Koofr App Password"
                        )
                        Text(
                            "Create an App Password in Koofr Profile → Preferences → Password → App passwords. Linked OneDrive & Google Drive inside Koofr appear automatically.",
                            fontSize = 11.sp,
                            color = palette.textSecondary
                        )
                    }

                    CloudAccountType.WEBDAV -> {
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            label = { Text("WebDAV URL (https://...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Username") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SecretOutlinedField(
                            value = secret,
                            onValueChange = { secret = it },
                            label = "Password / App Password"
                        )
                        OutlinedTextField(
                            value = rootPath,
                            onValueChange = { rootPath = it },
                            label = { Text("Start Path (default /)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    CloudAccountType.GOOGLE_DRIVE -> {
                        OutlinedTextField(
                            value = clientId,
                            onValueChange = { clientId = it },
                            label = { Text("OAuth Client ID (Desktop App)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SecretOutlinedField(
                            value = clientSecret,
                            onValueChange = { clientSecret = it },
                            label = "Client Secret (Desktop OAuth)"
                        )
                        Button(
                            onClick = { onStartGooglePkce(buildAccount()) },
                            enabled = clientId.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (initial?.refreshToken?.isNotBlank() == true) "Reconnect Google (PKCE)" else "Sign in with Google (PKCE)")
                        }
                        SecretOutlinedField(
                            value = secret,
                            onValueChange = { secret = it },
                            label = "Or Paste Access Token (ya29....)"
                        )
                        if (secret.isNotBlank() || (initial?.refreshToken?.isNotBlank() == true && !tokenCleared)) {
                            TextButton(
                                onClick = {
                                    secret = ""
                                    tokenCleared = true
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Clear Saved Token", fontSize = 11.5.sp, color = palette.warningAmber)
                            }
                        }
                        Text(
                            "Uses local loopback PKCE (http://127.0.0.1) with automatic token renewal on HTTP 401.",
                            fontSize = 11.sp,
                            color = palette.textSecondary
                        )
                    }

                    CloudAccountType.ONEDRIVE -> {
                        OutlinedTextField(
                            value = clientId,
                            onValueChange = { clientId = it },
                            label = { Text("Azure App Client ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tenant,
                            onValueChange = { tenant = it },
                            label = { Text("Tenant (common / consumers / org)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onStartOneDriveDeviceCode(buildAccount()) },
                            enabled = clientId.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (initial?.refreshToken?.isNotBlank() == true) "Reconnect OneDrive" else "Sign in with Device Code")
                        }
                        SecretOutlinedField(
                            value = secret,
                            onValueChange = { secret = it },
                            label = "Or Paste Graph Bearer Token"
                        )
                        if (secret.isNotBlank() || (initial?.refreshToken?.isNotBlank() == true && !tokenCleared)) {
                            TextButton(
                                onClick = {
                                    secret = ""
                                    tokenCleared = true
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Clear Saved Token", fontSize = 11.5.sp, color = palette.warningAmber)
                            }
                        }
                    }

                    CloudAccountType.FTP, CloudAccountType.FTPS, CloudAccountType.SFTP -> {
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            label = { Text("Host / IP Address") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = portStr,
                                onValueChange = { portStr = it },
                                label = { Text("Port") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = rootPath,
                                onValueChange = { rootPath = it },
                                label = { Text("Path") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                        }
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Username") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SecretOutlinedField(
                            value = secret,
                            onValueChange = { secret = it },
                            label = "Password"
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(buildAccount()) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DeviceCodeDialog(
    prompt: DeviceCodePrompt,
    onDismiss: () -> Unit
) {
    val palette = LocalFinderPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sign in to ${prompt.accountName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Open the Microsoft verification page and enter this code:", fontSize = 13.sp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.selectionSoftBg)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        prompt.userCode,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = palette.accentBlue
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = { ActionRouter.copyToClipboard(prompt.userCode) }) {
                        Icon(Icons.Rounded.ContentCopy, "Copy", tint = palette.accentBlue)
                    }
                }
                Button(
                    onClick = { ActionRouter.openInBrowser(prompt.verificationUri) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open ${prompt.verificationUri}")
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(prompt.status, fontSize = 12.sp, color = palette.textSecondary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun RecycleBinSheet(
    entries: List<TrashEntry>,
    onDismiss: () -> Unit,
    onRestore: (TrashEntry) -> Unit,
    onDeleteForever: (TrashEntry) -> Unit,
    onEmptyAll: () -> Unit
) {
    val palette = LocalFinderPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = palette.canvasBg,
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 12.dp,
            modifier = Modifier.widthIn(min = 440.dp, max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Recycle Bin (${entries.size})", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (entries.isNotEmpty()) {
                        TextButton(onClick = onEmptyAll) {
                            Text("Empty Bin", color = palette.dangerRed, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, "Close", modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(color = palette.divider)
                if (entries.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        Text("Recycle Bin is empty.", color = palette.textSecondary, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(modifier = Modifier.height(380.dp)) {
                        items(entries, key = { it.trashId }) { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (entry.isDir) Icons.Rounded.Folder else Icons.Rounded.Description,
                                    null,
                                    tint = palette.folderBlue,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(entry.fileName, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${Formatters.bytes(entry.sizeBytes)} · ${Formatters.date(entry.deletedAtMs)}",
                                        fontSize = 11.sp,
                                        color = palette.textSecondary
                                    )
                                }
                                IconButton(onClick = { onRestore(entry) }) {
                                    Icon(Icons.Rounded.RestoreFromTrash, "Restore", tint = palette.accentBlue)
                                }
                                IconButton(onClick = { onDeleteForever(entry) }) {
                                    Icon(Icons.Rounded.DeleteForever, "Delete forever", tint = palette.dangerRed)
                                }
                            }
                            HorizontalDivider(color = palette.divider.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StorageAnalyzerSheet(
    report: StorageAnalysisReport?,
    isScanning: Boolean,
    onRescan: () -> Unit,
    onDeleteFile: (FileNode) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalFinderPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = palette.canvasBg,
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 12.dp,
            modifier = Modifier.widthIn(min = 480.dp, max = 640.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Storage Analyzer", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onRescan, enabled = !isScanning) { Text("Rescan") }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, "Close", modifier = Modifier.size(18.dp))
                    }
                }
                if (isScanning || report == null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 24.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Text("Scanning Mac folders & SHA-256 duplicates…", fontSize = 13.sp, color = palette.textSecondary)
                    }
                } else {
                    val frac = if (report.totalBytes > 0L) (report.usedBytes.toFloat() / report.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                    LinearProgressIndicator(
                        progress = { frac },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(6.dp)),
                        color = palette.accentBlue,
                        trackColor = palette.sidebarBg
                    )
                    Text(
                        "${Formatters.bytes(report.usedBytes)} used of ${Formatters.bytes(report.totalBytes)} · ${Formatters.bytes(report.freeBytes)} free · ${report.scannedCount} files scanned",
                        fontSize = 11.5.sp,
                        color = palette.textSecondary
                    )

                    Text("Categories", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    report.categories.forEach { cat ->
                        val catFrac = if (report.usedBytes > 0L) (cat.bytes.toFloat() / report.usedBytes.toFloat()).coerceIn(0f, 1f) else 0f
                        Column {
                            Row(Modifier.fillMaxWidth()) {
                                Text("${cat.category.label} (${cat.count})", fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Text(Formatters.bytes(cat.bytes), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                            LinearProgressIndicator(
                                progress = { catFrac },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                color = palette.folderBlue,
                                trackColor = palette.sidebarBg
                            )
                        }
                    }

                    HorizontalDivider(color = palette.divider)
                    Text("Duplicate Files (${report.duplicateGroups.size} groups)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    if (report.duplicateGroups.isEmpty()) {
                        Text("No exact duplicates detected.", fontSize = 12.sp, color = palette.textSecondary)
                    } else {
                        report.duplicateGroups.take(10).forEach { grp ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.sidebarBg)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "${grp.files.size} copies · ${Formatters.bytes(grp.sizeEach)} each · #${grp.hashShort}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accentBlue
                                )
                                grp.files.forEachIndexed { idx, f ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            f.path.removePrefix(LocalRepository.homeDir.absolutePath),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (idx > 0) {
                                            IconButton(onClick = { onDeleteFile(f) }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Rounded.Delete, "Delete duplicate", tint = palette.dangerRed, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = palette.divider)
                    Text("Largest Files (Top 15)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    report.largestFiles.take(15).forEach { f ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text(f.name, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(Formatters.bytes(f.sizeBytes), fontSize = 11.sp, color = palette.textSecondary)
                            }
                            IconButton(onClick = { onDeleteFile(f) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Delete, "Delete", tint = palette.dangerRed, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InstalledAppsSheet(
    apps: List<MacAppInfo>,
    isLoading: Boolean,
    onDismiss: () -> Unit
) {
    val palette = LocalFinderPalette.current
    var showSystem by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }

    val filtered = remember(apps, showSystem, search) {
        apps.filter { (showSystem || !it.isSystem) && (search.isBlank() || it.appName.contains(search, true) || it.bundleId.contains(search, true)) }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = palette.canvasBg,
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 12.dp,
            modifier = Modifier.widthIn(min = 480.dp, max = 600.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Mac Applications (${filtered.size})", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    FilterChip(selected = showSystem, onClick = { showSystem = !showSystem }, label = { Text("System", fontSize = 11.sp) })
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, "Close", modifier = Modifier.size(18.dp))
                    }
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search applications…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isLoading) {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    LazyColumn(modifier = Modifier.height(400.dp)) {
                        items(filtered, key = { it.appPath }) { app ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val bmp = app.icon
                                if (bmp != null) {
                                    Image(bitmap = bmp, contentDescription = app.appName, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)))
                                } else {
                                    Icon(Icons.Rounded.Apps, null, tint = palette.accentBlue, modifier = Modifier.size(34.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(app.appName, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        (if (app.versionName.isNotBlank()) "v${app.versionName} · " else "") + app.bundleId,
                                        fontSize = 11.sp,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { ActionRouter.openWithDefaultApp(File(app.appPath)) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.OpenInNew, "Launch", tint = palette.accentBlue, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { ActionRouter.revealInFinder(File(app.appPath)) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.FolderOpen, "Reveal in Finder", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            HorizontalDivider(color = palette.divider.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BatchRenameDialog(
    items: List<FileNode>,
    onDismiss: () -> Unit,
    onApply: (prefix: String, suffix: String, findText: String, replaceText: String, addNumber: Boolean) -> Unit
) {
    var prefix by remember { mutableStateOf("") }
    var suffix by remember { mutableStateOf("") }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var addNumber by remember { mutableStateOf(true) }

    val preview = items.firstOrNull()?.let { node ->
        val base = if (node.isDir) node.name else node.name.substringBeforeLast('.')
        val ext = if (node.isDir || !node.name.contains('.')) "" else ".${node.name.substringAfterLast('.')}"
        val replaced = if (findText.isNotEmpty()) base.replace(findText, replaceText) else base
        "$prefix$replaced$suffix${if (addNumber) "_01" else ""}$ext"
    }.orEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Batch Rename (${items.size} items)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(prefix, { prefix = it }, label = { Text("Prefix") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(suffix, { suffix = it }, label = { Text("Suffix") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(findText, { findText = it }, label = { Text("Find Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(replaceText, { replaceText = it }, label = { Text("Replace With") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { addNumber = !addNumber }) {
                    Checkbox(checked = addNumber, onCheckedChange = { addNumber = it })
                    Text("Append sequential number (_01, _02…)", fontSize = 12.sp)
                }
                Text("Preview: $preview", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LocalFinderPalette.current.accentBlue)
            }
        },
        confirmButton = {
            Button(onClick = { onApply(prefix, suffix, findText, replaceText, addNumber) }) { Text("Rename All") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun FilePropertiesDialog(
    node: FileNode,
    onDismiss: () -> Unit
) {
    val palette = LocalFinderPalette.current
    var md5 by remember(node.id) { mutableStateOf("") }
    var sha256 by remember(node.id) { mutableStateOf("") }
    var computing by remember(node.id) { mutableStateOf(false) }

    LaunchedEffect(node.id) {
        if (node.source == StorageSource.LOCAL && !node.isDir && node.sizeBytes <= 200L * 1024L * 1024L) {
            computing = true
            val f = File(node.path)
            withContext(Dispatchers.IO) {
                md5 = runCatching { LocalRepository.checksum(f, "MD5") }.getOrDefault("Error")
                sha256 = runCatching { LocalRepository.checksum(f, "SHA-256") }.getOrDefault("Error")
            }
            computing = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Get Info") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                PropRow("Name", node.name)
                PropRow("Kind", node.kindLabel)
                PropRow("Size", if (node.isDir) "Folder" else "${Formatters.bytes(node.sizeBytes)} (${node.sizeBytes} B)")
                PropRow("Modified", Formatters.fullDate(node.lastModifiedMs))
                PropRow("Location", if (node.source == StorageSource.LOCAL) "Macintosh HD" else node.mountName)
                PropRow("Path", node.path)
                if (node.eTag.isNotBlank()) PropRow("ETag/MD5", node.eTag)
                if (computing) {
                    Text("Calculating checksums…", fontSize = 11.sp, color = palette.textSecondary)
                } else if (md5.isNotBlank()) {
                    HorizontalDivider()
                    PropRow("MD5", md5)
                    PropRow("SHA-256", sha256)
                    TextButton(onClick = { ActionRouter.copyToClipboard(sha256) }) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy SHA-256", fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun PropRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(74.dp))
        Text(value, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
fun DesktopSettingsDialog(
    config: HubConfig,
    accounts: List<CloudAccount>,
    onDismiss: () -> Unit,
    onSave: (HubConfig) -> Unit,
    onAddAccount: () -> Unit,
    onEditAccount: (CloudAccount) -> Unit,
    onRemoveAccount: (CloudAccount) -> Unit
) {
    var printUrl by remember(config) { mutableStateOf(config.printPortalUrl) }
    var printMode by remember(config) { mutableStateOf(config.printMode) }
    var accentStyle by remember(config) { mutableStateOf(config.accentStyle) }
    var themeMode by remember(config) { mutableStateOf(config.themeMode) }
    var useRecycleBin by remember(config) { mutableStateOf(config.useRecycleBin) }
    var showHidden by remember(config) { mutableStateOf(config.showHiddenFiles) }
    var defaultAccId by remember(config) { mutableStateOf(config.defaultUploadAccountId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Appearance", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemeMode.values().forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { themeMode = mode },
                            leadingIcon = if (themeMode == mode) ({ Icon(Icons.Rounded.Check, null, Modifier.size(14.dp)) }) else null,
                            label = { Text(mode.label, fontSize = 11.5.sp) }
                        )
                    }
                }
                Text("Colour Scheme", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = accentStyle == AccentStyle.FINDER_BLUE,
                        onClick = { accentStyle = AccentStyle.FINDER_BLUE },
                        leadingIcon = if (accentStyle == AccentStyle.FINDER_BLUE) ({ Icon(Icons.Rounded.Check, null, Modifier.size(14.dp)) }) else null,
                        label = { Text("Finder Blue") }
                    )
                    FilterChip(
                        selected = accentStyle == AccentStyle.TEAL,
                        onClick = { accentStyle = AccentStyle.TEAL },
                        leadingIcon = if (accentStyle == AccentStyle.TEAL) ({ Icon(Icons.Rounded.Check, null, Modifier.size(14.dp)) }) else null,
                        label = { Text("Teal") }
                    )
                }

                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Use Recycle Bin for local deletes", fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                    Switch(checked = useRecycleBin, onCheckedChange = { useRecycleBin = it })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Show hidden files (.dotfiles)", fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                    Switch(checked = showHidden, onCheckedChange = { showHidden = it })
                }

                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Default Cloud Backup Account", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onAddAccount, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("+ Add") }
                }
                if (accounts.isEmpty()) {
                    Text("No accounts configured yet.", fontSize = 11.5.sp, color = LocalFinderPalette.current.textSecondary)
                } else {
                    accounts.forEach { acc ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { defaultAccId = acc.id }
                        ) {
                            RadioButton(selected = defaultAccId == acc.id, onClick = { defaultAccId = acc.id })
                            Column(Modifier.weight(1f)) {
                                Text(acc.label, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(acc.type.label, fontSize = 10.5.sp, color = LocalFinderPalette.current.textSecondary)
                            }
                            IconButton(onClick = { onEditAccount(acc) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Edit, "Edit", tint = LocalFinderPalette.current.textSecondary, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onRemoveAccount(acc) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, "Remove", tint = LocalFinderPalette.current.dangerRed, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                HorizontalDivider()
                Text("Print Preprocessor Mode", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { printMode = PrintMode.EMBEDDED }
                ) {
                    RadioButton(selected = printMode == PrintMode.EMBEDDED, onClick = { printMode = PrintMode.EMBEDDED })
                    Text("Bundled Print Tool (Auto-loads file in browser)", fontSize = 12.sp)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { printMode = PrintMode.HOSTED }
                ) {
                    RadioButton(selected = printMode == PrintMode.HOSTED, onClick = { printMode = PrintMode.HOSTED })
                    Text("Hosted Link in Browser", fontSize = 12.sp)
                }
                OutlinedTextField(
                    value = printUrl,
                    onValueChange = { printUrl = it },
                    label = { Text("Hosted Print Portal URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    config.copy(
                        printPortalUrl = printUrl.trim(),
                        printMode = printMode,
                        accentStyle = accentStyle,
                        themeMode = themeMode,
                        useRecycleBin = useRecycleBin,
                        showHiddenFiles = showHidden,
                        defaultUploadAccountId = defaultAccId
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ManageCloudAccountsSheet(
    accounts: List<CloudAccount>,
    onDismiss: () -> Unit,
    onOpenAccount: (CloudAccount) -> Unit,
    onReconnectAccount: (CloudAccount) -> Unit,
    onEditAccount: (CloudAccount) -> Unit,
    onRemoveAccount: (CloudAccount) -> Unit,
    onAddAccount: () -> Unit
) {
    val palette = LocalFinderPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = palette.canvasBg,
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 12.dp,
            modifier = Modifier.widthIn(min = 460.dp, max = 580.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Cloud & Network Accounts (${accounts.size})", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Button(onClick = onAddAccount, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.height(34.dp)) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", fontSize = 12.sp)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, "Close", modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(color = palette.divider)
                if (accounts.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No cloud accounts connected yet.", color = palette.textSecondary, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.height((accounts.size * 84).coerceIn(100, 380).dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(accounts, key = { it.id }) { acc ->
                            val tint = cloudAccountColor(acc.type)
                            val (authNote, isOk) = accountAuthSummary(acc)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                                    .clickable { onOpenAccount(acc) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(tint.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.CloudDone, null, tint = tint, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(acc.label, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(acc.type.label, fontSize = 11.sp, color = palette.textSecondary, maxLines = 1)
                                    Text(authNote, fontSize = 10.5.sp, color = if (isOk) palette.successGreen else palette.warningAmber, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (acc.type == CloudAccountType.GOOGLE_DRIVE || acc.type == CloudAccountType.ONEDRIVE) {
                                    IconButton(onClick = { onReconnectAccount(acc) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.Refresh, "Reconnect", tint = palette.accentBlue, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(onClick = { onEditAccount(acc) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Edit, "Edit", tint = palette.textSecondary, modifier = Modifier.size(17.dp))
                                }
                                IconButton(onClick = { onRemoveAccount(acc) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, "Remove", tint = palette.dangerRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                Text(
                    "Removing an account only disconnects it from Koofr Hub; your files stay untouched on the cloud service.",
                    fontSize = 11.sp,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
fun ConfirmRemoveAccountDialog(
    account: CloudAccount,
    onDismiss: () -> Unit,
    onConfirm: (CloudAccount) -> Unit
) {
    val palette = LocalFinderPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.DeleteOutline, null, tint = palette.dangerRed) },
        title = { Text("Remove \"${account.label}\"?") },
        text = {
            Text(
                "This disconnects ${account.type.label} (${account.label}) from Koofr Hub and removes its saved credentials and pins from this Mac. Files stored in the cloud will not be deleted."
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(account) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.dangerRed)
            ) { Text("Remove", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun StatusDetailDialog(
    message: String,
    isError: Boolean,
    account: CloudAccount?,
    onDismiss: () -> Unit,
    onReconnect: ((CloudAccount) -> Unit)?,
    onRemoveAccount: ((CloudAccount) -> Unit)?
) {
    val palette = LocalFinderPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            if (isError) Icon(Icons.Rounded.Warning, null, tint = palette.dangerRed)
            else Icon(Icons.Rounded.Info, null, tint = palette.accentBlue)
        },
        title = { Text(if (isError) "Error Details" else "Status Details") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(message, fontSize = 12.5.sp, color = palette.textPrimary)
                if (account != null) {
                    Text(
                        "Account: ${account.label} (${account.type.label})",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textSecondary
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { ActionRouter.copyToClipboard(message) }) { Text("Copy") }
                if (account != null && onReconnect != null) {
                    Button(onClick = { onDismiss(); onReconnect(account) }) { Text("Reconnect") }
                } else {
                    Button(onClick = onDismiss) { Text("OK") }
                }
            }
        },
        dismissButton = {
            if (account != null && onRemoveAccount != null) {
                TextButton(onClick = { onDismiss(); onRemoveAccount(account) }) {
                    Text("Remove", color = palette.dangerRed)
                }
            } else {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
