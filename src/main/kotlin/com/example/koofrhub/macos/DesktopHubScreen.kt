package com.example.koofrhub.macos

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.io.File

@Composable
fun DesktopHubScreen(
    state: HubUiState,
    photoState: PhotoHubUiState,
    dialogs: HubDialogsState,
    actions: HubActions
) {
    val config = state.config
    val activeTab = state.activeTab
    val currentLocation = state.currentLocation
    val items = state.items
    val breadcrumbs = state.breadcrumbs
    val searchQuery = state.searchQuery
    val searchActive = state.searchActive
    val searchScope = state.searchScope
    val isSearchingGlobal = state.isSearchingGlobal
    val photoSearchQuery = state.photoSearchQuery
    val photoSearchActive = state.photoSearchActive
    val typeFilter = state.typeFilter
    val isBusy = state.isBusy
    val statusText = state.statusText
    val statusIsError = state.statusIsError
    val statusAccountId = state.statusAccountId
    val canGoBack = state.canGoBack
    val multiSelectActive = state.multiSelectActive
    val selectedIds = state.selectedIds
    val inspectorNode = state.inspectorNode
    val accounts = state.accounts
    val rootsByAccount = state.rootsByAccount
    val pinnedItems = state.pinnedItems
    val clipboard = state.clipboard
    val dirtyEdits = state.dirtyEdits
    val trashEntries = state.trashEntries
    val storageTotalFree = state.storageTotalFree

    val palette = LocalFinderPalette.current
    val isBrowsingFiles = activeTab == DesktopTab.FILES
    val isWriteable = isBrowsingFiles &&
        !searchActive &&
        currentLocation.source != StorageSource.CATEGORY &&
        !currentLocation.isKoofrVirtualRoot

    Row(modifier = Modifier.fillMaxSize().background(palette.canvasBg)) {
        // Left Finder Navigation Rail
        NavigationRail(
            containerColor = palette.sidebarBg,
            header = {
                Box(
                    modifier = Modifier
                        .padding(top = 8.dp, bottom = 6.dp)
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accentBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Folder, "Koofr Hub", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        ) {
            val railColors = NavigationRailItemDefaults.colors(
                selectedIconColor = palette.accentBlue,
                selectedTextColor = palette.accentBlue,
                indicatorColor = palette.selectionSoftBg,
                unselectedIconColor = palette.textSecondary,
                unselectedTextColor = palette.textSecondary
            )
            listOf(
                Triple(DesktopTab.HOME, "Home", Icons.Rounded.Home),
                Triple(DesktopTab.FILES, "Files", Icons.Rounded.Folder),
                Triple(DesktopTab.PHOTOS, "Photos", Icons.Rounded.PhotoLibrary),
                Triple(DesktopTab.PINNED, "Pinned", Icons.Rounded.PushPin),
                Triple(DesktopTab.TOOLS, "Tools", Icons.Rounded.Widgets)
            ).forEach { (tab, lbl, icon) ->
                NavigationRailItem(
                    selected = activeTab == tab,
                    onClick = { actions.onTabChange(tab) },
                    icon = { Icon(icon, lbl) },
                    label = { Text(lbl, fontSize = 10.5.sp, maxLines = 1) },
                    colors = railColors
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = actions::onToggleLightDark) {
                Icon(
                    if (palette.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = if (palette.isDark) "Switch to Light Theme" else "Switch to Dark Theme",
                    tint = palette.textPrimary
                )
            }
            IconButton(onClick = { actions.onRequestSettings(true) }) {
                Icon(Icons.Rounded.Settings, "Settings", tint = palette.textPrimary)
            }
            Spacer(Modifier.height(10.dp))
        }
        VerticalDivider(color = palette.divider, thickness = 1.dp)

        Scaffold(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            containerColor = palette.canvasBg,
            topBar = {
                DesktopTopBar(
                    activeTab = activeTab,
                    currentLocation = currentLocation,
                    accounts = accounts,
                    isWriteable = isWriteable,
                    fileSearchActive = searchActive,
                    fileSearchQuery = searchQuery,
                    photoSearchActive = photoSearchActive,
                    photoSearchQuery = photoSearchQuery,
                    canGoBack = canGoBack,
                    multiSelectActive = multiSelectActive,
                    selectedCount = selectedIds.size,
                    sortField = config.sortField,
                    sortAscending = config.sortAscending,
                    onBackClick = actions::onGoBack,
                    onFileSearchToggle = actions::onSearchToggle,
                    onFileSearchChange = actions::onSearchChange,
                    onHomeSearchClick = actions::onQuickGlobalSearchFromHome,
                    onPhotoSearchToggle = actions::onPhotoSearchToggle,
                    onPhotoSearchChange = actions::onPhotoSearchChange,
                    onNewFolder = { actions.onRequestNewFolder(true) },
                    onImportFiles = actions::onTriggerImportFiles,
                    onToggleMultiSelect = { actions.onToggleMultiSelect(!multiSelectActive) },
                    onSelectAll = actions::onSelectAllToggle,
                    onSortChange = actions::onSortChange,
                    onRefresh = actions::onRefresh,
                    onPinCurrent = actions::onPinCurrentFolder,
                    onOpenManageClouds = { actions.onOpenManageClouds(true) }
                )
            },
            bottomBar = {
                if (multiSelectActive && isBrowsingFiles) {
                    BatchFileActionBar(
                        source = currentLocation.source,
                        selectedCount = selectedIds.size,
                        onCopy = actions::onBatchCopy,
                        onCut = actions::onBatchCut,
                        onZip = actions::onBatchCompressZip,
                        onRename = actions::onBatchRename,
                        onTransfer = actions::onBatchTransfer,
                        onReveal = actions::onBatchReveal,
                        onDelete = actions::onBatchDelete
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isBusy || isSearchingGlobal) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(2.5.dp),
                        color = palette.accentBlue,
                        trackColor = Color.Transparent
                    )
                }

                if (statusText.isNotBlank()) {
                    val errAcc = accounts.firstOrNull { it.id == statusAccountId }
                    val bannerBg = if (statusIsError) palette.dangerRed.copy(alpha = 0.14f) else palette.sidebarBg
                    val bannerFg = if (statusIsError) palette.dangerRed else palette.textPrimary
                    Surface(
                        color = bannerBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { actions.onShowStatusDetail(true) }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (statusIsError) {
                                Icon(Icons.Rounded.Warning, null, tint = palette.dangerRed, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                statusText,
                                fontSize = 12.sp,
                                color = bannerFg,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (errAcc != null) {
                                TextButton(
                                    onClick = { actions.onReconnectAccount(errAcc) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text("Reconnect", fontSize = 11.5.sp, color = palette.accentBlue, fontWeight = FontWeight.SemiBold)
                                }
                                TextButton(
                                    onClick = { actions.onEditAccount(errAcc) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) { Text("Edit", fontSize = 11.5.sp, color = palette.textPrimary) }
                                TextButton(
                                    onClick = { actions.onRequestRemoveAccount(errAcc) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) { Text("Remove Cloud", fontSize = 11.5.sp, color = palette.dangerRed, fontWeight = FontWeight.SemiBold) }
                            }
                            IconButton(onClick = actions::onDismissStatus, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, "Dismiss", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    HorizontalDivider(color = if (statusIsError) palette.dangerRed.copy(alpha = 0.35f) else palette.divider, thickness = 0.5.dp)
                }

                if (dirtyEdits.isNotEmpty() && activeTab != DesktopTab.TOOLS && activeTab != DesktopTab.PHOTOS) {
                    val edit = dirtyEdits.first()
                    Surface(color = palette.selectionSoftBg, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CloudDone, null, tint = palette.accentBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (dirtyEdits.size == 1) "Edited locally: ${edit.displayName} → Push back to ${edit.mountName}"
                                else "${dirtyEdits.size} cloud files edited locally",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (dirtyEdits.size == 1) actions.onSyncPendingEdit(edit, false)
                                    else actions.onTabChange(DesktopTab.TOOLS)
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) { Text(if (dirtyEdits.size == 1) "Push Changes" else "Review", fontSize = 11.sp) }
                            IconButton(onClick = { actions.onDismissPendingEdit(edit) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, "Dismiss", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                if (clipboard != null && clipboard.items.isNotEmpty() && isBrowsingFiles) {
                    Surface(color = palette.toolbarBg, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (clipboard.op == ClipboardOp.COPY) Icons.Rounded.ContentCopy else Icons.Rounded.ContentCut,
                                null,
                                tint = palette.accentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${if (clipboard.op == ClipboardOp.COPY) "Copied" else "Ready to move"} ${clipboard.items.size} item(s)",
                                fontSize = 12.sp,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (isWriteable) {
                                Button(
                                    onClick = actions::onPasteHere,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) { Text(if (clipboard.op == ClipboardOp.COPY) "Paste Here" else "Move Here", fontSize = 11.sp) }
                                Spacer(Modifier.width(4.dp))
                            }
                            TextButton(onClick = actions::onClearClipboard, modifier = Modifier.height(28.dp)) {
                                Text("Cancel", fontSize = 11.sp, color = palette.textSecondary)
                            }
                        }
                    }
                    HorizontalDivider(color = palette.divider, thickness = 0.5.dp)
                }

                when (activeTab) {
                    DesktopTab.HOME -> {
                        HomeHubView(
                            storageTotalFree = storageTotalFree,
                            accounts = accounts,
                            trashCount = trashEntries.size,
                            onOpenLocal = { path -> actions.onNavigate(LocationRef(StorageSource.LOCAL, "", "", path)) },
                            onOpenCategory = actions::onOpenCategory,
                            onOpenPhotos = { actions.onTabChange(DesktopTab.PHOTOS) },
                            onOpenAccount = actions::onOpenAccountRoot,
                            onEditAccount = actions::onEditAccount,
                            onRemoveAccount = actions::onRequestRemoveAccount,
                            onAddAccount = actions::onOpenAddAccount,
                            onOpenRecycleBin = { actions.onOpenRecycleBin(true) },
                            onOpenAnalyzer = { actions.onOpenAnalyzer(true) },
                            onOpenApps = { actions.onOpenAppsSheet(true) },
                            onOpenPrintTool = { actions.onOpenWithPrintEmbedded(null) }
                        )
                    }

                    DesktopTab.FILES -> {
                        FinderTabStrip(
                            tabs = state.browserTabs,
                            activeTabId = state.activeBrowserTabId,
                            accounts = accounts,
                            onSelectTab = actions::onSelectBrowserTab,
                            onCloseTab = actions::onCloseBrowserTab,
                            onNewTab = { actions.onNewBrowserTab() }
                        )
                        if (searchActive) {
                            Surface(color = palette.toolbarBg, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Scope:", fontSize = 11.5.sp, color = palette.textSecondary)
                                    SearchScope.values().forEach { sc ->
                                        FilterChip(
                                            selected = searchScope == sc,
                                            onClick = { actions.onSearchScopeChange(sc) },
                                            label = { Text(sc.label, fontSize = 11.5.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = palette.selectionSoftBg,
                                                selectedLabelColor = palette.accentBlue
                                            ),
                                            modifier = Modifier.height(30.dp)
                                        )
                                    }
                                    if (isSearchingGlobal) {
                                        Text("Searching…", fontSize = 11.5.sp, color = palette.accentBlue)
                                    }
                                }
                            }
                            HorizontalDivider(color = palette.divider, thickness = 0.5.dp)
                        }

                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                if (!searchActive || searchScope == SearchScope.FOLDER) {
                                    FilesBrowserStrip(
                                        currentLocation = currentLocation,
                                        accounts = accounts,
                                        rootsByAccount = rootsByAccount,
                                        breadcrumbs = breadcrumbs,
                                        typeFilter = typeFilter,
                                        viewMode = config.viewMode,
                                        itemCount = items.size,
                                        onNavigate = actions::onNavigate,
                                        onOpenAccount = actions::onOpenAccountRoot,
                                        onTypeFilterChange = actions::onTypeFilterChange,
                                        onToggleViewMode = actions::onToggleViewMode,
                                        onAddAccount = actions::onOpenAddAccount,
                                        onManageClouds = { actions.onOpenManageClouds(true) },
                                        onEditAccount = actions::onEditAccount
                                    )
                                } else {
                                    Surface(color = palette.sidebarBg, modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                if (searchQuery.isBlank()) "Type a filename above to search ${searchScope.label}."
                                                else "${items.size} result(s) in ${searchScope.label}",
                                                fontSize = 12.sp,
                                                color = palette.textSecondary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(onClick = actions::onToggleViewMode, modifier = Modifier.size(30.dp)) {
                                                Icon(
                                                    if (config.viewMode == DesktopViewMode.LIST) Icons.Rounded.GridView else Icons.Rounded.ViewList,
                                                    "Toggle view",
                                                    tint = palette.textPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (items.isEmpty()) {
                                    EmptyStateBlock(
                                        icon = Icons.Rounded.FolderOpen,
                                        title = if (searchQuery.isNotBlank() || typeFilter != FileTypeFilter.ALL) "No matching items" else "Empty folder",
                                        subtitle = if (searchActive && searchQuery.isBlank()) "Enter a keyword above to search."
                                        else if (isWriteable) "Click Import or New Folder in the toolbar to add files."
                                        else "Use the location chips above or refresh.",
                                        actionLabel = if (isWriteable && searchQuery.isBlank() && typeFilter == FileTypeFilter.ALL) "Import Files" else null,
                                        onAction = actions::onTriggerImportFiles
                                    )
                                } else if (config.viewMode == DesktopViewMode.LIST) {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(bottom = 24.dp)
                                    ) {
                                        items(items, key = { it.id }) { node ->
                                            val isInspected = inspectorNode?.id == node.id
                                            FileListRow(
                                                node = node,
                                                multiSelect = multiSelectActive,
                                                selected = (node.id in selectedIds) || isInspected,
                                                showParentHint = searchActive && searchScope != SearchScope.FOLDER,
                                                onTap = {
                                                    if (!multiSelectActive) {
                                                        if (inspectorNode?.id == node.id) actions.onItemTap(node)
                                                        else actions.onItemSelectInspector(node)
                                                    } else {
                                                        actions.onItemTap(node)
                                                    }
                                                },
                                                onDoubleTap = { actions.onItemTap(node) },
                                                onLongPress = { actions.onItemMore(node) },
                                                onMore = { actions.onItemMore(node) }
                                            )
                                            HorizontalDivider(
                                                color = palette.divider.copy(alpha = 0.6f),
                                                thickness = 0.5.dp,
                                                modifier = Modifier.padding(start = 66.dp)
                                            )
                                        }
                                    }
                                } else {
                                    LazyVerticalGrid(
                                        columns = GridCells.Adaptive(minSize = 156.dp),
                                        contentPadding = PaddingValues(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(items, key = { it.id }) { node ->
                                            val isInspected = inspectorNode?.id == node.id
                                            FileGridCard(
                                                node = node,
                                                multiSelect = multiSelectActive,
                                                selected = (node.id in selectedIds) || isInspected,
                                                onTap = {
                                                    if (!multiSelectActive) {
                                                        if (inspectorNode?.id == node.id) actions.onItemTap(node)
                                                        else actions.onItemSelectInspector(node)
                                                    } else {
                                                        actions.onItemTap(node)
                                                    }
                                                },
                                                onDoubleTap = { actions.onItemTap(node) },
                                                onLongPress = { actions.onItemMore(node) },
                                                onMore = { actions.onItemMore(node) }
                                            )
                                        }
                                    }
                                }
                            }

                            // Finder Right-Hand Inspector Pane
                            VerticalDivider(color = palette.divider, thickness = 1.dp)
                            FinderInspectorPane(
                                node = inspectorNode,
                                canModify = inspectorNode != null &&
                                    inspectorNode.source != StorageSource.CATEGORY &&
                                    !(inspectorNode.source == StorageSource.REMOTE && currentLocation.isKoofrVirtualRoot),
                                hasHostedPrint = config.printPortalUrl.isNotBlank(),
                                useRecycleBin = config.useRecycleBin,
                                onOpen = { if (inspectorNode != null) actions.onItemTap(inspectorNode) },
                                onOpenInNewTab = { if (inspectorNode != null) actions.onOpenInNewTab(inspectorNode) },
                                onOpenWithChooser = { if (inspectorNode != null) actions.onOpenWithChooser(inspectorNode) },
                                onOpenMicrosoftWeb = { if (inspectorNode != null) actions.onOpenWithMicrosoftWeb(inspectorNode) },
                                onOpenGeminiWeb = { if (inspectorNode != null) actions.onOpenWithGeminiWeb(inspectorNode) },
                                onPrintEmbedded = { if (inspectorNode != null) actions.onOpenWithPrintEmbedded(inspectorNode) },
                                onReveal = { if (inspectorNode != null) actions.onRevealNode(inspectorNode) },
                                onProperties = { if (inspectorNode != null) actions.onShowProperties(inspectorNode) },
                                onPin = { if (inspectorNode != null) actions.onPinNode(inspectorNode) },
                                onRename = { if (inspectorNode != null) actions.onRequestRename(inspectorNode) },
                                onDelete = { if (inspectorNode != null) actions.onRequestDelete(listOf(inspectorNode)) }
                            )
                        }
                    }

                    DesktopTab.PHOTOS -> {
                        PhotoHubScreen(
                            devicePhotos = photoState.devicePhotos,
                            cloudPhotos = photoState.cloudPhotos,
                            cloudAccounts = accounts,
                            selectedCloudAccountId = photoState.selectedPhotoCloudAccountId,
                            cloudPhotoPath = photoState.cloudPhotoPath,
                            cloudPhotoFolders = photoState.cloudPhotoFolders,
                            favoritePhotoKeys = photoState.favoritePhotoKeys,
                            gridColumns = config.photoGridColumns,
                            searchQuery = photoSearchQuery,
                            isLoadingDevice = photoState.isLoadingDevicePhotos,
                            isLoadingCloud = photoState.isLoadingCloudPhotos,
                            isScanningGeo = photoState.isScanningGeo,
                            geoScanProgress = photoState.geoScanProgress,
                            mapLayerStyle = config.mapLayerStyle,
                            onAddPhotoFolder = actions::onAddPhotoFolder,
                            onRefreshDevice = actions::onRefreshDevicePhotos,
                            onRescanGeo = actions::onRescanGeo,
                            onMapLayerChange = actions::onMapLayerChange,
                            onGridColumnsChange = actions::onPhotoGridColumnsChange,
                            onToggleFavorite = actions::onToggleFavoritePhoto,
                            onSelectCloudAccount = actions::onSelectPhotoCloudAccount,
                            onOpenCloudFolder = actions::onOpenPhotoCloudFolder,
                            onCloudFolderUp = actions::onPhotoCloudFolderUp,
                            onRefreshCloud = actions::onRefreshPhotoCloud,
                            onRevealPhotos = actions::onRevealPhotos,
                            onUploadPhotosToCloud = actions::onUploadPhotosToCloud,
                            onZipPhotos = actions::onZipPhotos,
                            onDeletePhotos = actions::onDeletePhotos,
                            onOpenInPrintTool = actions::onOpenPhotoInPrint,
                            onOpenInGemini = actions::onOpenPhotoInGemini,
                            onOpenWithExternal = actions::onOpenPhotoExternal,
                            onFavoriteBatch = actions::onFavoritePhotoBatch,
                            onOpenAddAccount = actions::onOpenAddAccount
                        )
                    }

                    DesktopTab.PINNED -> {
                        PinnedListView(
                            pinnedItems = pinnedItems,
                            onOpenPinned = actions::onOpenPinned,
                            onMovePin = actions::onMovePin,
                            onUnpin = actions::onUnpin
                        )
                    }

                    DesktopTab.TOOLS -> {
                        ToolsDashboardView(
                            config = config,
                            accounts = accounts,
                            dirtyEdits = dirtyEdits,
                            trashCount = trashEntries.size,
                            onOpenPrintEmbedded = { actions.onOpenWithPrintEmbedded(null) },
                            onOpenPrintHosted = { actions.onOpenWithPrintHosted(null) },
                            onLaunchGemini = actions::onLaunchGeminiWeb,
                            onOpenStaging = { actions.onNavigate(LocationRef(StorageSource.LOCAL, "", "", LocalRepository.stagingDir.absolutePath)) },
                            onOpenPrintQueue = { actions.onNavigate(LocationRef(StorageSource.LOCAL, "", "", LocalRepository.printQueueDir.absolutePath)) },
                            onOpenRecycleBin = { actions.onOpenRecycleBin(true) },
                            onOpenAnalyzer = { actions.onOpenAnalyzer(true) },
                            onOpenApps = { actions.onOpenAppsSheet(true) },
                            onManageClouds = { actions.onOpenManageClouds(true) },
                            onToggleTheme = actions::onToggleLightDark,
                            onOpenSettings = { actions.onRequestSettings(true) },
                            onSyncPendingEdit = { actions.onSyncPendingEdit(it, false) },
                            onDismissPendingEdit = actions::onDismissPendingEdit
                        )
                    }
                }
            }
        }
    }

    DesktopHubDialogs(
        state = state,
        dialogs = dialogs,
        actions = actions
    )
}

@Composable
private fun DesktopHubDialogs(
    state: HubUiState,
    dialogs: HubDialogsState,
    actions: HubActions
) {
    val palette = LocalFinderPalette.current
    val config = state.config
    val currentLocation = state.currentLocation
    val accounts = state.accounts
    val pinnedItems = state.pinnedItems
    val trashEntries = state.trashEntries
    val statusText = state.statusText
    val statusIsError = state.statusIsError
    val statusAccountId = state.statusAccountId

    val actionSheetNode = dialogs.actionSheetNode
    if (actionSheetNode != null) {
        val node = actionSheetNode
        val isPinned = pinnedItems.any {
            it.source == node.source &&
                it.accountId == node.accountId &&
                it.path.trimEnd('/') == node.path.trimEnd('/')
        }
        Dialog(onDismissRequest = actions::onDismissActionSheet) {
            Surface(
                color = palette.canvasBg,
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 12.dp,
                modifier = Modifier.widthIn(min = 380.dp, max = 460.dp)
            ) {
                NodeActionDialogContent(
                    node = node,
                    isPinned = isPinned,
                    canModify = node.source != StorageSource.CATEGORY && !(node.source == StorageSource.REMOTE && currentLocation.isKoofrVirtualRoot),
                    hasHostedPrint = config.printPortalUrl.isNotBlank(),
                    useRecycleBin = config.useRecycleBin,
                    onClose = actions::onDismissActionSheet,
                    onOpen = { actions.onDismissActionSheet(); actions.onItemTap(node) },
                    onOpenInNewTab = { actions.onDismissActionSheet(); actions.onOpenInNewTab(node) },
                    onOpenWithChooser = { actions.onDismissActionSheet(); actions.onOpenWithChooser(node) },
                    onOpenMicrosoftWeb = { actions.onDismissActionSheet(); actions.onOpenWithMicrosoftWeb(node) },
                    onOpenGeminiWeb = { actions.onDismissActionSheet(); actions.onOpenWithGeminiWeb(node) },
                    onPrintEmbedded = { actions.onDismissActionSheet(); actions.onOpenWithPrintEmbedded(node) },
                    onPrintHosted = { actions.onDismissActionSheet(); actions.onOpenWithPrintHosted(node) },
                    onSendToStaging = { actions.onDismissActionSheet(); actions.onSendToStaging(node) },
                    onUploadToCloud = { actions.onDismissActionSheet(); actions.onUploadToDefaultCloud(node) },
                    onReveal = { actions.onDismissActionSheet(); actions.onRevealNode(node) },
                    onCompress = { actions.onDismissActionSheet(); actions.onCompressNode(node) },
                    onExtract = { actions.onDismissActionSheet(); actions.onExtractZipNode(node) },
                    onProperties = { actions.onDismissActionSheet(); actions.onShowProperties(node) },
                    onPin = { actions.onDismissActionSheet(); actions.onPinNode(node) },
                    onCopy = { actions.onDismissActionSheet(); actions.onCopyNode(node) },
                    onCut = { actions.onDismissActionSheet(); actions.onCutNode(node) },
                    onRename = { actions.onDismissActionSheet(); actions.onRequestRename(node) },
                    onMultiSelect = { actions.onDismissActionSheet(); actions.onToggleMultiSelect(true) },
                    onDelete = { actions.onDismissActionSheet(); actions.onRequestDelete(listOf(node)) }
                )
            }
        }
    }

    if (dialogs.showAccountEditor) {
        AddEditCloudAccountDialog(
            initial = dialogs.accountEditorTarget,
            onDismiss = actions::onDismissAccountEditor,
            onSave = actions::onSaveAccount,
            onRequestRemoveAccount = if (dialogs.accountEditorTarget != null) ({ actions.onRequestRemoveAccount(it) }) else null,
            onStartGooglePkce = actions::onStartGooglePkce,
            onStartOneDriveDeviceCode = actions::onStartOneDriveDeviceCode
        )
    }
    if (dialogs.showManageCloudsSheet) {
        ManageCloudAccountsSheet(
            accounts = accounts,
            onDismiss = { actions.onOpenManageClouds(false) },
            onOpenAccount = { acc -> actions.onOpenManageClouds(false); actions.onOpenAccountRoot(acc) },
            onReconnectAccount = { acc -> actions.onOpenManageClouds(false); actions.onReconnectAccount(acc) },
            onEditAccount = { acc -> actions.onOpenManageClouds(false); actions.onEditAccount(acc) },
            onRemoveAccount = { acc -> actions.onRequestRemoveAccount(acc) },
            onAddAccount = { actions.onOpenManageClouds(false); actions.onOpenAddAccount() }
        )
    }
    val delAcc = dialogs.deleteAccountTarget
    if (delAcc != null) {
        ConfirmRemoveAccountDialog(
            account = delAcc,
            onDismiss = actions::onDismissRemoveAccount,
            onConfirm = actions::onConfirmRemoveAccount
        )
    }
    if (dialogs.showStatusDetailDialog && statusText.isNotBlank()) {
        val errAcc = accounts.firstOrNull { it.id == statusAccountId }
        StatusDetailDialog(
            message = statusText,
            isError = statusIsError,
            account = errAcc,
            onDismiss = { actions.onShowStatusDetail(false) },
            onReconnect = if (errAcc != null) ({ actions.onReconnectAccount(it) }) else null,
            onRemoveAccount = if (errAcc != null) ({ actions.onRequestRemoveAccount(it) }) else null
        )
    }
    val dcPrompt = dialogs.deviceCodePrompt
    if (dcPrompt != null) {
        DeviceCodeDialog(prompt = dcPrompt, onDismiss = actions::onDismissDeviceCode)
    }
    if (dialogs.showRecycleBin) {
        RecycleBinSheet(
            entries = trashEntries,
            onDismiss = { actions.onOpenRecycleBin(false) },
            onRestore = actions::onRestoreTrash,
            onDeleteForever = actions::onDeleteTrashForever,
            onEmptyAll = actions::onEmptyTrash
        )
    }
    if (dialogs.showAnalyzer) {
        StorageAnalyzerSheet(
            report = dialogs.analyzerReport,
            isScanning = dialogs.isAnalyzing,
            onRescan = actions::onRescanAnalyzer,
            onDeleteFile = actions::onDeleteAnalyzerFile,
            onDismiss = { actions.onOpenAnalyzer(false) }
        )
    }
    if (dialogs.showAppsSheet) {
        InstalledAppsSheet(
            apps = dialogs.installedApps,
            isLoading = dialogs.isLoadingApps,
            onDismiss = { actions.onOpenAppsSheet(false) }
        )
    }
    if (dialogs.batchRenameTargets.isNotEmpty()) {
        BatchRenameDialog(
            items = dialogs.batchRenameTargets,
            onDismiss = actions::onDismissBatchRename,
            onApply = actions::onConfirmBatchRename
        )
    }
    val propNode = dialogs.propertiesTarget
    if (propNode != null) {
        FilePropertiesDialog(node = propNode, onDismiss = { actions.onShowProperties(null) })
    }
    if (dialogs.showSettingsDialog) {
        DesktopSettingsDialog(
            config = config,
            accounts = accounts,
            onDismiss = { actions.onRequestSettings(false) },
            onSave = {
                actions.onSaveConfig(it)
                actions.onRequestSettings(false)
            },
            onAddAccount = {
                actions.onRequestSettings(false)
                actions.onOpenAddAccount()
            },
            onEditAccount = { acc ->
                actions.onRequestSettings(false)
                actions.onEditAccount(acc)
            },
            onRemoveAccount = { acc ->
                actions.onRequestRemoveAccount(acc)
            }
        )
    }
    if (dialogs.showNewFolderDialog) {
        NameInputDialog("New Folder", "Untitled Folder", "Create", { actions.onRequestNewFolder(false) }) {
            actions.onConfirmNewFolder(it); actions.onRequestNewFolder(false)
        }
    }
    val renNode = dialogs.renameTarget
    if (renNode != null) {
        NameInputDialog("Rename \"${renNode.name}\"", renNode.name, "Rename", { actions.onRequestRename(null) }) {
            actions.onConfirmRename(renNode, it); actions.onRequestRename(null)
        }
    }
    if (dialogs.deleteTargets.isNotEmpty()) {
        val label = if (dialogs.deleteTargets.size == 1) "\"${dialogs.deleteTargets.first().name}\"" else "${dialogs.deleteTargets.size} items"
        val hasLocal = dialogs.deleteTargets.any { it.source == StorageSource.LOCAL || it.source == StorageSource.CATEGORY }
        val hasRemote = dialogs.deleteTargets.any { it.source == StorageSource.REMOTE }
        val msg = when {
            hasRemote && hasLocal -> "Local items go to ${if (config.useRecycleBin) "Recycle Bin" else "permanent delete"}. Cloud items are deleted remotely."
            hasRemote -> "Remote cloud item(s) will be deleted on the server."
            config.useRecycleBin -> "Local item(s) will be moved to Recycle Bin (restorable)."
            else -> "Local item(s) will be permanently deleted. This cannot be undone."
        }
        AlertDialog(
            onDismissRequest = { actions.onRequestDelete(emptyList()) },
            icon = { Icon(Icons.Rounded.Delete, null, tint = palette.dangerRed) },
            title = { Text("Delete $label?") },
            text = { Text(msg) },
            confirmButton = {
                Button(
                    onClick = { actions.onConfirmDelete(dialogs.deleteTargets); actions.onRequestDelete(emptyList()) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.dangerRed)
                ) { Text("Delete", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { actions.onRequestDelete(emptyList()) }) { Text("Cancel") } }
        )
    }
    val confEdit = dialogs.conflictEdit
    if (confEdit != null) {
        AlertDialog(
            onDismissRequest = { actions.onResolveConflict(confEdit, false) },
            icon = { Icon(Icons.Rounded.Warning, null, tint = palette.warningAmber) },
            title = { Text("Cloud file changed") },
            text = { Text("\"${confEdit.displayName}\" on ${confEdit.mountName} changed after you opened it. Overwrite?") },
            confirmButton = {
                Button(
                    onClick = { actions.onResolveConflict(confEdit, true) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.dangerRed)
                ) { Text("Overwrite", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { actions.onResolveConflict(confEdit, false) }) { Text("Keep Cloud") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DesktopTopBar(
    activeTab: DesktopTab,
    currentLocation: LocationRef,
    accounts: List<CloudAccount>,
    isWriteable: Boolean,
    fileSearchActive: Boolean,
    fileSearchQuery: String,
    photoSearchActive: Boolean,
    photoSearchQuery: String,
    canGoBack: Boolean,
    multiSelectActive: Boolean,
    selectedCount: Int,
    sortField: SortField,
    sortAscending: Boolean,
    onBackClick: () -> Unit,
    onFileSearchToggle: (Boolean) -> Unit,
    onFileSearchChange: (String) -> Unit,
    onHomeSearchClick: () -> Unit,
    onPhotoSearchToggle: (Boolean) -> Unit,
    onPhotoSearchChange: (String) -> Unit,
    onNewFolder: () -> Unit,
    onImportFiles: () -> Unit,
    onToggleMultiSelect: () -> Unit,
    onSelectAll: () -> Unit,
    onSortChange: (SortField) -> Unit,
    onRefresh: () -> Unit,
    onPinCurrent: () -> Unit,
    onOpenManageClouds: () -> Unit
) {
    val palette = LocalFinderPalette.current
    var menuOpen by remember { mutableStateOf(false) }

    val isSearching = (activeTab == DesktopTab.FILES && fileSearchActive) ||
        (activeTab == DesktopTab.PHOTOS && photoSearchActive)

    val title = when {
        multiSelectActive -> "$selectedCount selected"
        activeTab == DesktopTab.HOME -> "Koofr Hub"
        activeTab == DesktopTab.PHOTOS -> "Photo Hub"
        activeTab == DesktopTab.PINNED -> "Pinned Favorites"
        activeTab == DesktopTab.TOOLS -> "Tools & Sync"
        else -> currentLocation.displayTitle(LocalRepository.downloadsDir.absolutePath, accounts)
    }

    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = palette.toolbarBg,
            titleContentColor = palette.textPrimary
        ),
        navigationIcon = {
            if (multiSelectActive) {
                IconButton(onClick = onToggleMultiSelect) { Icon(Icons.Rounded.Close, "Cancel", tint = palette.textPrimary) }
            } else if (isSearching) {
                IconButton(onClick = {
                    if (activeTab == DesktopTab.FILES) onFileSearchToggle(false)
                    else onPhotoSearchToggle(false)
                }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close Search", tint = palette.textPrimary) }
            } else if (canGoBack && activeTab == DesktopTab.FILES) {
                IconButton(onClick = onBackClick) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = palette.textPrimary) }
            }
        },
        title = {
            if (isSearching && !multiSelectActive) {
                val activeQuery = if (activeTab == DesktopTab.FILES) fileSearchQuery else photoSearchQuery
                val placeholder = if (activeTab == DesktopTab.FILES) "Search files…" else "Search name, folder, date, camera, gps…"
                val onChanged = if (activeTab == DesktopTab.FILES) onFileSearchChange else onPhotoSearchChange
                Box(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(palette.searchBg)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (activeQuery.isEmpty()) Text(placeholder, fontSize = 13.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicTextField(
                        value = activeQuery,
                        onValueChange = onChanged,
                        singleLine = true,
                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(palette.accentBlue),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        actions = {
            if (multiSelectActive) {
                IconButton(onClick = onSelectAll) { Icon(Icons.Rounded.SelectAll, "Select all", tint = palette.accentBlue) }
            } else when (activeTab) {
                DesktopTab.FILES -> {
                    if (isWriteable) {
                        TextButton(onClick = onNewFolder, contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Icon(Icons.Rounded.CreateNewFolder, null, tint = palette.folderBlue, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Folder", fontSize = 12.sp, color = palette.textPrimary)
                        }
                        TextButton(onClick = onImportFiles, contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Icon(Icons.Rounded.CloudUpload, null, tint = palette.accentBlue, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (currentLocation.source == StorageSource.REMOTE) "Upload" else "Import", fontSize = 12.sp, color = palette.accentBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (fileSearchActive && fileSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onFileSearchChange("") }) { Icon(Icons.Rounded.Close, "Clear", tint = palette.textSecondary) }
                    } else if (!fileSearchActive) {
                        IconButton(onClick = { onFileSearchToggle(true) }) { Icon(Icons.Rounded.Search, "Search", tint = palette.textPrimary) }
                    }
                    IconButton(onClick = onRefresh) { Icon(Icons.Rounded.Refresh, "Refresh", tint = palette.textPrimary) }
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, "More", tint = palette.textPrimary) }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Select Multiple") },
                                leadingIcon = { Icon(Icons.Rounded.CheckBox, null, Modifier.size(18.dp)) },
                                onClick = { menuOpen = false; onToggleMultiSelect() }
                            )
                            DropdownMenuItem(
                                text = { Text("Pin This Folder") },
                                leadingIcon = { Icon(Icons.Rounded.PushPin, null, Modifier.size(18.dp)) },
                                onClick = { menuOpen = false; onPinCurrent() }
                            )
                            DropdownMenuItem(
                                text = { Text("Manage Cloud Accounts") },
                                leadingIcon = { Icon(Icons.Rounded.Cloud, null, Modifier.size(18.dp)) },
                                onClick = { menuOpen = false; onOpenManageClouds() }
                            )
                            HorizontalDivider()
                            SortField.values().forEach { field ->
                                val arrow = if (sortField == field) (if (sortAscending) " ↑" else " ↓") else ""
                                val lbl = field.name.lowercase().replaceFirstChar { it.uppercase() }
                                DropdownMenuItem(
                                    text = { Text("Sort: $lbl$arrow") },
                                    leadingIcon = { Icon(Icons.Rounded.Sort, null, Modifier.size(18.dp)) },
                                    onClick = { menuOpen = false; onSortChange(field) }
                                )
                            }
                        }
                    }
                }
                DesktopTab.PHOTOS -> {
                    if (photoSearchActive && photoSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onPhotoSearchChange("") }) { Icon(Icons.Rounded.Close, "Clear", tint = palette.textSecondary) }
                    } else if (!photoSearchActive) {
                        IconButton(onClick = { onPhotoSearchToggle(true) }) { Icon(Icons.Rounded.Search, "Search Photos", tint = palette.textPrimary) }
                    }
                }
                DesktopTab.HOME -> {
                    IconButton(onClick = onHomeSearchClick) { Icon(Icons.Rounded.Search, "Search All Files", tint = palette.textPrimary) }
                }
                else -> {}
            }
        }
    )
}

@Composable
private fun HomeHubView(
    storageTotalFree: Pair<Long, Long>,
    accounts: List<CloudAccount>,
    trashCount: Int,
    onOpenLocal: (String) -> Unit,
    onOpenCategory: (LibraryCategory) -> Unit,
    onOpenPhotos: () -> Unit,
    onOpenAccount: (CloudAccount) -> Unit,
    onEditAccount: (CloudAccount) -> Unit,
    onRemoveAccount: (CloudAccount) -> Unit,
    onAddAccount: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenPrintTool: () -> Unit
) {
    val palette = LocalFinderPalette.current
    val (total, free) = storageTotalFree
    val used = (total - free).coerceAtLeast(0L)
    val usedFrac = if (total > 0L) (used.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f

    Row(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Card(
                colors = CardDefaults.cardColors(containerColor = palette.canvasBg),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
                    .clickable { onOpenLocal(LocalRepository.homeDir.absolutePath) }
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.selectionSoftBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Computer, null, tint = palette.accentBlue, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Macintosh HD · Home", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                            Text(
                                "${Formatters.bytes(used)} / ${Formatters.bytes(total)} · ${Formatters.bytes(free)} available",
                                fontSize = 11.5.sp,
                                color = palette.textSecondary
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = palette.textSecondary)
                    }
                    LinearProgressIndicator(
                        progress = { usedFrac },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                        color = palette.accentBlue,
                        trackColor = palette.sidebarBg
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        QuickChip("Staging") { onOpenLocal(LocalRepository.stagingDir.absolutePath) }
                        QuickChip("Print-Queue") { onOpenLocal(LocalRepository.printQueueDir.absolutePath) }
                        QuickChip("Downloads") { onOpenLocal(LocalRepository.downloadsDir.absolutePath) }
                        QuickChip("Documents") { onOpenLocal(LocalRepository.documentsDir.absolutePath) }
                        QuickChip("Desktop") { onOpenLocal(LocalRepository.desktopDir.absolutePath) }
                    }
                }
            }

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Cloud & Network", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary, modifier = Modifier.weight(1f))
                    TextButton(onClick = onAddAccount, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Account", fontSize = 12.sp)
                    }
                }
                if (accounts.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = palette.toolbarBg),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
                            .clickable(onClick = onAddAccount)
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CloudQueue, null, tint = palette.accentBlue, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Connect Koofr, WebDAV, Google Drive, OneDrive, FTP or SFTP", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
                                Text("Click to add your first remote storage account", fontSize = 11.sp, color = palette.textSecondary)
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        accounts.forEach { acc ->
                            val tint = cloudAccountColor(acc.type)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = palette.canvasBg),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                                    .clickable { onOpenAccount(acc) }
                            ) {
                                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(tint.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.CloudDone, null, tint = tint, modifier = Modifier.size(21.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(acc.label, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(acc.type.label, fontSize = 11.sp, color = palette.textSecondary)
                                    }
                                    IconButton(onClick = { onEditAccount(acc) }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.Edit, "Edit", tint = palette.textSecondary, modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(onClick = { onRemoveAccount(acc) }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, "Remove", tint = palette.dangerRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Column {
                Text("Library", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)
                Spacer(Modifier.height(8.dp))
                val cats = listOf(
                    Triple("Photos", Icons.Rounded.PhotoLibrary, Color(0xFF8E24AA)) to { onOpenPhotos() },
                    Triple("Videos", Icons.Rounded.VideoFile, Color(0xFF0284C7)) to { onOpenCategory(LibraryCategory.VIDEOS) },
                    Triple("Audio", Icons.Rounded.AudioFile, Color(0xFFEC4899)) to { onOpenCategory(LibraryCategory.AUDIO) },
                    Triple("Documents", Icons.Rounded.Description, Color(0xFF2B6CB0)) to { onOpenCategory(LibraryCategory.DOCUMENTS) },
                    Triple("Archives", Icons.Rounded.FolderZip, Color(0xFF5D4037)) to { onOpenCategory(LibraryCategory.ARCHIVES) },
                    Triple("Installers", Icons.Rounded.Apps, Color(0xFF16A34A)) to { onOpenCategory(LibraryCategory.DMGS) },
                    Triple("Mac Apps", Icons.Rounded.Widgets, Color(0xFF0A66FF)) to { onOpenApps() },
                    Triple("Recent", Icons.Rounded.History, Color(0xFF6E6E73)) to { onOpenCategory(LibraryCategory.RECENT) }
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    cats.chunked(4).forEach { rowItems ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowItems.forEach { (meta, action) ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.toolbarBg)
                                        .border(0.8.dp, palette.divider, RoundedCornerShape(12.dp))
                                        .clickable(onClick = action)
                                        .padding(vertical = 14.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(meta.second, null, tint = meta.third, modifier = Modifier.size(25.dp))
                                    Spacer(Modifier.height(6.dp))
                                    Text(meta.first, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            Column {
                Text("Utilities", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    UtilTile("Analyzer", Icons.Rounded.Analytics, palette.accentBlue, Modifier.weight(1f), onOpenAnalyzer)
                    UtilTile("Bin ($trashCount)", Icons.Rounded.DeleteOutline, palette.dangerRed, Modifier.weight(1f), onOpenRecycleBin)
                    UtilTile("Print Tool", Icons.Rounded.Print, Color(0xFF00897B), Modifier.weight(1f), onOpenPrintTool)
                }
            }
        }
    }
}

@Composable
private fun QuickChip(label: String, onClick: () -> Unit) {
    val palette = LocalFinderPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.sidebarBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
    }
}

@Composable
private fun UtilTile(label: String, icon: ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalFinderPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.toolbarBg)
            .border(0.8.dp, palette.divider, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(5.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
    }
}

@Composable
private fun FinderTabStrip(
    tabs: List<BrowserTab>,
    activeTabId: String,
    accounts: List<CloudAccount>,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit
) {
    val palette = LocalFinderPalette.current
    if (tabs.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth().background(palette.sidebarBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val isSelected = tab.id == activeTabId
                    val tabLabel = tab.location.displayTitle(LocalRepository.downloadsDir.absolutePath, accounts)
                    val isRemote = tab.location.source == StorageSource.REMOTE
                    Row(
                        modifier = Modifier
                            .height(26.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (isSelected) palette.canvasBg else Color.Transparent)
                            .border(
                                width = if (isSelected) 1.dp else 0.dp,
                                color = if (isSelected) palette.divider else Color.Transparent,
                                shape = RoundedCornerShape(7.dp)
                            )
                            .clickable { onSelectTab(tab.id) }
                            .padding(start = 10.dp, end = if (tabs.size > 1) 4.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isRemote) Icons.Rounded.Cloud else Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = if (isSelected) palette.accentBlue else palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tabLabel,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) palette.textPrimary else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 170.dp)
                        )
                        if (tabs.size > 1) {
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .clickable { onCloseTab(tab.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Close Tab",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onNewTab, modifier = Modifier.size(26.dp)) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = "New Tab",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        HorizontalDivider(color = palette.divider, thickness = 0.8.dp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilesBrowserStrip(
    currentLocation: LocationRef,
    accounts: List<CloudAccount>,
    rootsByAccount: Map<String, List<RemoteRoot>>,
    breadcrumbs: List<BreadcrumbSegment>,
    typeFilter: FileTypeFilter,
    viewMode: DesktopViewMode,
    itemCount: Int,
    onNavigate: (LocationRef) -> Unit,
    onOpenAccount: (CloudAccount) -> Unit,
    onTypeFilterChange: (FileTypeFilter) -> Unit,
    onToggleViewMode: () -> Unit,
    onAddAccount: () -> Unit,
    onManageClouds: () -> Unit,
    onEditAccount: (CloudAccount) -> Unit
) {
    val palette = LocalFinderPalette.current
    Column(modifier = Modifier.fillMaxWidth().background(palette.toolbarBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                "Staging" to LocalRepository.stagingDir.absolutePath,
                "Print-Q" to LocalRepository.printQueueDir.absolutePath,
                "Downloads" to LocalRepository.downloadsDir.absolutePath,
                "Documents" to LocalRepository.documentsDir.absolutePath,
                "Desktop" to LocalRepository.desktopDir.absolutePath,
                "Home" to LocalRepository.homeDir.absolutePath
            ).forEach { (lbl, path) ->
                val sel = currentLocation.source == StorageSource.LOCAL && currentLocation.path.trimEnd('/') == path.trimEnd('/')
                FilterChip(
                    selected = sel,
                    onClick = { onNavigate(LocationRef(StorageSource.LOCAL, "", "", path)) },
                    label = { Text(lbl, fontSize = 11.5.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.selectionSoftBg,
                        selectedLabelColor = palette.accentBlue
                    ),
                    modifier = Modifier.height(30.dp)
                )
            }
            accounts.forEach { acc ->
                val sel = currentLocation.source == StorageSource.REMOTE && currentLocation.accountId == acc.id
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) palette.selectionSoftBg else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (sel) palette.accentBlue.copy(alpha = 0.55f) else palette.divider,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .combinedClickable(
                            onClick = { onOpenAccount(acc) },
                            onLongClick = { onEditAccount(acc) }
                        )
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        acc.label,
                        fontSize = 11.5.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (sel) palette.accentBlue else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
            FilterChip(
                selected = false,
                onClick = onAddAccount,
                label = { Text("+ Cloud", fontSize = 11.5.sp) },
                modifier = Modifier.height(30.dp)
            )
            if (accounts.isNotEmpty()) {
                FilterChip(
                    selected = false,
                    onClick = onManageClouds,
                    label = { Text("Manage", fontSize = 11.5.sp) },
                    modifier = Modifier.height(30.dp)
                )
            }
        }

        val activeAcc = accounts.firstOrNull { it.id == currentLocation.accountId }
        val mounts = if (activeAcc != null) rootsByAccount[activeAcc.id].orEmpty() else emptyList()
        if (currentLocation.source == StorageSource.REMOTE && activeAcc?.type == CloudAccountType.KOOFR && mounts.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                mounts.forEach { r ->
                    val sel = currentLocation.mountName.equals(r.mountName, true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) palette.accentBlue else palette.sidebarBg)
                            .clickable {
                                onNavigate(LocationRef(StorageSource.REMOTE, activeAcc.id, r.mountName, "/"))
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(r.mountName, fontSize = 11.sp, color = if (sel) Color.White else palette.textPrimary)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                breadcrumbs.forEachIndexed { idx, seg ->
                    if (idx > 0) Icon(Icons.Rounded.ChevronRight, null, tint = palette.textSecondary, modifier = Modifier.size(14.dp))
                    Text(
                        seg.label,
                        fontSize = 12.sp,
                        fontWeight = if (idx == breadcrumbs.lastIndex) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (idx == breadcrumbs.lastIndex) palette.accentBlue else palette.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onNavigate(seg.location) }
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Text("$itemCount items", fontSize = 11.sp, color = palette.textSecondary, modifier = Modifier.padding(horizontal = 6.dp))
            IconButton(onClick = onToggleViewMode, modifier = Modifier.size(32.dp)) {
                Icon(
                    if (viewMode == DesktopViewMode.LIST) Icons.Rounded.GridView else Icons.Rounded.ViewList,
                    "Toggle view",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                FileTypeFilter.ALL to "All",
                FileTypeFilter.DOCS to "Docs",
                FileTypeFilter.PDF to "PDF",
                FileTypeFilter.IMAGES to "Images",
                FileTypeFilter.VIDEOS to "Videos",
                FileTypeFilter.AUDIO to "Audio",
                FileTypeFilter.ARCHIVES to "ZIP",
                FileTypeFilter.FOLDERS to "Folders"
            ).forEach { (flt, lbl) ->
                val active = flt == typeFilter
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) palette.accentBlue else palette.sidebarBg)
                        .clickable { onTypeFilterChange(flt) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(lbl, fontSize = 11.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, color = if (active) Color.White else palette.textSecondary)
                }
            }
        }
        HorizontalDivider(color = palette.divider, thickness = 0.8.dp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListRow(
    node: FileNode,
    multiSelect: Boolean,
    selected: Boolean,
    showParentHint: Boolean,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onLongPress: () -> Unit,
    onMore: () -> Unit
) {
    val palette = LocalFinderPalette.current
    val accent = fileAccentColor(node, palette.folderBlue)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) palette.selectionSoftBg else palette.canvasBg)
            .pointerInput(node.id) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                            event.changes.forEach { it.consume() }
                            onMore()
                        }
                    }
                }
            }
            .combinedClickable(onClick = onTap, onDoubleClick = onDoubleTap, onLongClick = onLongPress)
            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (multiSelect) {
            Icon(
                if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.CheckBoxOutlineBlank,
                null,
                tint = if (selected) palette.accentBlue else palette.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
        }
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(nodeIcon(node), null, tint = accent, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(node.name, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val meta = if (showParentHint) {
                if (node.source == StorageSource.REMOTE) node.mountName.ifBlank { "Cloud" }
                else node.path.removePrefix(LocalRepository.homeDir.absolutePath)
            } else if (node.isDir) {
                val d = Formatters.date(node.lastModifiedMs)
                if (d == "—") "Folder" else "Folder · $d"
            } else "${node.kindLabel} · ${Formatters.bytes(node.sizeBytes)} · ${Formatters.date(node.lastModifiedMs)}"
            Text(meta, fontSize = 11.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!multiSelect) {
            IconButton(onClick = onMore, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.MoreVert, "Actions", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridCard(
    node: FileNode,
    multiSelect: Boolean,
    selected: Boolean,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onLongPress: () -> Unit,
    onMore: () -> Unit
) {
    val palette = LocalFinderPalette.current
    val accent = fileAccentColor(node, palette.folderBlue)
    var thumb by remember(node.id) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(node.id) {
        if ((node.source == StorageSource.LOCAL || node.source == StorageSource.CATEGORY) && node.isImage) {
            thumb = ImageLoaderCache.loadFileBitmap(File(node.path))
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = if (selected) palette.selectionSoftBg else palette.canvasBg),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(if (selected) 1.5.dp else 1.dp, if (selected) palette.accentBlue else palette.divider, RoundedCornerShape(12.dp))
            .pointerInput(node.id) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                            event.changes.forEach { it.consume() }
                            onMore()
                        }
                    }
                }
            }
            .combinedClickable(onClick = onTap, onDoubleClick = onDoubleTap, onLongClick = onLongPress)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(accent.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumb
                if (bmp != null) {
                    Image(bitmap = bmp, contentDescription = node.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(nodeIcon(node), null, tint = accent, modifier = Modifier.size(40.dp))
                }
                if (multiSelect) {
                    Icon(
                        if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.CheckBoxOutlineBlank,
                        null,
                        tint = if (selected) palette.accentBlue else Color.White,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .size(21.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.25f))
                    )
                } else {
                    IconButton(onClick = onMore, modifier = Modifier.align(Alignment.TopEnd).size(28.dp)) {
                        Icon(Icons.Rounded.MoreVert, "More", tint = if (bmp != null) Color.White else palette.textSecondary, modifier = Modifier.size(17.dp))
                    }
                }
            }
            Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(node.name, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(if (node.isDir) "Folder" else Formatters.bytes(node.sizeBytes), fontSize = 10.5.sp, color = palette.textSecondary)
            }
        }
    }
}

@Composable
private fun FinderInspectorPane(
    node: FileNode?,
    canModify: Boolean,
    hasHostedPrint: Boolean,
    useRecycleBin: Boolean,
    onOpen: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onOpenWithChooser: () -> Unit,
    onOpenMicrosoftWeb: () -> Unit,
    onOpenGeminiWeb: () -> Unit,
    onPrintEmbedded: () -> Unit,
    onReveal: () -> Unit,
    onProperties: () -> Unit,
    onPin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalFinderPalette.current
    Column(
        modifier = Modifier
            .width(300.dp)
            .fillMaxHeight()
            .background(palette.inspectorBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (node == null) {
            Spacer(Modifier.height(64.dp))
            Icon(Icons.Rounded.FolderOpen, null, tint = palette.textSecondary.copy(alpha = 0.45f), modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(10.dp))
            Text("Select an item to inspect", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            Text("Click once to preview, double-click or press Open to launch.", fontSize = 11.5.sp, color = palette.textSecondary, textAlign = TextAlign.Center)
            return@Column
        }
        var thumb by remember(node.id) { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(node.id) {
            thumb = if ((node.source == StorageSource.LOCAL || node.source == StorageSource.CATEGORY) && node.isImage) {
                ImageLoaderCache.loadFileBitmap(File(node.path))
            } else null
        }
        val accent = fileAccentColor(node, palette.folderBlue)
        val bmp = thumb
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = node.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, palette.divider, RoundedCornerShape(10.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(nodeIcon(node), null, tint = accent, modifier = Modifier.size(48.dp)) }
        }
        Spacer(Modifier.height(10.dp))
        Text(node.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Text("${node.kindLabel} · ${if (node.isDir) "Folder" else Formatters.bytes(node.sizeBytes)}", fontSize = 11.sp, color = palette.textSecondary)
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(Modifier.height(8.dp))
        InspectorInfoRow("Location", if (node.source == StorageSource.REMOTE) node.mountName else "Macintosh HD")
        InspectorInfoRow("Modified", Formatters.date(node.lastModifiedMs))
        InspectorInfoRow("Path", node.path)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onOpen, modifier = Modifier.fillMaxWidth().height(36.dp)) {
            Text(if (node.isDir) "Open Folder" else "Open", fontSize = 12.5.sp)
        }
        Spacer(Modifier.height(6.dp))
        if (node.isDir) {
            InspectorBtn("Open in New Tab", Icons.Rounded.OpenInNew, onOpenInNewTab)
        }
        if (!node.isDir) {
            InspectorBtn("Open With…", Icons.Rounded.OpenInNew, onOpenWithChooser)
            if (node.isOfficeDoc) InspectorBtn("Web App", Icons.Rounded.Public, onOpenMicrosoftWeb)
            if (node.isGeminiFriendly) InspectorBtn("Open in Gemini Web", Icons.Rounded.AutoAwesome, onOpenGeminiWeb)
            if (node.isPrintable) InspectorBtn(if (hasHostedPrint) "Print Tool" else "Print Preprocessor", Icons.Rounded.Print, onPrintEmbedded)
            InspectorBtn("Reveal in Finder", Icons.Rounded.Share, onReveal)
        } else if (node.source != StorageSource.REMOTE) {
            InspectorBtn("Reveal in Finder", Icons.Rounded.Share, onReveal)
        }
        InspectorBtn("Get Info & Checksums", Icons.Rounded.Info, onProperties)
        InspectorBtn("Pin / Unpin", Icons.Rounded.PushPin, onPin)
        if (canModify) {
            InspectorBtn("Rename", Icons.Rounded.DriveFileRenameOutline, onRename)
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onDelete,
                colors = ButtonDefaults.buttonColors(containerColor = palette.dangerRed.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth().height(34.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                Icon(Icons.Rounded.Delete, null, tint = palette.dangerRed, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (node.source == StorageSource.REMOTE || !useRecycleBin) "Delete" else "Move to Bin", color = palette.dangerRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun InspectorInfoRow(label: String, value: String) {
    val palette = LocalFinderPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = palette.textSecondary, modifier = Modifier.width(62.dp))
        Text(value, fontSize = 11.sp, color = palette.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun InspectorBtn(label: String, icon: ImageVector, onClick: () -> Unit) {
    val palette = LocalFinderPalette.current
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(33.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = palette.textPrimary, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, fontSize = 11.5.sp, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    Spacer(Modifier.height(5.dp))
}

@Composable
private fun BatchFileActionBar(
    source: StorageSource,
    selectedCount: Int,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onZip: () -> Unit,
    onRename: () -> Unit,
    onTransfer: () -> Unit,
    onReveal: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalFinderPalette.current
    val en = selectedCount > 0
    Surface(color = palette.toolbarBg, shadowElevation = 6.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BatchIconBtn(Icons.Rounded.ContentCopy, "Copy", en, palette.textPrimary, onCopy)
            BatchIconBtn(Icons.Rounded.ContentCut, "Move", en, palette.textPrimary, onCut)
            if (source == StorageSource.LOCAL || source == StorageSource.CATEGORY) {
                BatchIconBtn(Icons.Rounded.FolderZip, "ZIP", en, palette.textPrimary, onZip)
                BatchIconBtn(Icons.Rounded.DriveFileRenameOutline, "Rename", en, palette.textPrimary, onRename)
            }
            BatchIconBtn(
                if (source == StorageSource.REMOTE) Icons.Rounded.Download else Icons.Rounded.Upload,
                if (source == StorageSource.REMOTE) "Stage" else "Backup",
                en,
                palette.accentBlue,
                onTransfer
            )
            BatchIconBtn(Icons.Rounded.Share, "Finder", en, palette.textPrimary, onReveal)
            BatchIconBtn(Icons.Rounded.Delete, "Delete", en, palette.dangerRed, onDelete)
        }
    }
}

@Composable
private fun BatchIconBtn(icon: ImageVector, label: String, enabled: Boolean, tint: Color, onClick: () -> Unit) {
    val alpha = if (enabled) 1f else 0.35f
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = tint.copy(alpha = alpha), modifier = Modifier.size(20.dp))
        Text(label, fontSize = 10.5.sp, color = tint.copy(alpha = alpha), maxLines = 1)
    }
}

@Composable
private fun NodeActionDialogContent(
    node: FileNode,
    isPinned: Boolean,
    canModify: Boolean,
    hasHostedPrint: Boolean,
    useRecycleBin: Boolean,
    onClose: () -> Unit,
    onOpen: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onOpenWithChooser: () -> Unit,
    onOpenMicrosoftWeb: () -> Unit,
    onOpenGeminiWeb: () -> Unit,
    onPrintEmbedded: () -> Unit,
    onPrintHosted: () -> Unit,
    onSendToStaging: () -> Unit,
    onUploadToCloud: () -> Unit,
    onReveal: () -> Unit,
    onCompress: () -> Unit,
    onExtract: () -> Unit,
    onProperties: () -> Unit,
    onPin: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onMultiSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalFinderPalette.current
    val accent = fileAccentColor(node, palette.folderBlue)

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(nodeIcon(node), null, tint = accent, modifier = Modifier.size(24.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(node.name, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val loc = if (node.source == StorageSource.REMOTE) node.mountName else "Macintosh HD"
                Text("$loc · ${node.kindLabel} · ${if (node.isDir) "Folder" else Formatters.bytes(node.sizeBytes)}", fontSize = 11.sp, color = palette.textSecondary)
            }
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close", tint = palette.textSecondary) }
        }
        HorizontalDivider(color = palette.divider)
        SheetRow(Icons.Rounded.FolderOpen, if (node.isDir) "Open Folder" else "Open", palette.accentBlue, onOpen)
        if (node.isDir) {
            SheetRow(Icons.Rounded.OpenInNew, "Open in New Tab", palette.accentBlue, onOpenInNewTab)
        }
        if (!node.isDir) {
            SheetRow(Icons.Rounded.OpenInNew, "Open With… (Choose App)", palette.textPrimary, onOpenWithChooser)
            if (node.isOfficeDoc) {
                SheetRow(
                    Icons.Rounded.Public,
                    if (node.source == StorageSource.REMOTE) "Open in Web App" else "Upload & Open Web App",
                    Color(0xFF0078D4),
                    onOpenMicrosoftWeb
                )
            }
            if (node.isGeminiFriendly) {
                SheetRow(Icons.Rounded.AutoAwesome, "Stage & Open in Gemini Web", palette.accentBlue, onOpenGeminiWeb)
            }
            if (node.isPrintable) {
                SheetRow(Icons.Rounded.Print, "Open in Print Preprocessor", palette.accentBlue, onPrintEmbedded)
                if (hasHostedPrint) SheetRow(Icons.Rounded.Launch, "Stage & Open Hosted Print URL", palette.accentBlue, onPrintHosted)
            }
            if (node.isZipArchive && node.source != StorageSource.REMOTE) {
                SheetRow(Icons.Rounded.Unarchive, "Extract ZIP Here", Color(0xFF5D4037), onExtract)
            }
            HorizontalDivider(color = palette.divider, modifier = Modifier.padding(vertical = 4.dp))
            if (node.source == StorageSource.REMOTE) {
                SheetRow(Icons.Rounded.Download, "Download to Staging", palette.accentBlue, onSendToStaging)
            } else {
                SheetRow(Icons.Rounded.Upload, "Upload to Default Cloud", palette.accentBlue, onUploadToCloud)
                SheetRow(Icons.Rounded.FolderZip, "Compress to ZIP", Color(0xFF5D4037), onCompress)
            }
            SheetRow(Icons.Rounded.Share, "Reveal in Finder", palette.textPrimary, onReveal)
        } else if (node.source != StorageSource.REMOTE) {
            SheetRow(Icons.Rounded.Upload, "Upload Folder to Default Cloud", palette.accentBlue, onUploadToCloud)
            SheetRow(Icons.Rounded.Share, "Reveal in Finder", palette.textPrimary, onReveal)
            SheetRow(Icons.Rounded.FolderZip, "Compress Folder to ZIP", Color(0xFF5D4037), onCompress)
        }
        HorizontalDivider(color = palette.divider, modifier = Modifier.padding(vertical = 4.dp))
        SheetRow(Icons.Rounded.Info, "Get Info & Checksums", palette.textPrimary, onProperties)
        SheetRow(Icons.Rounded.PushPin, if (isPinned) "Unpin from Favorites" else "Pin to Favorites", if (isPinned) palette.accentBlue else palette.textPrimary, onPin)
        SheetRow(Icons.Rounded.CheckBox, "Select Multiple Items", palette.textPrimary, onMultiSelect)
        if (canModify) {
            SheetRow(Icons.Rounded.ContentCopy, "Copy", palette.textPrimary, onCopy)
            SheetRow(Icons.Rounded.ContentCut, "Move (Cut)", palette.textPrimary, onCut)
            SheetRow(Icons.Rounded.DriveFileRenameOutline, "Rename", palette.textPrimary, onRename)
            HorizontalDivider(color = palette.divider, modifier = Modifier.padding(vertical = 4.dp))
            val delLabel = if (node.source == StorageSource.REMOTE || !useRecycleBin) "Delete Permanently" else "Move to Recycle Bin"
            SheetRow(Icons.Rounded.Delete, delLabel, palette.dangerRed, onDelete)
        }
    }
}

@Composable
private fun SheetRow(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = if (tint == LocalFinderPalette.current.dangerRed) tint else LocalFinderPalette.current.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PinnedListView(
    pinnedItems: List<PinnedItem>,
    onOpenPinned: (PinnedItem) -> Unit,
    onMovePin: (PinnedItem, Int) -> Unit,
    onUnpin: (PinnedItem) -> Unit
) {
    val palette = LocalFinderPalette.current
    if (pinnedItems.isEmpty()) {
        EmptyStateBlock(Icons.Rounded.PushPin, "No pinned favorites yet", "Right-click any folder or file to pin it here.", null) {}
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(pinnedItems, key = { it.id }) { pin ->
            val idx = pinnedItems.indexOf(pin)
            Card(
                colors = CardDefaults.cardColors(containerColor = palette.canvasBg),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                    .clickable { onOpenPinned(pin) }
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (pin.isDir) Icons.Rounded.Folder else Icons.Rounded.Description, null, tint = palette.folderBlue, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(pin.label, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${if (pin.source == StorageSource.REMOTE) pin.mountName.ifBlank { "Cloud" } else "Local"} · ${pin.path}", fontSize = 11.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (idx > 0) IconButton(onClick = { onMovePin(pin, -1) }, modifier = Modifier.size(30.dp)) { Icon(Icons.Rounded.ArrowUpward, "Up", tint = palette.textSecondary, modifier = Modifier.size(17.dp)) }
                    if (idx < pinnedItems.lastIndex) IconButton(onClick = { onMovePin(pin, 1) }, modifier = Modifier.size(30.dp)) { Icon(Icons.Rounded.ArrowDownward, "Down", tint = palette.textSecondary, modifier = Modifier.size(17.dp)) }
                    IconButton(onClick = { onUnpin(pin) }, modifier = Modifier.size(30.dp)) { Icon(Icons.Rounded.DeleteOutline, "Unpin", tint = palette.dangerRed, modifier = Modifier.size(17.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ToolsDashboardView(
    config: HubConfig,
    accounts: List<CloudAccount>,
    dirtyEdits: List<PendingEdit>,
    trashCount: Int,
    onOpenPrintEmbedded: () -> Unit,
    onOpenPrintHosted: () -> Unit,
    onLaunchGemini: () -> Unit,
    onOpenStaging: () -> Unit,
    onOpenPrintQueue: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenApps: () -> Unit,
    onManageClouds: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onSyncPendingEdit: (PendingEdit) -> Unit,
    onDismissPendingEdit: (PendingEdit) -> Unit
) {
    val palette = LocalFinderPalette.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (dirtyEdits.isNotEmpty()) {
            item { Text("Pending Cloud Sync (${dirtyEdits.size})", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.accentBlue) }
            items(dirtyEdits, key = { "${it.accountId}|${it.remotePath}|${it.remoteId}" }) { edit ->
                Card(colors = CardDefaults.cardColors(containerColor = palette.selectionSoftBg), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(edit.displayName, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        Text("Destination: ${edit.mountName}${edit.remotePath}", fontSize = 11.sp, color = palette.textSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onSyncPendingEdit(edit) }, modifier = Modifier.height(32.dp)) { Text("Push Changes", fontSize = 11.5.sp) }
                            OutlinedButton(onClick = { onDismissPendingEdit(edit) }, modifier = Modifier.height(32.dp)) { Text("Discard", fontSize = 11.5.sp) }
                        }
                    }
                }
            }
        }
        item {
            ToolRowCard(
                if (palette.isDark) "Switch to Light Theme" else "Switch to Dark Theme",
                "Current mode: ${config.themeMode.label}",
                if (palette.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                palette.accentBlue,
                onToggleTheme
            )
        }
        item { ToolRowCard("Print Preprocessor", "Convert & format PDF/DOCX/PPTX/XLSX/images for macOS printing", Icons.Rounded.Print, palette.accentBlue, onOpenPrintEmbedded) }
        if (config.printPortalUrl.isNotBlank()) {
            item { ToolRowCard("Hosted Print URL", config.printPortalUrl, Icons.Rounded.OpenInBrowser, palette.accentBlue, onOpenPrintHosted) }
        }
        item { ToolRowCard("Gemini Web", "Launch Google Gemini in your default browser", Icons.Rounded.AutoAwesome, palette.accentBlue, onLaunchGemini) }
        item { ToolRowCard("Storage Analyzer & Duplicates", "Category sizes, top 50 largest & SHA-256 duplicates", Icons.Rounded.Analytics, Color(0xFF00897B), onOpenAnalyzer) }
        item { ToolRowCard("Recycle Bin ($trashCount)", "Restore or permanently delete local files", Icons.Rounded.DeleteOutline, palette.dangerRed, onOpenRecycleBin) }
        item { ToolRowCard("Mac Applications", "Browse, launch, or reveal installed .app bundles", Icons.Rounded.Apps, palette.successGreen, onOpenApps) }
        item { ToolRowCard("Downloads / Staging", "Local staging & Gemini attachments folder", Icons.Rounded.Folder, palette.folderBlue, onOpenStaging) }
        item { ToolRowCard("Downloads / Print-Queue", "Exported print-ready PDFs", Icons.Rounded.PictureAsPdf, Color(0xFFE53935), onOpenPrintQueue) }
        item { ToolRowCard("Manage Cloud Accounts", "${accounts.size} connected — add, reconnect, edit or remove clouds", Icons.Rounded.Cloud, palette.accentBlue, onManageClouds) }
        item { ToolRowCard("Settings", "Theme (Light/Dark/System), Colour scheme, Recycle Bin, Hidden files", Icons.Rounded.Settings, palette.textSecondary, onOpenSettings) }
    }
}

@Composable
private fun ToolRowCard(title: String, subtitle: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    val palette = LocalFinderPalette.current
    Card(
        colors = CardDefaults.cardColors(containerColor = palette.canvasBg),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = tint, modifier = Modifier.size(21.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                Text(subtitle, fontSize = 11.sp, color = palette.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = palette.textSecondary)
        }
    }
}

@Composable
private fun EmptyStateBlock(icon: ImageVector, title: String, subtitle: String, actionLabel: String?, onAction: () -> Unit) {
    val palette = LocalFinderPalette.current
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = palette.textSecondary.copy(alpha = 0.45f), modifier = Modifier.size(54.dp))
        Spacer(Modifier.height(10.dp))
        Text(title, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(5.dp))
        Text(subtitle, fontSize = 12.5.sp, color = palette.textSecondary, textAlign = TextAlign.Center)
        if (actionLabel != null) {
            Spacer(Modifier.height(14.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun NameInputDialog(title: String, initialValue: String, confirmLabel: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { Button(onClick = { onConfirm(text.trim()) }, enabled = text.isNotBlank()) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun nodeIcon(node: FileNode): ImageVector {
    return when {
        node.isDir -> Icons.Rounded.Folder
        node.isPdf -> Icons.Rounded.PictureAsPdf
        node.extension in setOf("xls", "xlsx", "csv", "ods") -> Icons.Rounded.TableChart
        node.extension in setOf("ppt", "pptx", "odp") -> Icons.Rounded.Slideshow
        node.extension in setOf("doc", "docx", "rtf", "odt", "txt", "md") -> Icons.Rounded.Description
        node.isImage -> Icons.Rounded.Image
        node.isVideo -> Icons.Rounded.VideoFile
        node.isAudio -> Icons.Rounded.AudioFile
        node.isAnyArchive -> Icons.Rounded.FolderZip
        node.isInstaller -> Icons.Rounded.Apps
        else -> Icons.Rounded.InsertDriveFile
    }
}
