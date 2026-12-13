package com.example.koofrhub.macos

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private fun photoMatchesQuery(item: PhotoItem, query: String, favoriteKeys: Set<String>): Boolean {
    val q = query.trim().lowercase(Locale.ROOT)
    if (q.isEmpty()) return true
    if (item.name.lowercase(Locale.ROOT).contains(q)) return true
    if (item.bucketName.lowercase(Locale.ROOT).contains(q)) return true
    if (item.cameraModel.lowercase(Locale.ROOT).contains(q)) return true
    val dayStr = Formatters.photoDayGroup(item.dateTakenMs).lowercase(Locale.ROOT)
    val monthStr = Formatters.monthLabel(item.dateTakenMs).lowercase(Locale.ROOT)
    val fullDateStr = Formatters.fullDate(item.dateTakenMs).lowercase(Locale.ROOT)
    if (dayStr.contains(q) || monthStr.contains(q) || fullDateStr.contains(q)) return true
    if (q == "video" && item.isVideo) return true
    if ((q == "photo" || q == "image") && !item.isVideo) return true
    if (q == "favorite" || q == "fav" || q == "starred") {
        if (item.favoriteKey in favoriteKeys) return true
    }
    if ((q == "gps" || q == "map" || q == "location") && item.hasGps) return true
    return false
}

@Composable
fun PhotoHubScreen(
    devicePhotos: List<PhotoItem>,
    cloudPhotos: List<PhotoItem>,
    cloudAccounts: List<CloudAccount>,
    selectedCloudAccountId: String,
    cloudPhotoPath: String,
    cloudPhotoFolders: List<FileNode>,
    favoritePhotoKeys: Set<String>,
    gridColumns: Int,
    searchQuery: String,
    isLoadingDevice: Boolean,
    isLoadingCloud: Boolean,
    isScanningGeo: Boolean,
    geoScanProgress: String,
    mapLayerStyle: MapLayerStyle,
    onAddPhotoFolder: () -> Unit,
    onRefreshDevice: () -> Unit,
    onRescanGeo: () -> Unit,
    onMapLayerChange: (MapLayerStyle) -> Unit,
    onGridColumnsChange: (Int) -> Unit,
    onToggleFavorite: (PhotoItem) -> Unit,
    onSelectCloudAccount: (CloudAccount) -> Unit,
    onOpenCloudFolder: (FileNode) -> Unit,
    onCloudFolderUp: () -> Unit,
    onRefreshCloud: () -> Unit,
    onRevealPhotos: (List<PhotoItem>) -> Unit,
    onUploadPhotosToCloud: (List<PhotoItem>) -> Unit,
    onZipPhotos: (List<PhotoItem>) -> Unit,
    onDeletePhotos: (List<PhotoItem>) -> Unit,
    onOpenInPrintTool: (PhotoItem) -> Unit,
    onOpenInGemini: (PhotoItem) -> Unit,
    onOpenWithExternal: (PhotoItem) -> Unit,
    onFavoriteBatch: (List<PhotoItem>) -> Unit,
    onOpenAddAccount: () -> Unit
) {
    val palette = LocalFinderPalette.current
    var subTab by remember { mutableStateOf(PhotoSubTab.TIMELINE) }
    var filter by remember { mutableStateOf(PhotoFilter.ALL) }
    var activeAlbumName by remember { mutableStateOf<String?>(null) }

    var multiSelect by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var viewerItems by remember { mutableStateOf<List<PhotoItem>>(emptyList()) }
    var viewerStartIndex by remember { mutableIntStateOf(0) }
    var showViewer by remember { mutableStateOf(false) }

    val filteredDevice = remember(devicePhotos, filter, searchQuery, favoritePhotoKeys) {
        val byFilter = when (filter) {
            PhotoFilter.ALL -> devicePhotos
            PhotoFilter.PHOTOS -> devicePhotos.filter { !it.isVideo }
            PhotoFilter.VIDEOS -> devicePhotos.filter { it.isVideo }
            PhotoFilter.PICTURES -> devicePhotos.filter {
                it.localPath.contains("/Pictures", ignoreCase = true)
            }
            PhotoFilter.SCREENSHOTS -> devicePhotos.filter {
                it.name.contains("screenshot", ignoreCase = true) ||
                    it.name.contains("screen shot", ignoreCase = true)
            }
        }
        val bySearch = if (searchQuery.isBlank()) byFilter else byFilter.filter { photoMatchesQuery(it, searchQuery, favoritePhotoKeys) }
        bySearch.sortedByDescending { it.dateTakenMs }
    }

    val filteredCloud = remember(cloudPhotos, searchQuery, favoritePhotoKeys) {
        val base = if (searchQuery.isBlank()) cloudPhotos else cloudPhotos.filter { photoMatchesQuery(it, searchQuery, favoritePhotoKeys) }
        base.sortedByDescending { it.dateTakenMs }
    }

    val albums = remember(devicePhotos, searchQuery, favoritePhotoKeys) {
        val source = if (searchQuery.isBlank()) devicePhotos else devicePhotos.filter { photoMatchesQuery(it, searchQuery, favoritePhotoKeys) }
        MediaRepository.groupAlbums(source)
    }

    val favorites = remember(devicePhotos, cloudPhotos, favoritePhotoKeys, searchQuery) {
        (devicePhotos + cloudPhotos)
            .filter { it.favoriteKey in favoritePhotoKeys }
            .filter { photoMatchesQuery(it, searchQuery, favoritePhotoKeys) }
            .sortedByDescending { it.dateTakenMs }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvasBg)
    ) {
        val effectiveCols = remember(gridColumns, maxWidth) {
            (maxWidth.value / 175f).toInt().coerceIn(3, 8)
        }

        Column(Modifier.fillMaxSize()) {
            val tabs = listOf(
                PhotoSubTab.TIMELINE to "Timeline",
                PhotoSubTab.ALBUMS to "Albums",
                PhotoSubTab.MAP to "Map",
                PhotoSubTab.FAVORITES to "Favorites",
                PhotoSubTab.CLOUD to "Cloud"
            )
            val selIdx = tabs.indexOfFirst { it.first == subTab }.coerceAtLeast(0)
            TabRow(
                selectedTabIndex = selIdx,
                containerColor = palette.toolbarBg,
                contentColor = palette.accentBlue
            ) {
                tabs.forEach { (tab, title) ->
                    Tab(
                        selected = subTab == tab,
                        onClick = {
                            subTab = tab
                            activeAlbumName = null
                            multiSelect = false
                            selectedIds = emptySet()
                        },
                        text = {
                            Text(
                                title,
                                fontSize = 12.5.sp,
                                fontWeight = if (subTab == tab) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            if (isLoadingDevice || isLoadingCloud) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = palette.accentBlue,
                    trackColor = Color.Transparent
                )
            }

            if (multiSelect) {
                val activeSource = when (subTab) {
                    PhotoSubTab.TIMELINE -> filteredDevice
                    PhotoSubTab.ALBUMS -> albums.firstOrNull { it.name == activeAlbumName }?.items.orEmpty()
                    PhotoSubTab.MAP -> filteredDevice.filter { it.hasGps }
                    PhotoSubTab.FAVORITES -> favorites
                    PhotoSubTab.CLOUD -> filteredCloud
                }
                val selectedItems = activeSource.filter { it.id in selectedIds }
                Surface(color = palette.selectionSoftBg, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { multiSelect = false; selectedIds = emptySet() }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, "Cancel", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            "${selectedItems.size} selected",
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accentBlue,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(enabled = selectedItems.isNotEmpty(), onClick = {
                            onFavoriteBatch(selectedItems); multiSelect = false; selectedIds = emptySet()
                        }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Favorite, "Favorite", tint = Color(0xFFE11D48), modifier = Modifier.size(19.dp))
                        }
                        IconButton(enabled = selectedItems.isNotEmpty(), onClick = {
                            onRevealPhotos(selectedItems); multiSelect = false; selectedIds = emptySet()
                        }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Share, "Reveal in Finder", tint = palette.textPrimary, modifier = Modifier.size(19.dp))
                        }
                        if (subTab != PhotoSubTab.CLOUD) {
                            IconButton(enabled = selectedItems.isNotEmpty(), onClick = {
                                onUploadPhotosToCloud(selectedItems); multiSelect = false; selectedIds = emptySet()
                            }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.CloudUpload, "Backup", tint = palette.accentBlue, modifier = Modifier.size(19.dp))
                            }
                            IconButton(enabled = selectedItems.isNotEmpty(), onClick = {
                                onZipPhotos(selectedItems); multiSelect = false; selectedIds = emptySet()
                            }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.FolderZip, "ZIP", tint = palette.textPrimary, modifier = Modifier.size(19.dp))
                            }
                        }
                        IconButton(enabled = selectedItems.isNotEmpty(), onClick = {
                            onDeletePhotos(selectedItems); multiSelect = false; selectedIds = emptySet()
                        }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Delete, "Delete", tint = palette.dangerRed, modifier = Modifier.size(19.dp))
                        }
                    }
                }
                HorizontalDivider(color = palette.divider, thickness = 0.5.dp)
            }

            when (subTab) {
                PhotoSubTab.TIMELINE -> {
                    TimelineGridView(
                        items = filteredDevice,
                        filter = filter,
                        gridColumns = effectiveCols,
                        favoriteKeys = favoritePhotoKeys,
                        multiSelect = multiSelect,
                        selectedIds = selectedIds,
                        searchQuery = searchQuery,
                        onFilterChange = { filter = it },
                        onAddPhotoFolder = onAddPhotoFolder,
                        onCycleColumns = {
                            val next = if (gridColumns >= 7) 4 else gridColumns + 1
                            onGridColumnsChange(next)
                        },
                        onRefresh = onRefreshDevice,
                        onItemTap = { item, list ->
                            if (multiSelect) {
                                selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                            } else {
                                viewerItems = list
                                viewerStartIndex = list.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                showViewer = true
                            }
                        },
                        onItemLongPress = { item ->
                            multiSelect = true
                            selectedIds = selectedIds + item.id
                        }
                    )
                }

                PhotoSubTab.ALBUMS -> {
                    val album = albums.firstOrNull { it.name == activeAlbumName }
                    if (album == null) {
                        AlbumsGridView(
                            albums = albums,
                            onSelectAlbum = { activeAlbumName = it.name }
                        )
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.toolbarBg)
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { activeAlbumName = null }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Albums", tint = palette.textPrimary)
                                }
                                Text(
                                    "${album.name} (${album.count})",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = palette.textPrimary
                                )
                            }
                            SimplePhotoGrid(
                                items = album.items,
                                gridColumns = effectiveCols,
                                favoriteKeys = favoritePhotoKeys,
                                multiSelect = multiSelect,
                                selectedIds = selectedIds,
                                emptyTitle = "No items in folder",
                                onItemTap = { item ->
                                    if (multiSelect) {
                                        selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                                    } else {
                                        viewerItems = album.items
                                        viewerStartIndex = album.items.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                        showViewer = true
                                    }
                                },
                                onItemLongPress = { item ->
                                    multiSelect = true
                                    selectedIds = selectedIds + item.id
                                }
                            )
                        }
                    }
                }

                PhotoSubTab.MAP -> {
                    PhotoMapView(
                        allPhotos = filteredDevice,
                        mapLayerStyle = mapLayerStyle,
                        isScanningGeo = isScanningGeo,
                        geoScanProgress = geoScanProgress,
                        onMapLayerChange = onMapLayerChange,
                        onRescanGeo = onRescanGeo,
                        onOpenViewer = { list, idx ->
                            viewerItems = list
                            viewerStartIndex = idx.coerceIn(0, (list.size - 1).coerceAtLeast(0))
                            showViewer = true
                        },
                        onSharePhoto = { onRevealPhotos(listOf(it)) },
                        onPrintPhoto = onOpenInPrintTool
                    )
                }

                PhotoSubTab.FAVORITES -> {
                    SimplePhotoGrid(
                        items = favorites,
                        gridColumns = effectiveCols,
                        favoriteKeys = favoritePhotoKeys,
                        multiSelect = multiSelect,
                        selectedIds = selectedIds,
                        emptyTitle = if (searchQuery.isNotBlank()) "No favorites matching \"$searchQuery\"." else "No favorite photos yet. Click the heart icon in the viewer to star photos.",
                        onItemTap = { item ->
                            if (multiSelect) {
                                selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                            } else {
                                viewerItems = favorites
                                viewerStartIndex = favorites.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                showViewer = true
                            }
                        },
                        onItemLongPress = { item ->
                            multiSelect = true
                            selectedIds = selectedIds + item.id
                        }
                    )
                }

                PhotoSubTab.CLOUD -> {
                    CloudPhotosView(
                        accounts = cloudAccounts,
                        selectedAccountId = selectedCloudAccountId,
                        currentPath = cloudPhotoPath,
                        folders = cloudPhotoFolders,
                        photos = filteredCloud,
                        gridColumns = effectiveCols,
                        favoriteKeys = favoritePhotoKeys,
                        multiSelect = multiSelect,
                        selectedIds = selectedIds,
                        onSelectAccount = onSelectCloudAccount,
                        onOpenFolder = onOpenCloudFolder,
                        onFolderUp = onCloudFolderUp,
                        onRefresh = onRefreshCloud,
                        onAddAccount = onOpenAddAccount,
                        onItemTap = { item ->
                            if (multiSelect) {
                                selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                            } else {
                                viewerItems = filteredCloud
                                viewerStartIndex = filteredCloud.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                showViewer = true
                            }
                        },
                        onItemLongPress = { item ->
                            multiSelect = true
                            selectedIds = selectedIds + item.id
                        }
                    )
                }
            }
        }
    }

    if (showViewer && viewerItems.isNotEmpty()) {
        FullscreenPhotoViewerDialog(
            items = viewerItems,
            initialIndex = viewerStartIndex.coerceIn(0, viewerItems.lastIndex),
            favoriteKeys = favoritePhotoKeys,
            onDismiss = { showViewer = false },
            onToggleFavorite = onToggleFavorite,
            onShare = { onRevealPhotos(listOf(it)) },
            onUpload = { onUploadPhotosToCloud(listOf(it)) },
            onDelete = { item ->
                onDeletePhotos(listOf(item))
                val remaining = viewerItems.filterNot { it.id == item.id }
                if (remaining.isEmpty()) showViewer = false else viewerItems = remaining
            },
            onPrint = onOpenInPrintTool,
            onGemini = onOpenInGemini,
            onOpenWith = onOpenWithExternal
        )
    }
}

private sealed class TimelineCell {
    data class DayHeader(val label: String, val count: Int) : TimelineCell()
    data class Media(val item: PhotoItem) : TimelineCell()
}

@Composable
private fun TimelineGridView(
    items: List<PhotoItem>,
    filter: PhotoFilter,
    gridColumns: Int,
    favoriteKeys: Set<String>,
    multiSelect: Boolean,
    selectedIds: Set<String>,
    searchQuery: String,
    onFilterChange: (PhotoFilter) -> Unit,
    onAddPhotoFolder: () -> Unit,
    onCycleColumns: () -> Unit,
    onRefresh: () -> Unit,
    onItemTap: (PhotoItem, List<PhotoItem>) -> Unit,
    onItemLongPress: (PhotoItem) -> Unit
) {
    val palette = LocalFinderPalette.current
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()

    val cells = remember(items) {
        val list = mutableListOf<TimelineCell>()
        val grouped = items.groupBy { Formatters.photoDayGroup(it.dateTakenMs) }
        grouped.forEach { (dayLabel, dayItems) ->
            list += TimelineCell.DayHeader(dayLabel, dayItems.size)
            dayItems.forEach { list += TimelineCell.Media(it) }
        }
        list
    }

    val monthTargets = remember(cells) {
        val seen = linkedMapOf<String, Int>()
        cells.forEachIndexed { idx, cell ->
            if (cell is TimelineCell.Media) {
                val month = Formatters.monthLabel(cell.item.dateTakenMs)
                if (month !in seen) seen[month] = (idx - 1).coerceAtLeast(0)
            }
        }
        seen.entries.toList().take(24)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.toolbarBg)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    PhotoFilter.ALL to "All",
                    PhotoFilter.PHOTOS to "Photos",
                    PhotoFilter.VIDEOS to "Videos",
                    PhotoFilter.PICTURES to "Pictures",
                    PhotoFilter.SCREENSHOTS to "Screenshots"
                ).forEach { (f, lbl) ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { onFilterChange(f) },
                        label = { Text(lbl, fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.selectionSoftBg,
                            selectedLabelColor = palette.accentBlue
                        ),
                        modifier = Modifier.height(30.dp)
                    )
                }
            }
            TextButton(onClick = onAddPhotoFolder, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Folder", fontSize = 11.5.sp)
            }
            IconButton(onClick = onCycleColumns, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.GridView, "Columns ($gridColumns)", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onRefresh, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Refresh, "Refresh", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
            }
        }

        if (monthTargets.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.sidebarBg)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                monthTargets.forEach { (label, targetIndex) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.canvasBg)
                            .border(0.6.dp, palette.divider, RoundedCornerShape(12.dp))
                            .clickable {
                                scope.launch { gridState.animateScrollToItem(targetIndex) }
                            }
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(label, fontSize = 10.5.sp, color = palette.textSecondary)
                    }
                }
            }
        }
        HorizontalDivider(color = palette.divider, thickness = 0.6.dp)

        if (cells.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (searchQuery.isNotBlank()) "No photos or videos matching \"$searchQuery\"." else "No photos or videos found in ~/Pictures, ~/Downloads, ~/Desktop, or ~/Movies.",
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(gridColumns),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                cells.forEachIndexed { idx, cell ->
                    when (cell) {
                        is TimelineCell.DayHeader -> {
                            item(key = "hdr_${cell.label}_$idx", span = { GridItemSpan(maxLineSpan) }) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        cell.label,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text("${cell.count}", fontSize = 11.sp, color = palette.textSecondary)
                                }
                            }
                        }
                        is TimelineCell.Media -> {
                            item(key = cell.item.id) {
                                PhotoGridTile(
                                    item = cell.item,
                                    isFavorite = cell.item.favoriteKey in favoriteKeys,
                                    multiSelect = multiSelect,
                                    selected = cell.item.id in selectedIds,
                                    onTap = { onItemTap(cell.item, items) },
                                    onLongPress = { onItemLongPress(cell.item) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumsGridView(
    albums: List<PhotoAlbum>,
    onSelectAlbum: (PhotoAlbum) -> Unit
) {
    val palette = LocalFinderPalette.current
    if (albums.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No photo folders found.", color = palette.textSecondary, fontSize = 13.sp)
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 180.dp),
        contentPadding = PaddingValues(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(albums, key = { it.name }) { album ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectAlbum(album) }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.sidebarBg)
                ) {
                    DesktopPhotoImage(
                        item = album.cover,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    album.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text("${album.count} items", fontSize = 11.sp, color = palette.textSecondary)
            }
        }
    }
}

@Composable
private fun CloudPhotosView(
    accounts: List<CloudAccount>,
    selectedAccountId: String,
    currentPath: String,
    folders: List<FileNode>,
    photos: List<PhotoItem>,
    gridColumns: Int,
    favoriteKeys: Set<String>,
    multiSelect: Boolean,
    selectedIds: Set<String>,
    onSelectAccount: (CloudAccount) -> Unit,
    onOpenFolder: (FileNode) -> Unit,
    onFolderUp: () -> Unit,
    onRefresh: () -> Unit,
    onAddAccount: () -> Unit,
    onItemTap: (PhotoItem) -> Unit,
    onItemLongPress: (PhotoItem) -> Unit
) {
    val palette = LocalFinderPalette.current
    val mediaCapable = accounts.filter {
        it.type in setOf(
            CloudAccountType.KOOFR,
            CloudAccountType.WEBDAV,
            CloudAccountType.GOOGLE_DRIVE,
            CloudAccountType.ONEDRIVE
        )
    }

    if (mediaCapable.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.Cloud, null, tint = palette.accentBlue.copy(alpha = 0.6f), modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(12.dp))
            Text("No Cloud Accounts Yet", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                "Add Koofr, WebDAV, Google Drive, or OneDrive to view cloud photos directly inside Photo Hub.",
                fontSize = 12.5.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Button(onClick = onAddAccount) { Text("Add Cloud Account") }
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.toolbarBg)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            mediaCapable.forEach { acc ->
                FilterChip(
                    selected = acc.id == selectedAccountId,
                    onClick = { onSelectAccount(acc) },
                    label = { Text(acc.label, fontSize = 11.5.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.selectionSoftBg,
                        selectedLabelColor = palette.accentBlue
                    )
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.sidebarBg)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onFolderUp, modifier = Modifier.size(32.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Up", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
            }
            Text(
                if (currentPath.isBlank() || currentPath == "__mounts__") "Mounts" else currentPath,
                fontSize = 12.sp,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Refresh, "Refresh", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
            }
        }
        HorizontalDivider(color = palette.divider, thickness = 0.6.dp)

        LazyVerticalGrid(
            columns = GridCells.Fixed(gridColumns),
            contentPadding = PaddingValues(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (folders.isNotEmpty()) {
                item(key = "hdr_folders", span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        folders.forEach { f ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.sidebarBg)
                                    .border(0.6.dp, palette.divider, RoundedCornerShape(8.dp))
                                    .clickable { onOpenFolder(f) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Folder, null, tint = palette.folderBlue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(f.name, fontSize = 12.sp, color = palette.textPrimary, maxLines = 1)
                            }
                        }
                    }
                }
            }
            if (photos.isEmpty()) {
                item(key = "empty_cloud_photos", span = { GridItemSpan(maxLineSpan) }) {
                    Box(modifier = Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "No images directly in this folder. Click a subfolder above to browse photos.",
                            color = palette.textSecondary,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(photos, key = { it.id }) { item ->
                    PhotoGridTile(
                        item = item,
                        isFavorite = item.favoriteKey in favoriteKeys,
                        multiSelect = multiSelect,
                        selected = item.id in selectedIds,
                        onTap = { onItemTap(item) },
                        onLongPress = { onItemLongPress(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SimplePhotoGrid(
    items: List<PhotoItem>,
    gridColumns: Int,
    favoriteKeys: Set<String>,
    multiSelect: Boolean,
    selectedIds: Set<String>,
    emptyTitle: String,
    onItemTap: (PhotoItem) -> Unit,
    onItemLongPress: (PhotoItem) -> Unit
) {
    val palette = LocalFinderPalette.current
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(emptyTitle, color = palette.textSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(gridColumns),
        contentPadding = PaddingValues(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items, key = { it.id }) { item ->
            PhotoGridTile(
                item = item,
                isFavorite = item.favoriteKey in favoriteKeys,
                multiSelect = multiSelect,
                selected = item.id in selectedIds,
                onTap = { onItemTap(item) },
                onLongPress = { onItemLongPress(item) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoGridTile(
    item: PhotoItem,
    isFavorite: Boolean,
    multiSelect: Boolean,
    selected: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val palette = LocalFinderPalette.current
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(palette.sidebarBg)
            .border(
                width = if (selected) 2.5.dp else 0.dp,
                color = if (selected) palette.accentBlue else Color.Transparent,
                shape = RoundedCornerShape(6.dp)
            )
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
    ) {
        DesktopPhotoImage(
            item = item,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().padding(if (selected) 3.dp else 0.dp)
        )
        if (item.isVideo) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Videocam, null, tint = Color.White, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(3.dp))
                Text("Video", color = Color.White, fontSize = 10.sp)
            }
        }
        if (item.hasGps && !multiSelect) {
            Icon(
                Icons.Rounded.LocationOn,
                contentDescription = "Geotagged",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp).size(15.dp)
            )
        }
        if (isFavorite && !multiSelect) {
            Icon(
                Icons.Rounded.Favorite,
                contentDescription = "Favorite",
                tint = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).size(16.dp)
            )
        }
        if (multiSelect) {
            Icon(
                if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) palette.accentBlue else Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(21.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
            )
        }
    }
}

@Composable
private fun DesktopPhotoImage(
    item: PhotoItem,
    contentScale: ContentScale,
    modifier: Modifier = Modifier
) {
    val bmp = rememberPhotoBitmap(item)
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = item.name,
            contentScale = contentScale,
            modifier = modifier
        )
    } else if (item.isVideo) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Videocam, null, tint = LocalFinderPalette.current.accentBlue, modifier = Modifier.size(34.dp))
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun FullscreenPhotoViewerDialog(
    items: List<PhotoItem>,
    initialIndex: Int,
    favoriteKeys: Set<String>,
    onDismiss: () -> Unit,
    onToggleFavorite: (PhotoItem) -> Unit,
    onShare: (PhotoItem) -> Unit,
    onUpload: (PhotoItem) -> Unit,
    onDelete: (PhotoItem) -> Unit,
    onPrint: (PhotoItem) -> Unit,
    onGemini: (PhotoItem) -> Unit,
    onOpenWith: (PhotoItem) -> Unit
) {
    var currentIndex by remember(items.size) { mutableIntStateOf(initialIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))) }
    var overlaysVisible by remember { mutableStateOf(true) }
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize(1280, 800)) }
    var slideshowActive by remember { mutableStateOf(false) }
    var showExifSheet by remember { mutableStateOf(false) }
    var exifInfo by remember { mutableStateOf<PhotoExifInfo?>(null) }
    val focusRequester = remember { FocusRequester() }

    val currentItem = items.getOrNull(currentIndex) ?: items.first()

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(currentIndex) {
        rotationDeg = 0f
        scale = 1f
        offset = Offset.Zero
    }

    LaunchedEffect(slideshowActive, currentIndex, items.size) {
        if (slideshowActive && items.size > 1) {
            delay(3000L)
            currentIndex = (currentIndex + 1) % items.size
        }
    }

    LaunchedEffect(showExifSheet, currentItem.id) {
        if (showExifSheet) {
            exifInfo = withContext(Dispatchers.IO) {
                MediaRepository.readExif(currentItem)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        when (keyEvent.key) {
                            Key.DirectionRight -> {
                                if (items.size > 1) currentIndex = (currentIndex + 1) % items.size
                                true
                            }
                            Key.DirectionLeft -> {
                                if (items.size > 1) currentIndex = if (currentIndex - 1 < 0) items.lastIndex else currentIndex - 1
                                true
                            }
                            Key.Escape -> {
                                onDismiss()
                                true
                            }
                            else -> false
                        }
                    } else false
                }
                .onSizeChanged { containerSize = it }
                .onPointerEvent(PointerEventType.Scroll) { ev ->
                    val dy = ev.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                    if (dy < 0f) scale = (scale * 1.15f).coerceIn(1f, 5f)
                    else if (dy > 0f) {
                        scale = (scale / 1.15f).coerceIn(1f, 5f)
                        if (scale <= 1.05f) offset = Offset.Zero
                    }
                }
                .pointerInput(currentItem.id) {
                    detectTapGestures(
                        onTap = { overlaysVisible = !overlaysVisible },
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        }
                    )
                }
                .pointerInput(currentItem.id, scale) {
                    if (scale > 1.05f) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val maxX = ((containerSize.width * (scale - 1f)) / 2f).coerceAtLeast(0f)
                            val maxY = ((containerSize.height * (scale - 1f)) / 2f).coerceAtLeast(0f)
                            offset = Offset(
                                (offset.x + dragAmount.x).coerceIn(-maxX, maxX),
                                (offset.y + dragAmount.y).coerceIn(-maxY, maxY)
                            )
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                        rotationZ = rotationDeg
                    },
                contentAlignment = Alignment.Center
            ) {
                DesktopPhotoImage(
                    item = currentItem,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (items.size > 1 && overlaysVisible) {
                IconButton(
                    onClick = { currentIndex = if (currentIndex - 1 < 0) items.lastIndex else currentIndex - 1 },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(16.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Previous", tint = Color.White) }

                IconButton(
                    onClick = { currentIndex = (currentIndex + 1) % items.size },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(16.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Next", tint = Color.White) }
            }

            if (currentItem.isVideo && overlaysVisible) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable { onOpenWith(currentItem) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, "Play Video", tint = Color.White, modifier = Modifier.size(42.dp))
                }
            }

            if (overlaysVisible) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close", tint = Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            currentItem.name,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val srcNote = if (currentItem.dateCreatedSource.isNotBlank()) " (${currentItem.dateCreatedSource})" else ""
                        Text(
                            "${currentIndex + 1}/${items.size} · ${Formatters.photoDayGroup(currentItem.dateTakenMs)}$srcNote",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.5.sp
                        )
                    }
                    IconButton(onClick = { rotationDeg = (rotationDeg + 90f) % 360f }) {
                        Icon(Icons.Rounded.RotateRight, "Rotate", tint = Color.White)
                    }
                    IconButton(onClick = { slideshowActive = !slideshowActive }) {
                        Icon(if (slideshowActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Slideshow", tint = Color.White)
                    }
                    IconButton(onClick = { showExifSheet = !showExifSheet }) {
                        Icon(Icons.Rounded.Info, "EXIF Info", tint = Color.White)
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        val isFav = currentItem.favoriteKey in favoriteKeys
                        ViewerActionBtn(
                            icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            label = "Favorite",
                            tint = if (isFav) Color(0xFFFF4D6D) else Color.White,
                            onClick = { onToggleFavorite(currentItem) }
                        )
                        ViewerActionBtn(Icons.Rounded.Share, "Finder", Color.White) { onShare(currentItem) }
                        if (!currentItem.isRemote) {
                            ViewerActionBtn(Icons.Rounded.CloudUpload, "Backup", Color.White) { onUpload(currentItem) }
                        }
                        if (!currentItem.isVideo) {
                            ViewerActionBtn(Icons.Rounded.Print, "Print", Color.White) { onPrint(currentItem) }
                            ViewerActionBtn(Icons.Rounded.AutoAwesome, "Gemini", Color(0xFF7CB8FF)) { onGemini(currentItem) }
                        }
                        ViewerActionBtn(Icons.Rounded.OpenInNew, "Open", Color.White) { onOpenWith(currentItem) }
                        ViewerActionBtn(Icons.Rounded.Delete, "Delete", Color(0xFFFF6B6B)) { onDelete(currentItem) }
                    }
                }
            }

            if (showExifSheet) {
                val palette = LocalFinderPalette.current
                Surface(
                    color = palette.canvasBg,
                    shape = RoundedCornerShape(14.dp),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(20.dp)
                        .widthIn(max = 360.dp)
                ) {
                    val info = exifInfo
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Photo Details & EXIF", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            IconButton(onClick = { showExifSheet = false }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, "Close", modifier = Modifier.size(16.dp))
                            }
                        }
                        HorizontalDivider()
                        if (info == null) {
                            Text("Reading metadata…", fontSize = 12.5.sp)
                        } else {
                            ExifRow("File", info.fileName)
                            ExifRow("Date Created", info.dateTaken)
                            ExifRow("Dimensions", info.dimensions)
                            ExifRow("Size", info.sizeText)
                            ExifRow("Camera", info.camera)
                            ExifRow("Exposure", info.lensSettings)
                            ExifRow("Path", info.path)
                            if (info.latitude != null && info.longitude != null) {
                                ExifRow("GPS", "${info.latitude}, ${info.longitude}")
                                Button(
                                    onClick = { ActionRouter.openInMaps(info.latitude, info.longitude) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.LocationOn, null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open in Apple Maps")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerActionBtn(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = Color.White, fontSize = 10.5.sp, maxLines = 1)
    }
}

@Composable
private fun ExifRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(92.dp))
        Text(value, fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}
