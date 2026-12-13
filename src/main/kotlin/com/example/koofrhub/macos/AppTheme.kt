package com.example.koofrhub.macos

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AccentStyle {
    FINDER_BLUE,
    TEAL
}

data class FinderPalette(
    val isDark: Boolean,
    val sidebarBg: Color,
    val toolbarBg: Color,
    val canvasBg: Color,
    val zebraBg: Color,
    val inspectorBg: Color,
    val statusBarBg: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val selectionBg: Color,
    val selectionSoftBg: Color,
    val selectionText: Color,
    val accentBlue: Color,
    val folderBlue: Color,
    val dangerRed: Color,
    val warningAmber: Color,
    val successGreen: Color,
    val searchBg: Color
)

private val LightFinder = FinderPalette(
    isDark = false,
    sidebarBg = Color(0xFFECECEF),
    toolbarBg = Color(0xFFF5F5F7),
    canvasBg = Color(0xFFFFFFFF),
    zebraBg = Color(0xFFF7F7FA),
    inspectorBg = Color(0xFFF6F6F8),
    statusBarBg = Color(0xFFF4F4F6),
    divider = Color(0xFFD7D7DC),
    textPrimary = Color(0xFF1D1D1F),
    textSecondary = Color(0xFF6E6E73),
    selectionBg = Color(0xFF0A66FF),
    selectionSoftBg = Color(0xFFDCEBFF),
    selectionText = Color(0xFFFFFFFF),
    accentBlue = Color(0xFF0A66FF),
    folderBlue = Color(0xFF4AA8F5),
    dangerRed = Color(0xFFE03E3E),
    warningAmber = Color(0xFFD97706),
    successGreen = Color(0xFF16A34A),
    searchBg = Color(0xFFE5E5EA)
)

private val DarkFinder = FinderPalette(
    isDark = true,
    sidebarBg = Color(0xFF242426),
    toolbarBg = Color(0xFF2C2C2E),
    canvasBg = Color(0xFF1C1C1E),
    zebraBg = Color(0xFF222225),
    inspectorBg = Color(0xFF232326),
    statusBarBg = Color(0xFF262629),
    divider = Color(0xFF3A3A3D),
    textPrimary = Color(0xFFF2F2F7),
    textSecondary = Color(0xFF98989F),
    selectionBg = Color(0xFF0A66FF),
    selectionSoftBg = Color(0xFF1C355E),
    selectionText = Color(0xFFFFFFFF),
    accentBlue = Color(0xFF409CFF),
    folderBlue = Color(0xFF5AB4FF),
    dangerRed = Color(0xFFFF5E5E),
    warningAmber = Color(0xFFFBBF24),
    successGreen = Color(0xFF4ADE80),
    searchBg = Color(0xFF3A3A3D)
)

private val LightTeal = LightFinder.copy(
    selectionBg = Color(0xFF0F766E),
    selectionSoftBg = Color(0xFFD9F2EE),
    accentBlue = Color(0xFF0F766E)
)

private val DarkTeal = DarkFinder.copy(
    selectionBg = Color(0xFF0F766E),
    selectionSoftBg = Color(0xFF123632),
    accentBlue = Color(0xFF2DD4BF)
)

val LocalFinderPalette = staticCompositionLocalOf { LightFinder }

@Composable
fun FinderTheme(
    accentStyle: AccentStyle = AccentStyle.FINDER_BLUE,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = when {
        isDark && accentStyle == AccentStyle.TEAL -> DarkTeal
        !isDark && accentStyle == AccentStyle.TEAL -> LightTeal
        isDark -> DarkFinder
        else -> LightFinder
    }
    val scheme = if (isDark) {
        darkColorScheme(
            primary = palette.accentBlue,
            onPrimary = Color.White,
            background = palette.canvasBg,
            surface = palette.toolbarBg,
            surfaceVariant = palette.sidebarBg,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            error = palette.dangerRed
        )
    } else {
        lightColorScheme(
            primary = palette.accentBlue,
            onPrimary = Color.White,
            background = palette.canvasBg,
            surface = palette.toolbarBg,
            surfaceVariant = palette.sidebarBg,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            error = palette.dangerRed
        )
    }
    CompositionLocalProvider(LocalFinderPalette provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

fun fileAccentColor(node: FileNode, folderBlue: Color): Color {
    return when {
        node.isDir -> folderBlue
        node.isPdf -> Color(0xFFE53935)
        node.extension in setOf("doc", "docx", "rtf", "odt") -> Color(0xFF2B6CB0)
        node.extension in setOf("xls", "xlsx", "csv", "ods") -> Color(0xFF2E7D32)
        node.extension in setOf("ppt", "pptx", "odp") -> Color(0xFFD84315)
        node.isImage -> Color(0xFF8E24AA)
        node.isVideo -> Color(0xFF0284C7)
        node.extension in setOf("mp3", "wav", "m4a", "flac", "ogg") -> Color(0xFFEC4899)
        node.extension in setOf("zip", "rar", "7z", "tar", "gz", "xz") -> Color(0xFF5D4037)
        node.isInstaller -> Color(0xFF16A34A)
        else -> Color(0xFF607D8B)
    }
}

fun cloudAccountColor(type: CloudAccountType, kindHint: CloudKind = CloudKind.OTHER): Color {
    return when (type) {
        CloudAccountType.KOOFR -> when (kindHint) {
            CloudKind.GDRIVE -> Color(0xFF2E7D32)
            CloudKind.ONEDRIVE -> Color(0xFF0078D4)
            CloudKind.DROPBOX -> Color(0xFF0061FF)
            else -> Color(0xFF00897B)
        }
        CloudAccountType.GOOGLE_DRIVE -> Color(0xFF2E7D32)
        CloudAccountType.ONEDRIVE -> Color(0xFF0078D4)
        CloudAccountType.WEBDAV -> Color(0xFF5C6BC0)
        CloudAccountType.FTP -> Color(0xFFD97706)
        CloudAccountType.FTPS -> Color(0xFFEA580C)
        CloudAccountType.SFTP -> Color(0xFF475569)
    }
}
