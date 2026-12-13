package com.example.koofrhub.macos

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

private data class PhotoCluster(
    val id: String,
    val centerLat: Double,
    val centerLon: Double,
    val photos: List<PhotoItem>
) {
    val cover: PhotoItem get() = photos.first()
    val count: Int get() = photos.size
}

private val darkMapInvertFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

private fun lonToTileX(lon: Double, zoom: Int): Double =
    (lon + 180.0) / 360.0 * (1 shl zoom)

private fun latToTileY(lat: Double, zoom: Int): Double {
    val rad = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
    return (1.0 - asinh(tan(rad)) / PI) / 2.0 * (1 shl zoom)
}

private fun tileXToLon(x: Double, zoom: Int): Double =
    x / (1 shl zoom) * 360.0 - 180.0

private fun tileYToLat(y: Double, zoom: Int): Double {
    val n = PI - 2.0 * PI * y / (1 shl zoom)
    return Math.toDegrees(atan(sinh(n)))
}

private fun tileUrlFor(style: MapLayerStyle, z: Int, x: Int, y: Int): String {
    return when (style) {
        MapLayerStyle.STREET -> "https://tile.openstreetmap.org/$z/$x/$y.png"
        MapLayerStyle.SATELLITE -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
        MapLayerStyle.TOPO -> "https://tile.opentopomap.org/$z/$x/$y.png"
    }
}

private fun clusterPhotos(photos: List<PhotoItem>, zoom: Int): List<PhotoCluster> {
    if (photos.isEmpty()) return emptyList()
    if (zoom >= 17) {
        return photos.groupBy {
            val rLat = Math.round((it.latitude ?: 0.0) * 10000.0)
            val rLon = Math.round((it.longitude ?: 0.0) * 10000.0)
            "$rLat,$rLon"
        }.entries.map { (k, list) ->
            PhotoCluster(
                id = k,
                centerLat = list.mapNotNull { it.latitude }.average(),
                centerLon = list.mapNotNull { it.longitude }.average(),
                photos = list.sortedByDescending { it.dateTakenMs }
            )
        }
    }
    val cellDeg = (180.0 / (2.0.pow(zoom.coerceIn(1, 17)) * 1.4)).coerceIn(0.0005, 45.0)
    return photos.groupBy { p ->
        val lat = p.latitude ?: 0.0
        val lon = p.longitude ?: 0.0
        "${floor(lat / cellDeg).toLong()}_${floor(lon / cellDeg).toLong()}"
    }.entries.map { (k, list) ->
        PhotoCluster(
            id = k,
            centerLat = list.mapNotNull { it.latitude }.average(),
            centerLon = list.mapNotNull { it.longitude }.average(),
            photos = list.sortedByDescending { it.dateTakenMs }
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PhotoMapView(
    allPhotos: List<PhotoItem>,
    mapLayerStyle: MapLayerStyle,
    isScanningGeo: Boolean,
    geoScanProgress: String,
    onMapLayerChange: (MapLayerStyle) -> Unit,
    onRescanGeo: () -> Unit,
    onOpenViewer: (List<PhotoItem>, Int) -> Unit,
    onSharePhoto: (PhotoItem) -> Unit,
    onPrintPhoto: (PhotoItem) -> Unit
) {
    val palette = LocalFinderPalette.current
    val density = LocalDensity.current
    val tileCacheDir = remember { File(ActionRouter.cacheDir, "map_tiles").apply { mkdirs() } }

    val geotagged = remember(allPhotos) {
        allPhotos.filter { it.hasGps }.sortedByDescending { it.dateTakenMs }
    }

    var zoom by remember { mutableIntStateOf(5) }
    var centerLat by remember { mutableDoubleStateOf(4.2) }
    var centerLon by remember { mutableDoubleStateOf(102.0) }
    var selectedCluster by remember { mutableStateOf<PhotoCluster?>(null) }
    var layerMenuOpen by remember { mutableStateOf(false) }
    var didInitialFit by remember { mutableStateOf(false) }

    fun fitAllMarkers(viewportW: Double = 800.0, viewportH: Double = 600.0) {
        if (geotagged.isEmpty()) return
        if (geotagged.size == 1) {
            val p = geotagged.first()
            centerLat = p.latitude!!
            centerLon = p.longitude!!
            zoom = 14
            return
        }
        val minLat = geotagged.minOf { it.latitude!! }
        val maxLat = geotagged.maxOf { it.latitude!! }
        val minLon = geotagged.minOf { it.longitude!! }
        val maxLon = geotagged.maxOf { it.longitude!! }
        centerLat = (minLat + maxLat) / 2.0
        centerLon = (minLon + maxLon) / 2.0

        val latSpan = (maxLat - minLat).coerceAtLeast(0.005)
        val lonSpan = (maxLon - minLon).coerceAtLeast(0.005)
        val zLon = floor(ln((viewportW / 256.0) * (360.0 / lonSpan)) / ln(2.0)).toInt()
        val zLat = floor(ln((viewportH / 256.0) * (170.0 / latSpan)) / ln(2.0)).toInt()
        zoom = minOf(zLon, zLat).coerceIn(2, 16)
    }

    LaunchedEffect(geotagged.size) {
        if (!didInitialFit && geotagged.isNotEmpty()) {
            didInitialFit = true
            fitAllMarkers()
        }
    }

    val clusters = remember(geotagged, zoom) { clusterPhotos(geotagged, zoom) }

    Column(Modifier.fillMaxSize()) {
        if (isScanningGeo) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                color = palette.accentBlue,
                trackColor = Color.Transparent
            )
        }
        Surface(color = palette.toolbarBg, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.LocationOn, null, tint = palette.accentBlue, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isScanningGeo) geoScanProgress else "${geotagged.size} geotagged photos mapped · Zoom $zoom",
                    fontSize = 12.sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRescanGeo, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Refresh, "Rescan GPS", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }
        HorizontalDivider(color = palette.divider, thickness = 0.6.dp)

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 780.dp
            val mapFraction = if (isWide) 0.64f else 1f
            val mapWidthPx = with(density) { (maxWidth * mapFraction).toPx().toDouble() }.coerceAtLeast(200.0)
            val mapHeightPx = with(density) { maxHeight.toPx().toDouble() }.coerceAtLeast(200.0)

            val tileSize = 256.0
            val nTiles = 1 shl zoom
            val centerTileX = lonToTileX(centerLon, zoom)
            val centerTileY = latToTileY(centerLat, zoom)

            val topLeftTileX = centerTileX - (mapWidthPx / 2.0) / tileSize
            val topLeftTileY = centerTileY - (mapHeightPx / 2.0) / tileSize

            val minLatVis = tileYToLat(topLeftTileY + mapHeightPx / tileSize, zoom)
            val maxLatVis = tileYToLat(topLeftTileY, zoom)
            val minLonVis = tileXToLon(topLeftTileX, zoom)
            val maxLonVis = tileXToLon(topLeftTileX + mapWidthPx / tileSize, zoom)

            val visiblePhotos = remember(geotagged, minLatVis, maxLatVis, minLonVis, maxLonVis) {
                geotagged.filter { p ->
                    val la = p.latitude ?: return@filter false
                    val lo = p.longitude ?: return@filter false
                    la in minLatVis..maxLatVis && lo in minLonVis..maxLonVis
                }.take(240)
            }

            Row(Modifier.fillMaxSize()) {
                // Interactive Slippy Tile Map Canvas
                Box(
                    modifier = Modifier
                        .weight(if (isWide) 1.75f else 1f)
                        .fillMaxHeight()
                        .clipToBounds()
                        .background(if (palette.isDark) Color(0xFF1A1D21) else Color(0xFFE6EEF4))
                        .onPointerEvent(PointerEventType.Scroll) { event ->
                            val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            if (dy < -0.1f && zoom < 18) zoom += 1
                            else if (dy > 0.1f && zoom > 2) zoom -= 1
                        }
                        .pointerInput(zoom) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val dTileX = -dragAmount.x / tileSize
                                val dTileY = -dragAmount.y / tileSize
                                val nextTileX = (lonToTileX(centerLon, zoom) + dTileX).coerceIn(0.0, nTiles.toDouble())
                                val nextTileY = (latToTileY(centerLat, zoom) + dTileY).coerceIn(0.0, nTiles.toDouble())
                                centerLon = tileXToLon(nextTileX, zoom).coerceIn(-180.0, 180.0)
                                centerLat = tileYToLat(nextTileY, zoom).coerceIn(-85.0, 85.0)
                            }
                        }
                ) {
                    val startX = floor(topLeftTileX).toInt()
                    val endX = ceil(topLeftTileX + mapWidthPx / tileSize).toInt()
                    val startY = floor(topLeftTileY).toInt()
                    val endY = ceil(topLeftTileY + mapHeightPx / tileSize).toInt()

                    for (tx in startX..endX) {
                        for (ty in startY..endY) {
                            if (ty < 0 || ty >= nTiles) continue
                            val wrappedX = ((tx % nTiles) + nTiles) % nTiles
                            val px = ((tx - topLeftTileX) * tileSize).roundToInt()
                            val py = ((ty - topLeftTileY) * tileSize).roundToInt()

                            MapTileImage(
                                style = mapLayerStyle,
                                z = zoom,
                                x = wrappedX,
                                y = ty,
                                cacheDir = tileCacheDir,
                                invertColors = palette.isDark && mapLayerStyle == MapLayerStyle.STREET,
                                modifier = Modifier
                                    .offset { IntOffset(px, py) }
                                    .size(256.dp / density.density)
                            )
                        }
                    }

                    // Photo Thumbnail Cluster Pins
                    val pinSizePx = with(density) { 52.dp.toPx() }
                    clusters.forEach { cluster ->
                        val cx = (lonToTileX(cluster.centerLon, zoom) - topLeftTileX) * tileSize
                        val cy = (latToTileY(cluster.centerLat, zoom) - topLeftTileY) * tileSize
                        if (cx in -80.0..(mapWidthPx + 80.0) && cy in -80.0..(mapHeightPx + 80.0)) {
                            PhotoClusterMarker(
                                cluster = cluster,
                                accentColor = palette.accentBlue,
                                modifier = Modifier.offset {
                                    IntOffset(
                                        (cx - pinSizePx / 2.0).roundToInt(),
                                        (cy - pinSizePx).roundToInt()
                                    )
                                },
                                onClick = {
                                    if (cluster.count > 1 && zoom < 16) {
                                        centerLat = cluster.centerLat
                                        centerLon = cluster.centerLon
                                        zoom = (zoom + 2).coerceAtMost(17)
                                    } else {
                                        selectedCluster = cluster
                                    }
                                }
                            )
                        }
                    }

                    // Attribution pill
                    Surface(
                        color = palette.canvasBg.copy(alpha = 0.86f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                    ) {
                        val attrText = when (mapLayerStyle) {
                            MapLayerStyle.STREET -> "© OpenStreetMap contributors"
                            MapLayerStyle.SATELLITE -> "© Esri, Maxar"
                            MapLayerStyle.TOPO -> "© OpenTopoMap, © OSM"
                        }
                        Text(attrText, fontSize = 10.sp, color = palette.textSecondary, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                    }

                    // Map Controls (Layer switcher, Fit all, Zoom +/-)
                    Column(
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Box {
                            SmallFloatingActionButton(
                                onClick = { layerMenuOpen = true },
                                containerColor = palette.toolbarBg,
                                contentColor = palette.textPrimary
                            ) { Icon(Icons.Rounded.Layers, "Map Layer", modifier = Modifier.size(19.dp)) }
                            DropdownMenu(expanded = layerMenuOpen, onDismissRequest = { layerMenuOpen = false }) {
                                MapLayerStyle.values().forEach { style ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                style.label + if (style == mapLayerStyle) " ✓" else "",
                                                fontWeight = if (style == mapLayerStyle) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            onMapLayerChange(style)
                                            layerMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                        SmallFloatingActionButton(
                            onClick = { fitAllMarkers(mapWidthPx, mapHeightPx) },
                            containerColor = palette.toolbarBg,
                            contentColor = palette.accentBlue
                        ) { Icon(Icons.Rounded.FilterCenterFocus, "Fit All", modifier = Modifier.size(19.dp)) }
                        SmallFloatingActionButton(
                            onClick = { if (zoom < 18) zoom += 1 },
                            containerColor = palette.toolbarBg,
                            contentColor = palette.textPrimary
                        ) { Icon(Icons.Rounded.Add, "Zoom In", modifier = Modifier.size(19.dp)) }
                        SmallFloatingActionButton(
                            onClick = { if (zoom > 2) zoom -= 1 },
                            containerColor = palette.toolbarBg,
                            contentColor = palette.textPrimary
                        ) { Icon(Icons.Rounded.Remove, "Zoom Out", modifier = Modifier.size(19.dp)) }
                    }

                    if (!isScanningGeo && geotagged.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = palette.canvasBg.copy(alpha = 0.95f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp)
                                .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.Map, null, tint = palette.accentBlue, modifier = Modifier.size(38.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("No Geotagged Photos Found", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Photos with GPS EXIF metadata appear pinned on this map. Add folders with geotagged photos or click Rescan GPS.",
                                    fontSize = 12.sp,
                                    color = palette.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(10.dp))
                                Button(onClick = onRescanGeo) { Text("Rescan GPS") }
                            }
                        }
                    }

                    val sc = selectedCluster
                    if (sc != null && sc.count == 1) {
                        val p = sc.cover
                        SinglePhotoMapCard(
                            item = p,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .width(380.dp)
                                .padding(bottom = 26.dp),
                            onClose = { selectedCluster = null },
                            onView = { onOpenViewer(listOf(p), 0) },
                            onShare = { onSharePhoto(p) },
                            onPrint = { onPrintPhoto(p) },
                            onOpenMaps = { ActionRouter.openInMaps(p.latitude!!, p.longitude!!) }
                        )
                    }
                }

                // Right Area / Selected Pin Split Panel
                if (isWide) {
                    VerticalDivider(color = palette.divider, thickness = 1.dp)
                    val panelPhotos = selectedCluster?.photos ?: visiblePhotos
                    val panelTitle = if (selectedCluster != null) {
                        "Selected Pin (${selectedCluster!!.count})"
                    } else {
                        "In This Area (${visiblePhotos.size})"
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(palette.sidebarBg)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.toolbarBg)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                panelTitle,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (selectedCluster != null) {
                                TextButton(
                                    onClick = { selectedCluster = null },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) { Text("Show Area", fontSize = 11.5.sp) }
                            }
                        }
                        HorizontalDivider(color = palette.divider)
                        if (panelPhotos.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Drag or zoom the map to inspect photos in an area.", color = palette.textSecondary, fontSize = 12.sp)
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 104.dp),
                                contentPadding = PaddingValues(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(panelPhotos, key = { it.id }) { p ->
                                    MapThumbTile(item = p) {
                                        val idx = panelPhotos.indexOfFirst { it.id == p.id }.coerceAtLeast(0)
                                        onOpenViewer(panelPhotos, idx)
                                    }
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
private fun MapTileImage(
    style: MapLayerStyle,
    z: Int,
    x: Int,
    y: Int,
    cacheDir: File,
    invertColors: Boolean,
    modifier: Modifier
) {
    val url = remember(style, z, x, y) { tileUrlFor(style, z, x, y) }
    val diskFile = remember(style, z, x, y) { File(cacheDir, "${style.name}/$z/$x/$y.tile") }
    var bmp by remember(url) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(url) {
        bmp = ImageLoaderCache.loadUrlBitmap(url, diskFile)
    }

    val loaded = bmp
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            colorFilter = if (invertColors) darkMapInvertFilter else null,
            modifier = modifier
        )
    } else {
        Box(modifier = modifier.border(0.3.dp, Color.Gray.copy(alpha = 0.15f)))
    }
}

@Composable
private fun PhotoClusterMarker(
    cluster: PhotoCluster,
    accentColor: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val bmp = rememberPhotoBitmap(cluster.cover)
    Box(modifier = modifier.size(56.dp).clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(48.dp)
                .shadow(4.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White)
                .padding(2.5.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accentColor)
        ) {
            if (bmp != null) {
                Image(bitmap = bmp, contentDescription = cluster.cover.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        if (cluster.count > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(accentColor)
                    .border(1.5.dp, Color.White, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    if (cluster.count > 999) "999+" else cluster.count.toString(),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun MapThumbTile(item: PhotoItem, onClick: () -> Unit) {
    val bmp = rememberPhotoBitmap(item)
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(LocalFinderPalette.current.canvasBg)
            .clickable(onClick = onClick)
    ) {
        if (bmp != null) {
            Image(bitmap = bmp, contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun SinglePhotoMapCard(
    item: PhotoItem,
    modifier: Modifier,
    onClose: () -> Unit,
    onView: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onOpenMaps: () -> Unit
) {
    val palette = LocalFinderPalette.current
    val bmp = rememberPhotoBitmap(item)
    Card(
        colors = CardDefaults.cardColors(containerColor = palette.canvasBg),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier
            .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
            .clickable(onClick = onView)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.sidebarBg)
            ) {
                if (bmp != null) {
                    Image(bitmap = bmp, contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    Formatters.photoDayGroup(item.dateTakenMs) + (if (item.dateCreatedSource.isNotBlank()) " · ${item.dateCreatedSource}" else ""),
                    fontSize = 11.sp,
                    color = palette.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onShare, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Share, "Reveal in Finder", tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onPrint, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Print, "Print", tint = palette.accentBlue, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onOpenMaps, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.OpenInNew, "Open in Apple Maps", tint = palette.accentBlue, modifier = Modifier.size(16.dp))
                    }
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Close, "Close", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}
