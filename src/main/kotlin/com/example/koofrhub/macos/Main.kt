package com.example.koofrhub.macos

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private class CloudSearchException(message: String, val accountId: String?) : Exception(message)

class DesktopHubController {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val secretStore = SecretStore()

    var config by mutableStateOf(HubConfig())
    val accounts = mutableStateListOf<CloudAccount>()
    val rootsByAccount = mutableStateMapOf<String, List<RemoteRoot>>()
    private val clientCache = mutableMapOf<String, RemoteStorageClient>()

    var activeTab by mutableStateOf(DesktopTab.HOME)
    val browserTabs = mutableStateListOf<BrowserTab>()
    var activeBrowserTabId by mutableStateOf("")
    var currentLocation by mutableStateOf(LocationRef(StorageSource.LOCAL, "", "", LocalRepository.stagingDir.absolutePath))
    var rawItems by mutableStateOf<List<FileNode>>(emptyList())
    var searchActive by mutableStateOf(false)
    var searchQuery by mutableStateOf("")
    var searchScope by mutableStateOf(SearchScope.FOLDER)
    var isSearchingGlobal by mutableStateOf(false)
    var globalSearchResults by mutableStateOf<List<FileNode>>(emptyList())
    private var searchJob: Job? = null
    var photoSearchActive by mutableStateOf(false)
    var photoSearchQuery by mutableStateOf("")
    var inspectorNode by mutableStateOf<FileNode?>(null)
    var typeFilter by mutableStateOf(FileTypeFilter.ALL)
    var isBusy by mutableStateOf(false)
    var statusText by mutableStateOf("")
    var statusIsError by mutableStateOf(false)
    var statusAccountId by mutableStateOf<String?>(null)
    var showStatusDetailDialog by mutableStateOf(false)
    var storageTotalFree by mutableStateOf(0L to 0L)

    val backStack = mutableStateListOf<LocationRef>()
    val pinnedItems = mutableStateListOf<PinnedItem>()
    val pendingEdits = mutableStateListOf<PendingEdit>()
    val dirtyEdits = mutableStateListOf<PendingEdit>()
    val trashEntries = mutableStateListOf<TrashEntry>()
    var clipboard by mutableStateOf<ClipboardState?>(null)

    var multiSelectActive by mutableStateOf(false)
    val selectedIds = mutableStateListOf<String>()

    // Photo Hub state
    val devicePhotos = mutableStateListOf<PhotoItem>()
    val customPhotoFolders = mutableStateListOf<String>()
    var isScanningGeo by mutableStateOf(false)
    var geoScanProgress by mutableStateOf("")
    private var geoScanJob: Job? = null
    private var didAutoGeoScan by mutableStateOf(false)
    val favoritePhotoKeys = mutableStateListOf<String>()
    var isLoadingDevicePhotos by mutableStateOf(false)
    var selectedPhotoCloudAccountId by mutableStateOf("")
    var cloudPhotoMountName by mutableStateOf("")
    var cloudPhotoPath by mutableStateOf("/")
    val cloudPhotoFolders = mutableStateListOf<FileNode>()
    val cloudPhotos = mutableStateListOf<PhotoItem>()
    var isLoadingCloudPhotos by mutableStateOf(false)

    // Dialog / modal state
    var actionSheetNode by mutableStateOf<FileNode?>(null)
    var showSettingsDialog by mutableStateOf(false)
    var showNewFolderDialog by mutableStateOf(false)
    var renameTarget by mutableStateOf<FileNode?>(null)
    var deleteTargets by mutableStateOf<List<FileNode>>(emptyList())
    var conflictEdit by mutableStateOf<PendingEdit?>(null)
    var showAccountEditor by mutableStateOf(false)
    var accountEditorTarget by mutableStateOf<CloudAccount?>(null)
    var showManageCloudsSheet by mutableStateOf(false)
    var deleteAccountTarget by mutableStateOf<CloudAccount?>(null)
    var deviceCodePrompt by mutableStateOf<DeviceCodePrompt?>(null)
    var showRecycleBin by mutableStateOf(false)
    var showAnalyzer by mutableStateOf(false)
    var analyzerReport by mutableStateOf<StorageAnalysisReport?>(null)
    var isAnalyzing by mutableStateOf(false)
    var showAppsSheet by mutableStateOf(false)
    val installedApps = mutableStateListOf<MacAppInfo>()
    var isLoadingApps by mutableStateOf(false)
    var batchRenameTargets by mutableStateOf<List<FileNode>>(emptyList())
    var propertiesTarget by mutableStateOf<FileNode?>(null)

    val actions: HubActions = object : HubActions {
        override fun onTabChange(tab: DesktopTab) = switchTab(tab)
        override fun onToggleLightDark() = toggleLightDarkTheme()
        override fun onOpenCategory(category: LibraryCategory) = openCategory(category)
        override fun onOpenAccountRoot(account: CloudAccount) = openAccountRoot(account)
        override fun onNavigate(location: LocationRef) = navigateTo(location, pushHistory = true)
        override fun onNewBrowserTab(location: LocationRef?) = openNewBrowserTab(location)
        override fun onSelectBrowserTab(tabId: String) = selectBrowserTab(tabId)
        override fun onCloseBrowserTab(tabId: String) = closeBrowserTab(tabId)
        override fun onOpenInNewTab(node: FileNode) = openInNewTab(node)
        override fun onNextBrowserTab() = cycleBrowserTab(1)
        override fun onPrevBrowserTab() = cycleBrowserTab(-1)
        override fun onGoBack() = goBack()
        override fun onRefresh() = loadLocation(currentLocation, pushHistory = false)
        override fun onSearchToggle(active: Boolean) {
            if (active) searchActive = true else closeFileSearch()
        }
        override fun onSearchChange(query: String) {
            searchQuery = query
            if (searchScope != SearchScope.FOLDER) triggerGlobalSearch(query)
        }
        override fun onSearchScopeChange(scope: SearchScope) = changeSearchScope(scope)
        override fun onQuickGlobalSearchFromHome() = startGlobalSearchFromHome()
        override fun onPhotoSearchToggle(active: Boolean) {
            photoSearchActive = active
            if (!active) photoSearchQuery = ""
        }
        override fun onPhotoSearchChange(query: String) {
            photoSearchQuery = query
        }
        override fun onTypeFilterChange(filter: FileTypeFilter) {
            typeFilter = filter
        }
        override fun onToggleViewMode() {
            val next = if (config.viewMode == DesktopViewMode.LIST) DesktopViewMode.GRID else DesktopViewMode.LIST
            updateConfig(config.copy(viewMode = next))
        }
        override fun onSortChange(field: SortField) {
            val nextAsc = if (config.sortField == field) !config.sortAscending else true
            updateConfig(config.copy(sortField = field, sortAscending = nextAsc))
        }
        override fun onItemTap(node: FileNode) {
            if (multiSelectActive) toggleSelection(node.id)
            else if (node.isDir) navigateTo(node.targetFolderLocation(), pushHistory = true)
            else openFileDirectly(node)
        }
        override fun onItemSelectInspector(node: FileNode?) {
            inspectorNode = node
        }
        override fun onItemMore(node: FileNode) {
            if (multiSelectActive) toggleSelection(node.id) else actionSheetNode = node
        }
        override fun onDismissActionSheet() {
            actionSheetNode = null
        }
        override fun onToggleMultiSelect(enable: Boolean) {
            multiSelectActive = enable
            selectedIds.clear()
        }
        override fun onSelectAllToggle() {
            val visible = currentFilteredItems()
            if (selectedIds.size == visible.size) {
                selectedIds.clear()
            } else {
                selectedIds.clear()
                selectedIds.addAll(visible.map { it.id })
            }
        }
        override fun onBatchCopy() {
            val nodes = activeSearchOrFolderItems().filter { it.id in selectedIds }
            if (nodes.isNotEmpty()) {
                clipboard = ClipboardState(ClipboardOp.COPY, nodes)
                setStatus("Copied ${nodes.size} item(s).")
            }
            exitMultiSelect()
        }
        override fun onBatchCut() {
            val nodes = activeSearchOrFolderItems().filter { it.id in selectedIds }
            if (nodes.isNotEmpty()) {
                clipboard = ClipboardState(ClipboardOp.CUT, nodes)
                setStatus("Ready to move ${nodes.size} item(s).")
            }
            exitMultiSelect()
        }
        override fun onBatchDelete() {
            val nodes = activeSearchOrFolderItems().filter { it.id in selectedIds }
            if (nodes.isNotEmpty()) deleteTargets = nodes
        }
        override fun onBatchReveal() {
            val first = activeSearchOrFolderItems().firstOrNull { it.id in selectedIds }
            if (first != null) revealNode(first)
            exitMultiSelect()
        }
        override fun onBatchTransfer() {
            val nodes = activeSearchOrFolderItems().filter { it.id in selectedIds && !it.isDir }
            if (nodes.isNotEmpty()) batchTransferShortcut(nodes)
            exitMultiSelect()
        }
        override fun onBatchCompressZip() {
            val nodes = activeSearchOrFolderItems().filter { it.id in selectedIds }
            if (nodes.isNotEmpty()) compressNodesToZip(nodes)
            exitMultiSelect()
        }
        override fun onBatchRename() {
            val nodes = activeSearchOrFolderItems().filter {
                it.id in selectedIds && (it.source == StorageSource.LOCAL || it.source == StorageSource.CATEGORY)
            }
            if (nodes.isNotEmpty()) batchRenameTargets = nodes
            else setStatus("Batch rename is available for local files.")
        }
        override fun onTriggerImportFiles() = importPickedFiles()
        override fun onRequestNewFolder(open: Boolean) {
            showNewFolderDialog = open
        }
        override fun onConfirmNewFolder(name: String) = createFolder(name)
        override fun onRequestRename(node: FileNode?) {
            renameTarget = node
        }
        override fun onConfirmRename(node: FileNode, newName: String) = renameNode(node, newName)
        override fun onRequestDelete(nodes: List<FileNode>) {
            deleteTargets = nodes
        }
        override fun onConfirmDelete(nodes: List<FileNode>) = deleteNodes(nodes)
        override fun onCopyNode(node: FileNode) {
            clipboard = ClipboardState(ClipboardOp.COPY, listOf(node))
            setStatus("Copied \"${node.name}\"")
        }
        override fun onCutNode(node: FileNode) {
            clipboard = ClipboardState(ClipboardOp.CUT, listOf(node))
            setStatus("Ready to move \"${node.name}\"")
        }
        override fun onPasteHere() = pasteClipboardHere()
        override fun onClearClipboard() {
            clipboard = null
            clearStatus()
        }
        override fun onCompressNode(node: FileNode) = compressNodesToZip(listOf(node))
        override fun onExtractZipNode(node: FileNode) = extractZipNode(node)
        override fun onShowProperties(node: FileNode?) {
            propertiesTarget = node
        }
        override fun onPinNode(node: FileNode) = togglePinForNode(node)
        override fun onPinCurrentFolder() = pinCurrentLocation()
        override fun onOpenPinned(pin: PinnedItem) {
            if (pin.isDir) navigateTo(pin.toLocationRef(), pushHistory = true)
            else openFileDirectly(pin.toFileNode())
        }
        override fun onUnpin(pin: PinnedItem) = unpin(pin)
        override fun onMovePin(pin: PinnedItem, delta: Int) = movePin(pin, delta)
        override fun onOpenDefault(node: FileNode) = openFileDirectly(node)
        override fun onOpenWithChooser(node: FileNode) = openWithChooser(node)
        override fun onOpenWithMicrosoftWeb(node: FileNode) = openWithMicrosoftWeb(node)
        override fun onOpenWithGeminiWeb(node: FileNode) = openWithGemini(node)
        override fun onLaunchGeminiWeb() {
            ActionRouter.openInBrowser(ActionRouter.GEMINI_WEB_URL)
        }
        override fun onOpenWithPrintEmbedded(node: FileNode?) = openWithPrintTool(node, forceHosted = false)
        override fun onOpenWithPrintHosted(node: FileNode?) = openWithPrintTool(node, forceHosted = true)
        override fun onSendToStaging(node: FileNode) = sendToLocalStaging(node)
        override fun onUploadToDefaultCloud(node: FileNode) = uploadToDefaultCloud(node)
        override fun onRevealNode(node: FileNode) = revealNode(node)
        override fun onRequestSettings(open: Boolean) {
            showSettingsDialog = open
        }
        override fun onSaveConfig(updated: HubConfig) {
            val hiddenChanged = updated.showHiddenFiles != config.showHiddenFiles
            updateConfig(updated)
            if (hiddenChanged && currentLocation.source == StorageSource.LOCAL) {
                loadLocation(currentLocation, pushHistory = false)
            }
        }
        override fun onOpenAddAccount() {
            accountEditorTarget = null
            showAccountEditor = true
        }
        override fun onEditAccount(account: CloudAccount) {
            accountEditorTarget = account
            showAccountEditor = true
        }
        override fun onDismissAccountEditor() {
            showAccountEditor = false
        }
        override fun onSaveAccount(account: CloudAccount) = saveCloudAccount(account)
        override fun onRequestRemoveAccount(account: CloudAccount) {
            deleteAccountTarget = account
        }
        override fun onDismissRemoveAccount() {
            deleteAccountTarget = null
        }
        override fun onConfirmRemoveAccount(account: CloudAccount) = deleteCloudAccount(account)
        override fun onOpenManageClouds(open: Boolean) {
            showManageCloudsSheet = open
        }
        override fun onReconnectAccount(account: CloudAccount) = reconnectCloudAccount(account)
        override fun onDismissStatus() = clearStatus()
        override fun onShowStatusDetail(show: Boolean) {
            showStatusDetailDialog = show
        }
        override fun onStartGooglePkce(account: CloudAccount) = startGooglePkceFlow(account)
        override fun onStartOneDriveDeviceCode(account: CloudAccount) = startOneDriveDeviceCodeFlow(account)
        override fun onDismissDeviceCode() {
            deviceCodePrompt = null
        }
        override fun onSyncPendingEdit(edit: PendingEdit, force: Boolean) = pushPendingEdit(edit, force)
        override fun onDismissPendingEdit(edit: PendingEdit) = dismissPendingEdit(edit)
        override fun onResolveConflict(edit: PendingEdit, overwrite: Boolean) {
            conflictEdit = null
            if (overwrite) pushPendingEdit(edit, force = true) else dismissPendingEdit(edit)
        }
        override fun onOpenRecycleBin(open: Boolean) {
            showRecycleBin = open
        }
        override fun onRestoreTrash(entry: TrashEntry) = restoreTrashEntry(entry)
        override fun onDeleteTrashForever(entry: TrashEntry) = deleteTrashForever(entry)
        override fun onEmptyTrash() = emptyRecycleBin()
        override fun onOpenAnalyzer(open: Boolean) {
            showAnalyzer = open
            if (open && analyzerReport == null) runStorageAnalyzer()
        }
        override fun onRescanAnalyzer() = runStorageAnalyzer()
        override fun onDeleteAnalyzerFile(node: FileNode) {
            deleteNodes(listOf(node))
            analyzerReport = null
            runStorageAnalyzer()
        }
        override fun onOpenAppsSheet(open: Boolean) {
            showAppsSheet = open
            if (open && installedApps.isEmpty()) loadMacApplications()
        }
        override fun onDismissBatchRename() {
            batchRenameTargets = emptyList()
        }
        override fun onConfirmBatchRename(prefix: String, suffix: String, findText: String, replaceText: String, addNumber: Boolean) {
            applyBatchRename(prefix, suffix, findText, replaceText, addNumber)
        }
        override fun onAddPhotoFolder() = addCustomPhotoFolder()
        override fun onRefreshDevicePhotos() = loadDevicePhotos(triggerGeoAfter = true)
        override fun onRescanGeo() = scanPhotoGeoMetadata(forceRescan = true)
        override fun onMapLayerChange(style: MapLayerStyle) {
            updateConfig(config.copy(mapLayerStyle = style))
        }
        override fun onPhotoGridColumnsChange(cols: Int) {
            updateConfig(config.copy(photoGridColumns = cols))
        }
        override fun onToggleFavoritePhoto(item: PhotoItem) = togglePhotoFavorite(item)
        override fun onSelectPhotoCloudAccount(account: CloudAccount) = selectPhotoCloudAccount(account)
        override fun onOpenPhotoCloudFolder(node: FileNode) = openPhotoCloudFolder(node)
        override fun onPhotoCloudFolderUp() = photoCloudUp()
        override fun onRefreshPhotoCloud() = loadCloudPhotosForCurrent()
        override fun onRevealPhotos(items: List<PhotoItem>) = revealPhotos(items)
        override fun onUploadPhotosToCloud(items: List<PhotoItem>) = uploadPhotosToDefaultCloud(items)
        override fun onZipPhotos(items: List<PhotoItem>) = zipPhotos(items)
        override fun onDeletePhotos(items: List<PhotoItem>) = deletePhotos(items)
        override fun onOpenPhotoInPrint(item: PhotoItem) = openPhotoInPrint(item)
        override fun onOpenPhotoInGemini(item: PhotoItem) = openPhotoInGemini(item)
        override fun onOpenPhotoExternal(item: PhotoItem) = openPhotoExternal(item)
        override fun onFavoritePhotoBatch(items: List<PhotoItem>) = batchFavoritePhotos(items)
    }

    fun initialize() {
        LocalRepository.ensureDefaultFolders()
        config = secretStore.loadConfig()
        accounts.clear()
        accounts.addAll(secretStore.loadAccounts())
        pinnedItems.clear()
        pinnedItems.addAll(secretStore.loadPinnedItems(LocalRepository.defaultPins()))
        pendingEdits.clear()
        pendingEdits.addAll(secretStore.loadPendingEdits())
        trashEntries.clear()
        trashEntries.addAll(secretStore.loadTrash())
        favoritePhotoKeys.clear()
        favoritePhotoKeys.addAll(secretStore.loadFavoritePhotos())
        customPhotoFolders.clear()
        customPhotoFolders.addAll(secretStore.loadCustomPhotoFolders())
        refreshDirtyEdits()
        storageTotalFree = LocalRepository.storageSpace()

        ensureInitialTab()
        loadLocation(currentLocation, pushHistory = false)
        loadDevicePhotos(triggerGeoAfter = true)
        if (accounts.isNotEmpty()) {
            discoverAllAccountsRoots()
        }
    }

    fun currentFilteredItems(): List<FileNode> {
        val isGlobalSearch = searchActive && searchScope != SearchScope.FOLDER
        return if (isGlobalSearch) {
            applyFilterAndSort(globalSearchResults, "", typeFilter, config.sortField, config.sortAscending)
        } else {
            applyFilterAndSort(rawItems, searchQuery, typeFilter, config.sortField, config.sortAscending)
        }
    }

    fun buildHubUiState(): HubUiState {
        val tabsSnapshot = browserTabs.map { tab ->
            if (tab.id == activeBrowserTabId) {
                tab.copy(
                    location = currentLocation,
                    backStack = backStack.toList(),
                    rawItems = rawItems,
                    searchActive = searchActive,
                    searchQuery = searchQuery,
                    searchScope = searchScope,
                    globalSearchResults = globalSearchResults,
                    typeFilter = typeFilter,
                    inspectorNode = inspectorNode
                )
            } else tab
        }
        return HubUiState(
        config = config,
        activeTab = activeTab,
        browserTabs = tabsSnapshot,
        activeBrowserTabId = activeBrowserTabId,
        currentLocation = currentLocation,
        items = currentFilteredItems(),
        breadcrumbs = buildBreadcrumbs(currentLocation),
        searchQuery = searchQuery,
        searchActive = searchActive,
        searchScope = searchScope,
        isSearchingGlobal = isSearchingGlobal,
        photoSearchQuery = photoSearchQuery,
        photoSearchActive = photoSearchActive,
        typeFilter = typeFilter,
        isBusy = isBusy,
        statusText = statusText,
        statusIsError = statusIsError,
        statusAccountId = statusAccountId,
        canGoBack = backStack.isNotEmpty(),
        multiSelectActive = multiSelectActive,
        selectedIds = selectedIds.toSet(),
        inspectorNode = inspectorNode,
        accounts = accounts.toList(),
        rootsByAccount = rootsByAccount.toMap(),
        pinnedItems = pinnedItems.toList(),
        clipboard = clipboard,
        dirtyEdits = dirtyEdits.toList(),
        trashEntries = trashEntries.toList(),
        storageTotalFree = storageTotalFree
        )
    }

    fun buildPhotoHubUiState(): PhotoHubUiState = PhotoHubUiState(
        devicePhotos = devicePhotos.toList(),
        cloudPhotos = cloudPhotos.toList(),
        selectedPhotoCloudAccountId = selectedPhotoCloudAccountId,
        cloudPhotoPath = cloudPhotoPath,
        cloudPhotoFolders = cloudPhotoFolders.toList(),
        favoritePhotoKeys = favoritePhotoKeys.toSet(),
        isLoadingDevicePhotos = isLoadingDevicePhotos,
        isLoadingCloudPhotos = isLoadingCloudPhotos,
        isScanningGeo = isScanningGeo,
        geoScanProgress = geoScanProgress
    )

    fun buildHubDialogsState(): HubDialogsState = HubDialogsState(
        actionSheetNode = actionSheetNode,
        showSettingsDialog = showSettingsDialog,
        showNewFolderDialog = showNewFolderDialog,
        renameTarget = renameTarget,
        deleteTargets = deleteTargets,
        conflictEdit = conflictEdit,
        accountEditorTarget = accountEditorTarget,
        showAccountEditor = showAccountEditor,
        showManageCloudsSheet = showManageCloudsSheet,
        deleteAccountTarget = deleteAccountTarget,
        showStatusDetailDialog = showStatusDetailDialog,
        deviceCodePrompt = deviceCodePrompt,
        showRecycleBin = showRecycleBin,
        showAnalyzer = showAnalyzer,
        analyzerReport = analyzerReport,
        isAnalyzing = isAnalyzing,
        showAppsSheet = showAppsSheet,
        installedApps = installedApps.toList(),
        isLoadingApps = isLoadingApps,
        batchRenameTargets = batchRenameTargets,
        propertiesTarget = propertiesTarget
    )

    private fun toggleLightDarkTheme() {
        val next = if (config.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
        updateConfig(config.copy(themeMode = next))
    }

    private fun activeSearchOrFolderItems(): List<FileNode> =
        if (searchActive && searchScope != SearchScope.FOLDER) globalSearchResults else rawItems

    private fun closeFileSearch() {
        searchJob?.cancel()
        searchActive = false
        searchQuery = ""
        searchScope = SearchScope.FOLDER
        isSearchingGlobal = false
        globalSearchResults = emptyList()
    }

    private fun startGlobalSearchFromHome() {
        activeTab = DesktopTab.FILES
        searchActive = true
        searchScope = SearchScope.DEVICE
        globalSearchResults = emptyList()
        inspectorNode = null
    }

    private fun changeSearchScope(nextScope: SearchScope) {
        searchScope = nextScope
        if (nextScope == SearchScope.FOLDER) {
            searchJob?.cancel()
            isSearchingGlobal = false
            globalSearchResults = emptyList()
        } else {
            triggerGlobalSearch(searchQuery)
        }
    }

    private fun triggerGlobalSearch(query: String) {
        searchJob?.cancel()
        val q = query.trim()
        if (q.isEmpty()) {
            isSearchingGlobal = false
            globalSearchResults = emptyList()
            return
        }
        val activeScope = searchScope
        searchJob = scope.launch {
            delay(320L)
            isSearchingGlobal = true
            clearStatus()
            runCatching {
                when (activeScope) {
                    SearchScope.DEVICE -> withContext(Dispatchers.IO) {
                        LocalRepository.searchFiles(q, showHidden = config.showHiddenFiles)
                    }
                    SearchScope.CLOUD -> searchAllClouds(q)
                    SearchScope.FOLDER -> rawItems
                }
            }.onSuccess { results ->
                globalSearchResults = results
                if (results.isEmpty()) {
                    setStatus("No matches for \"$q\" in ${activeScope.label}.")
                }
            }.onFailure { err ->
                val accId = (err as? CloudSearchException)?.accountId
                setStatus(err.message ?: "Search error.", isError = true, accountId = accId)
                globalSearchResults = emptyList()
            }
            isSearchingGlobal = false
        }
    }

    private suspend fun searchAllClouds(query: String): List<FileNode> {
        if (accounts.isEmpty()) error("No cloud accounts connected yet.")
        val merged = mutableListOf<FileNode>()
        var lastErrorMsg: String? = null
        var lastErrorAccId: String? = null
        val targetAccounts = if (currentLocation.source == StorageSource.REMOTE && currentLocation.accountId.isNotBlank()) {
            val active = accounts.firstOrNull { it.id == currentLocation.accountId }
            listOfNotNull(active) + accounts.filter { it.id != currentLocation.accountId }
        } else {
            accounts.toList()
        }
        for (acc in targetAccounts) {
            val c = clientFor(acc.id) ?: continue
            when (acc.type) {
                CloudAccountType.KOOFR -> {
                    val mounts = if (currentLocation.source == StorageSource.REMOTE &&
                        currentLocation.accountId == acc.id &&
                        currentLocation.mountName.isNotBlank()
                    ) {
                        listOf(currentLocation.mountName)
                    } else {
                        val discovered = rootsByAccount[acc.id] ?: runCatching { c.discoverRoots() }.getOrDefault(emptyList())
                        discovered.map { it.mountName }.ifEmpty { listOf("Koofr") }
                    }
                    for (m in mounts.take(4)) {
                        runCatching { c.search(m, "/", query) }
                            .onSuccess { merged.addAll(it) }
                            .onFailure {
                                lastErrorMsg = it.message ?: "Cloud search failed."
                                lastErrorAccId = acc.id
                            }
                    }
                }
                CloudAccountType.GOOGLE_DRIVE, CloudAccountType.ONEDRIVE -> {
                    runCatching { c.search(acc.label, "root", query) }
                        .onSuccess { merged.addAll(it) }
                        .onFailure {
                            lastErrorMsg = it.message ?: "Cloud search failed."
                            lastErrorAccId = acc.id
                        }
                }
                else -> {
                    runCatching { c.search(acc.label, acc.rootPath.ifBlank { "/" }, query) }
                        .onSuccess { merged.addAll(it) }
                        .onFailure {
                            lastErrorMsg = it.message ?: "Cloud search failed."
                            lastErrorAccId = acc.id
                        }
                }
            }
            if (merged.size >= 150) break
        }
        if (merged.isEmpty() && lastErrorMsg != null) {
            throw CloudSearchException(lastErrorMsg!!, lastErrorAccId)
        }
        return merged.distinctBy { it.id }.take(150)
    }

    private fun clientFor(accountId: String): RemoteStorageClient? {
        val acc = accounts.firstOrNull { it.id == accountId } ?: return null
        val cached = clientCache[accountId]
        if (cached != null && cached.account == acc) return cached
        val created = RemoteClientFactory.create(acc) { updated ->
            scope.launch {
                val idx = accounts.indexOfFirst { it.id == updated.id }
                if (idx >= 0) {
                    accounts[idx] = updated
                    secretStore.saveAccounts(accounts)
                }
            }
        }
        clientCache[accountId] = created
        return created
    }

    private fun setStatus(msg: String, isError: Boolean = false, accountId: String? = null) {
        statusText = msg
        statusIsError = isError
        statusAccountId = accountId
    }

    private fun clearStatus() {
        statusText = ""
        statusIsError = false
        statusAccountId = null
        showStatusDetailDialog = false
    }

    private fun reconnectCloudAccount(acc: CloudAccount) {
        clearStatus()
        when (acc.type) {
            CloudAccountType.GOOGLE_DRIVE -> {
                if (acc.clientId.isNotBlank()) startGooglePkceFlow(acc)
                else {
                    accountEditorTarget = acc
                    showAccountEditor = true
                }
            }
            CloudAccountType.ONEDRIVE -> {
                if (acc.clientId.isNotBlank()) startOneDriveDeviceCodeFlow(acc)
                else {
                    accountEditorTarget = acc
                    showAccountEditor = true
                }
            }
            else -> {
                accountEditorTarget = acc
                showAccountEditor = true
            }
        }
    }

    private fun updateConfig(updated: HubConfig) {
        config = updated
        secretStore.saveConfig(updated)
    }

    private fun saveCloudAccount(acc: CloudAccount) {
        val idx = accounts.indexOfFirst { it.id == acc.id }
        if (idx >= 0) accounts[idx] = acc else accounts.add(acc)
        clientCache.remove(acc.id)
        if (config.defaultUploadAccountId.isBlank()) {
            updateConfig(config.copy(defaultUploadAccountId = acc.id))
        }
        showAccountEditor = false
        secretStore.saveAccounts(accounts)
        scope.launch { discoverRootsFor(acc) }
        setStatus("Saved \"${acc.label}\"")
    }

    private fun deleteCloudAccount(acc: CloudAccount) {
        accounts.removeAll { it.id == acc.id }
        clientCache.remove(acc.id)
        rootsByAccount.remove(acc.id)
        deleteAccountTarget = null
        if (accountEditorTarget?.id == acc.id) {
            showAccountEditor = false
            accountEditorTarget = null
        }

        val removedPins = pinnedItems.removeAll { it.source == StorageSource.REMOTE && it.accountId == acc.id }
        val staleEdits = pendingEdits.filter { it.accountId == acc.id }
        if (staleEdits.isNotEmpty()) {
            staleEdits.forEach { runCatching { File(it.localFilePath).delete() } }
            pendingEdits.removeAll { it.accountId == acc.id }
            dirtyEdits.removeAll { it.accountId == acc.id }
        }

        backStack.removeAll { it.source == StorageSource.REMOTE && it.accountId == acc.id }
        val fallbackLocal = LocationRef(StorageSource.LOCAL, "", "", LocalRepository.stagingDir.absolutePath)
        for (i in browserTabs.indices) {
            val t = browserTabs[i]
            val cleanStack = t.backStack.filterNot { it.source == StorageSource.REMOTE && it.accountId == acc.id }
            val cleanLoc = if (t.location.source == StorageSource.REMOTE && t.location.accountId == acc.id) fallbackLocal else t.location
            if (cleanLoc != t.location || cleanStack.size != t.backStack.size) {
                browserTabs[i] = t.copy(
                    location = cleanLoc,
                    backStack = cleanStack,
                    rawItems = if (cleanLoc != t.location) emptyList() else t.rawItems
                )
            }
        }
        if (inspectorNode?.source == StorageSource.REMOTE && inspectorNode?.accountId == acc.id) inspectorNode = null
        if (actionSheetNode?.source == StorageSource.REMOTE && actionSheetNode?.accountId == acc.id) actionSheetNode = null
        if (searchActive && searchScope == SearchScope.CLOUD) {
            globalSearchResults = globalSearchResults.filterNot { it.source == StorageSource.REMOTE && it.accountId == acc.id }
        }

        if (selectedPhotoCloudAccountId == acc.id) {
            cloudPhotoFolders.clear()
            cloudPhotos.clear()
            val nextMediaAcc = accounts.firstOrNull {
                it.type in setOf(
                    CloudAccountType.KOOFR, CloudAccountType.WEBDAV,
                    CloudAccountType.GOOGLE_DRIVE, CloudAccountType.ONEDRIVE
                )
            }
            if (nextMediaAcc != null) {
                selectedPhotoCloudAccountId = nextMediaAcc.id
                cloudPhotoMountName = rootsByAccount[nextMediaAcc.id]?.firstOrNull()?.mountName.orEmpty()
                cloudPhotoPath = when (nextMediaAcc.type) {
                    CloudAccountType.KOOFR -> if (cloudPhotoMountName.isBlank()) "__mounts__" else "/"
                    CloudAccountType.GOOGLE_DRIVE, CloudAccountType.ONEDRIVE -> "root"
                    else -> nextMediaAcc.rootPath.ifBlank { "/" }
                }
            } else {
                selectedPhotoCloudAccountId = ""
                cloudPhotoMountName = ""
                cloudPhotoPath = "/"
            }
        }

        secretStore.saveAccounts(accounts)
        if (removedPins) secretStore.savePinnedItems(pinnedItems)
        if (staleEdits.isNotEmpty()) secretStore.savePendingEdits(pendingEdits)
        if (config.defaultUploadAccountId == acc.id) {
            updateConfig(config.copy(defaultUploadAccountId = accounts.firstOrNull()?.id.orEmpty()))
        }

        if (currentLocation.source == StorageSource.REMOTE && currentLocation.accountId == acc.id) {
            val fallback = LocationRef(StorageSource.LOCAL, "", "", LocalRepository.stagingDir.absolutePath)
            loadLocation(fallback, pushHistory = false)
        }
        if (statusAccountId == acc.id) clearStatus()
        setStatus("Removed \"${acc.label}\"")
    }

    private fun discoverAllAccountsRoots() {
        accounts.forEach { acc ->
            scope.launch { discoverRootsFor(acc) }
        }
    }

    private suspend fun discoverRootsFor(acc: CloudAccount) {
        val c = clientFor(acc.id) ?: return
        runCatching { c.discoverRoots() }.onSuccess { roots ->
            rootsByAccount[acc.id] = roots
            if (selectedPhotoCloudAccountId.isBlank() && acc.type in setOf(
                    CloudAccountType.KOOFR, CloudAccountType.WEBDAV,
                    CloudAccountType.GOOGLE_DRIVE, CloudAccountType.ONEDRIVE
                )
            ) {
                selectedPhotoCloudAccountId = acc.id
                cloudPhotoMountName = roots.firstOrNull()?.mountName.orEmpty()
                cloudPhotoPath = roots.firstOrNull()?.rootPathOrId ?: "/"
            }
        }
    }

    private fun startGooglePkceFlow(acc: CloudAccount) {
        showAccountEditor = false
        scope.launch {
            isBusy = true
            setStatus("Waiting for Google Drive sign-in in browser…")
            runCatching {
                OAuthHelper.authorizeGoogleDrivePkce(acc.clientId, acc.clientSecret) { url ->
                    ActionRouter.openInBrowser(url)
                }
            }.onSuccess { res ->
                val updated = acc.copy(
                    secret = res.accessToken,
                    refreshToken = res.refreshToken.ifBlank { acc.refreshToken },
                    tokenExpiryMs = System.currentTimeMillis() + res.expiresInSec * 1000L
                )
                saveCloudAccount(updated)
                setStatus("Google Drive connected (${updated.label}).")
            }.onFailure { err ->
                setStatus(err.message ?: "Google sign-in failed.", isError = true, accountId = acc.id)
            }
            isBusy = false
        }
    }

    private fun startOneDriveDeviceCodeFlow(acc: CloudAccount) {
        showAccountEditor = false
        scope.launch {
            setStatus("Requesting Microsoft device code…")
            runCatching {
                OAuthHelper.startOneDriveDeviceCode(acc.clientId, acc.tenant)
            }.onSuccess { (userCode, verifyUri, deviceMeta) ->
                val (deviceCode, interval, expires) = deviceMeta
                deviceCodePrompt = DeviceCodePrompt(acc.label, userCode, verifyUri, "Waiting for approval…")
                runCatching {
                    OAuthHelper.pollOneDriveDeviceToken(acc.clientId, acc.tenant, deviceCode, interval, expires)
                }.onSuccess { res ->
                    deviceCodePrompt = null
                    val updated = acc.copy(
                        secret = res.accessToken,
                        refreshToken = res.refreshToken.ifBlank { acc.refreshToken },
                        tokenExpiryMs = System.currentTimeMillis() + res.expiresInSec * 1000L
                    )
                    saveCloudAccount(updated)
                    setStatus("OneDrive connected (${updated.label}).")
                }.onFailure { err ->
                    deviceCodePrompt = null
                    setStatus(err.message ?: "OneDrive auth failed.", isError = true, accountId = acc.id)
                }
            }.onFailure { err ->
                setStatus(err.message ?: "OneDrive device code error.", isError = true, accountId = acc.id)
            }
        }
    }

    private fun switchTab(tab: DesktopTab) {
        exitMultiSelect()
        if (tab != DesktopTab.FILES && searchActive) closeFileSearch()
        if (tab != DesktopTab.PHOTOS && photoSearchActive) {
            photoSearchActive = false
            photoSearchQuery = ""
        }
        activeTab = tab
        if (tab == DesktopTab.PHOTOS) {
            if (devicePhotos.isEmpty()) {
                loadDevicePhotos(triggerGeoAfter = true)
            } else if (!didAutoGeoScan) {
                scanPhotoGeoMetadata(forceRescan = false)
            }
            if (selectedPhotoCloudAccountId.isNotBlank() && cloudPhotos.isEmpty() && cloudPhotoFolders.isEmpty()) {
                loadCloudPhotosForCurrent()
            }
        }
    }

    private fun openCategory(cat: LibraryCategory) {
        activeTab = DesktopTab.FILES
        closeFileSearch()
        inspectorNode = null
        typeFilter = FileTypeFilter.ALL
        loadLocation(LocationRef(StorageSource.CATEGORY, "", "", "", cat), pushHistory = true)
    }

    private fun openAccountRoot(acc: CloudAccount) {
        val loc = when (acc.type) {
            CloudAccountType.KOOFR -> LocationRef(StorageSource.REMOTE, acc.id, "", "__mounts__")
            CloudAccountType.GOOGLE_DRIVE, CloudAccountType.ONEDRIVE -> LocationRef(StorageSource.REMOTE, acc.id, acc.label, "root")
            else -> LocationRef(StorageSource.REMOTE, acc.id, acc.label, acc.rootPath.ifBlank { "/" })
        }
        navigateTo(loc, pushHistory = true)
    }

    private fun navigateTo(target: LocationRef, pushHistory: Boolean) {
        exitMultiSelect()
        if (pushHistory && target.key != currentLocation.key && activeTab == DesktopTab.FILES) {
            backStack.add(currentLocation)
        }
        activeTab = DesktopTab.FILES
        closeFileSearch()
        inspectorNode = null
        typeFilter = FileTypeFilter.ALL
        loadLocation(target, pushHistory = false)
    }

    private fun ensureInitialTab() {
        if (browserTabs.isEmpty()) {
            val initial = BrowserTab(location = currentLocation)
            browserTabs.add(initial)
            activeBrowserTabId = initial.id
        }
    }

    private fun syncCurrentStateToActiveTab() {
        val idx = browserTabs.indexOfFirst { it.id == activeBrowserTabId }
        if (idx >= 0) {
            browserTabs[idx] = browserTabs[idx].copy(
                location = currentLocation,
                backStack = backStack.toList(),
                rawItems = rawItems,
                searchActive = searchActive,
                searchQuery = searchQuery,
                searchScope = searchScope,
                globalSearchResults = globalSearchResults,
                typeFilter = typeFilter,
                inspectorNode = inspectorNode
            )
        }
    }

    private fun applyTabState(tab: BrowserTab) {
        exitMultiSelect()
        searchJob?.cancel()
        isSearchingGlobal = false
        currentLocation = tab.location
        backStack.clear()
        backStack.addAll(tab.backStack)
        rawItems = tab.rawItems
        searchActive = tab.searchActive
        searchQuery = tab.searchQuery
        searchScope = tab.searchScope
        globalSearchResults = tab.globalSearchResults
        typeFilter = tab.typeFilter
        inspectorNode = tab.inspectorNode
    }

    private fun openNewBrowserTab(location: LocationRef? = null) {
        ensureInitialTab()
        syncCurrentStateToActiveTab()
        val targetLoc = location ?: currentLocation
        val newTab = BrowserTab(location = targetLoc)
        browserTabs.add(newTab)
        activeBrowserTabId = newTab.id
        activeTab = DesktopTab.FILES
        applyTabState(newTab)
        loadLocation(targetLoc, pushHistory = false)
    }

    private fun selectBrowserTab(tabId: String) {
        val target = browserTabs.firstOrNull { it.id == tabId } ?: return
        if (tabId == activeBrowserTabId) {
            activeTab = DesktopTab.FILES
            return
        }
        syncCurrentStateToActiveTab()
        activeBrowserTabId = target.id
        activeTab = DesktopTab.FILES
        applyTabState(target)
        if (target.rawItems.isEmpty()) {
            loadLocation(target.location, pushHistory = false, clearStatusFirst = false)
        }
    }

    private fun closeBrowserTab(tabId: String) {
        if (browserTabs.size <= 1) return
        val idx = browserTabs.indexOfFirst { it.id == tabId }
        if (idx < 0) return
        val closingActive = tabId == activeBrowserTabId
        if (!closingActive) syncCurrentStateToActiveTab()
        browserTabs.removeAt(idx)
        if (closingActive) {
            val nextTab = browserTabs[idx.coerceAtMost(browserTabs.lastIndex)]
            activeBrowserTabId = nextTab.id
            applyTabState(nextTab)
        }
    }

    private fun openInNewTab(node: FileNode) {
        if (!node.isDir) return
        openNewBrowserTab(node.targetFolderLocation())
    }

    private fun cycleBrowserTab(delta: Int) {
        if (browserTabs.size <= 1) return
        val idx = browserTabs.indexOfFirst { it.id == activeBrowserTabId }.coerceAtLeast(0)
        val nextIdx = (idx + delta + browserTabs.size) % browserTabs.size
        selectBrowserTab(browserTabs[nextIdx].id)
    }

    private fun loadLocation(target: LocationRef, pushHistory: Boolean, clearStatusFirst: Boolean = true) {
        ensureInitialTab()
        if (pushHistory && target.key != currentLocation.key) backStack.add(currentLocation)
        val targetTabId = activeBrowserTabId
        scope.launch {
            isBusy = true
            if (clearStatusFirst) clearStatus()
            runCatching {
                when (target.source) {
                    StorageSource.LOCAL -> withContext(Dispatchers.IO) {
                        LocalRepository.list(target.path, showHidden = config.showHiddenFiles)
                    }
                    StorageSource.CATEGORY -> withContext(Dispatchers.IO) {
                        LocalRepository.scanCategory(target.category ?: LibraryCategory.RECENT)
                    }
                    StorageSource.REMOTE -> {
                        val c = clientFor(target.accountId) ?: error("Account not found.")
                        c.list(target.mountName, target.path)
                    }
                }
            }.onSuccess { list ->
                if (targetTabId == activeBrowserTabId) {
                    currentLocation = target
                    rawItems = list
                    inspectorNode = null
                    syncCurrentStateToActiveTab()
                } else {
                    val idx = browserTabs.indexOfFirst { it.id == targetTabId }
                    if (idx >= 0) {
                        browserTabs[idx] = browserTabs[idx].copy(
                            location = target,
                            rawItems = list,
                            inspectorNode = null
                        )
                    }
                }
                if (target.source == StorageSource.REMOTE && target.path == "__mounts__") {
                    val acc = accounts.firstOrNull { it.id == target.accountId }
                    if (acc != null) {
                        rootsByAccount[acc.id] = list.map {
                            RemoteRoot(acc.id, it.mountName, "/", "", Formatters.cloudKindFrom(it.mountName), it.mountName.equals("Koofr", true))
                        }
                    }
                }
            }.onFailure { err ->
                val accId = if (target.source == StorageSource.REMOTE) target.accountId else null
                setStatus(err.message ?: "Failed to load folder.", isError = true, accountId = accId)
                if (target.source == StorageSource.LOCAL && targetTabId == activeBrowserTabId) {
                    currentLocation = target
                    rawItems = emptyList()
                    syncCurrentStateToActiveTab()
                }
            }
            isBusy = false
        }
    }

    private fun goBack() {
        if (backStack.isEmpty()) return
        val prev = backStack.removeAt(backStack.lastIndex)
        activeTab = DesktopTab.FILES
        loadLocation(prev, pushHistory = false)
    }

    private fun toggleSelection(id: String) {
        if (id in selectedIds) selectedIds.remove(id) else selectedIds.add(id)
    }

    private fun exitMultiSelect() {
        multiSelectActive = false
        selectedIds.clear()
    }

    private fun refreshDirtyEdits() {
        dirtyEdits.clear()
        pendingEdits.filter { ActionRouter.hasLocalChanges(it) }.forEach { dirtyEdits.add(it) }
    }

    private fun defaultCloudAccount(): CloudAccount? =
        accounts.firstOrNull { it.id == config.defaultUploadAccountId } ?: accounts.firstOrNull()

    private fun openFileDirectly(node: FileNode) {
        if (node.source == StorageSource.LOCAL || node.source == StorageSource.CATEGORY) {
            ActionRouter.openWithDefaultApp(File(node.path))
            return
        }
        val cache = ActionRouter.editCacheFile(node.accountId, node.mountName, node.remoteId.ifBlank { node.path })
        materializeLocalCopy(node, cache) { file ->
            val edit = PendingEdit(
                accountId = node.accountId,
                mountName = node.mountName,
                remotePath = node.path,
                remoteId = node.remoteId,
                localFilePath = file.absolutePath,
                baselineModifiedMs = file.lastModified(),
                baselineSize = file.length(),
                remoteETag = node.eTag,
                mimeType = node.mimeType.ifBlank { ActionRouter.mimeTypeFor(file) }
            )
            pendingEdits.removeAll { it.accountId == edit.accountId && it.remotePath == edit.remotePath && it.remoteId == edit.remoteId }
            pendingEdits.add(edit)
            secretStore.savePendingEdits(pendingEdits)
            ActionRouter.openWithDefaultApp(file)
        }
    }

    private fun openWithChooser(node: FileNode) {
        if (node.source == StorageSource.LOCAL || node.source == StorageSource.CATEGORY) {
            ActionRouter.openWithChooser(File(node.path))
            return
        }
        val cache = ActionRouter.shareCacheFile(node.name)
        materializeLocalCopy(node, cache) { ActionRouter.openWithChooser(it) }
    }

    private fun materializeLocalCopy(node: FileNode, dest: File, onReady: (File) -> Unit) {
        if (node.source == StorageSource.LOCAL || node.source == StorageSource.CATEGORY) {
            onReady(File(node.path))
            return
        }
        val c = clientFor(node.accountId) ?: run {
            setStatus("Account not configured.", isError = true, accountId = node.accountId.ifBlank { null })
            return
        }
        scope.launch {
            isBusy = true
            setStatus("Downloading ${node.name}…")
            runCatching { c.downloadTo(node.mountName, node, dest) }
                .onSuccess {
                    clearStatus()
                    onReady(it)
                }
                .onFailure { setStatus(it.message ?: "Download failed.", isError = true, accountId = node.accountId) }
            isBusy = false
        }
    }

    private fun openWithMicrosoftWeb(node: FileNode) {
        if (node.source == StorageSource.REMOTE) {
            val c = clientFor(node.accountId) ?: return
            scope.launch {
                val url = runCatching { c.getWebUrl(node.mountName, node) }.getOrNull()
                if (!url.isNullOrBlank()) ActionRouter.openInBrowser(url)
                else setStatus("No web link available for this file.")
            }
            return
        }
        val koofrAcc = accounts.firstOrNull { it.type == CloudAccountType.KOOFR } ?: defaultCloudAccount()
        if (koofrAcc == null) {
            setStatus("Add a Koofr or OneDrive account first.")
            showAccountEditor = true
            return
        }
        val c = clientFor(koofrAcc.id) ?: return
        scope.launch {
            isBusy = true
            val mount = if (koofrAcc.type == CloudAccountType.KOOFR) {
                rootsByAccount[koofrAcc.id]?.firstOrNull()?.mountName ?: "Koofr"
            } else koofrAcc.label
            val folder = if (koofrAcc.usesItemIds) "root" else "/Office-Web/"
            setStatus("Uploading to $mount…")
            runCatching {
                if (!koofrAcc.usesItemIds) runCatching { c.createFolder(mount, "/", "Office-Web") }
                c.uploadFrom(File(node.path), mount, folder, node.name)
                val dummyNode = FileNode("tmp", StorageSource.REMOTE, koofrAcc.id, mount, "/Office-Web/${node.name}", "", node.name, false)
                c.getWebUrl(mount, dummyNode)
            }.onSuccess { url ->
                if (!url.isNullOrBlank()) ActionRouter.openInBrowser(url)
                else setStatus("Uploaded to $mount.")
            }.onFailure { setStatus(it.message ?: "Upload failed.", isError = true, accountId = koofrAcc.id) }
            isBusy = false
        }
    }

    private fun openWithGemini(node: FileNode) {
        val dest = File(LocalRepository.stagingDir, node.name)
        materializeLocalCopy(node, dest) { file ->
            if (file.parentFile?.absolutePath != LocalRepository.stagingDir.absolutePath) {
                runCatching { LocalRepository.copyInto(file, LocalRepository.stagingDir) }
            }
            ActionRouter.revealInFinder(File(LocalRepository.stagingDir, file.name))
            setStatus("Staged in ~/Downloads/Staging/${file.name} — attach in Gemini Web.")
            ActionRouter.openInBrowser(ActionRouter.GEMINI_WEB_URL)
        }
    }

    private fun openWithPrintTool(node: FileNode?, forceHosted: Boolean) {
        if (node == null || node.isDir) {
            if (forceHosted && config.printPortalUrl.isNotBlank()) ActionRouter.openInBrowser(config.printPortalUrl)
            else ActionRouter.openPrintToolEmbedded(null)
            return
        }
        val dest = File(LocalRepository.printQueueDir, node.name)
        materializeLocalCopy(node, dest) { file ->
            if (forceHosted && config.printPortalUrl.isNotBlank()) {
                if (file.parentFile?.absolutePath != LocalRepository.printQueueDir.absolutePath) {
                    runCatching { LocalRepository.copyInto(file, LocalRepository.printQueueDir) }
                }
                ActionRouter.openInBrowser(config.printPortalUrl)
            } else {
                ActionRouter.openPrintToolEmbedded(file)
            }
        }
    }

    private fun sendToLocalStaging(node: FileNode) {
        materializeLocalCopy(node, File(LocalRepository.stagingDir, node.name)) {
            setStatus("Saved to ~/Downloads/Staging/${node.name}")
        }
    }

    private fun uploadToDefaultCloud(node: FileNode) {
        val acc = defaultCloudAccount() ?: run {
            setStatus("Add a cloud account first.")
            accountEditorTarget = null
            showAccountEditor = true
            return
        }
        val c = clientFor(acc.id) ?: return
        val mount = if (acc.type == CloudAccountType.KOOFR) {
            rootsByAccount[acc.id]?.firstOrNull()?.mountName ?: "Koofr"
        } else acc.label
        val targetFolder = if (acc.usesItemIds) "root" else acc.rootPath.ifBlank { "/" }
        scope.launch {
            isBusy = true
            setStatus("Uploading ${node.name} to ${acc.label}…")
            runCatching {
                c.uploadEntry(File(node.path), mount, targetFolder, node.name) { msg ->
                    withContext(Dispatchers.Main) { setStatus(msg) }
                }
            }
                .onSuccess { setStatus("Uploaded to ${acc.label}.") }
                .onFailure { setStatus(it.message ?: "Upload failed.", isError = true, accountId = acc.id) }
            isBusy = false
        }
    }

    private fun batchTransferShortcut(nodes: List<FileNode>) {
        scope.launch {
            isBusy = true
            var ok = 0
            val defaultAcc = defaultCloudAccount()
            for (n in nodes) {
                val res = runCatching {
                    if (n.source == StorageSource.REMOTE) {
                        val c = clientFor(n.accountId) ?: error("No client")
                        c.downloadEntry(n.mountName, n, File(LocalRepository.stagingDir, n.name)) { msg ->
                            withContext(Dispatchers.Main) { setStatus(msg) }
                        }
                    } else {
                        val acc = defaultAcc ?: error("Add a cloud account first.")
                        val c = clientFor(acc.id) ?: error("No client")
                        val mount = if (acc.type == CloudAccountType.KOOFR) rootsByAccount[acc.id]?.firstOrNull()?.mountName ?: "Koofr" else acc.label
                        val target = if (acc.usesItemIds) "root" else acc.rootPath.ifBlank { "/" }
                        c.uploadEntry(File(n.path), mount, target, n.name) { msg ->
                            withContext(Dispatchers.Main) { setStatus(msg) }
                        }
                    }
                }
                if (res.isSuccess) ok++
            }
            setStatus(if (nodes.first().source == StorageSource.REMOTE) "Saved $ok/${nodes.size} to Staging." else "Uploaded $ok/${nodes.size} to cloud.", isError = ok < nodes.size)
            exitMultiSelect()
            isBusy = false
        }
    }

    private fun compressNodesToZip(nodes: List<FileNode>) {
        val localFiles = nodes.filter { it.source != StorageSource.REMOTE }.map { File(it.path) }
        if (localFiles.isEmpty()) {
            setStatus("Download cloud items to Staging before compressing.")
            return
        }
        val parentDir = localFiles.first().parentFile ?: LocalRepository.downloadsDir
        val zipName = if (localFiles.size == 1) "${localFiles.first().nameWithoutExtension}.zip" else "archive_${System.currentTimeMillis() / 1000}.zip"
        val destZip = File(parentDir, zipName)
        scope.launch {
            isBusy = true
            setStatus("Compressing to $zipName…")
            runCatching { withContext(Dispatchers.IO) { LocalRepository.compressToZip(localFiles, destZip) } }
                .onSuccess {
                    setStatus("Created $zipName")
                    exitMultiSelect()
                    loadLocation(currentLocation, pushHistory = false, clearStatusFirst = false)
                }
                .onFailure { setStatus("ZIP failed: ${it.message}", isError = true) }
            isBusy = false
        }
    }

    private fun extractZipNode(node: FileNode) {
        if (node.source == StorageSource.REMOTE) return
        val zipFile = File(node.path)
        val outDir = File(zipFile.parentFile, zipFile.nameWithoutExtension)
        scope.launch {
            isBusy = true
            setStatus("Extracting ${node.name}…")
            runCatching { withContext(Dispatchers.IO) { LocalRepository.extractZip(zipFile, outDir) } }
                .onSuccess { count ->
                    setStatus("Extracted $count files to ${outDir.name}/")
                    loadLocation(currentLocation, pushHistory = false, clearStatusFirst = false)
                }
                .onFailure { setStatus("Extract failed: ${it.message}", isError = true) }
            isBusy = false
        }
    }

    private fun applyBatchRename(prefix: String, suffix: String, findText: String, replaceText: String, addNumber: Boolean) {
        val targets = batchRenameTargets
        batchRenameTargets = emptyList()
        scope.launch {
            val count = withContext(Dispatchers.IO) {
                LocalRepository.batchRename(targets, prefix, suffix, findText, replaceText, addNumber)
            }
            setStatus("Renamed $count item(s).")
            exitMultiSelect()
            loadLocation(currentLocation, pushHistory = false, clearStatusFirst = false)
        }
    }

    private fun createFolder(name: String) {
        if (currentLocation.isKoofrVirtualRoot || currentLocation.source == StorageSource.CATEGORY) return
        scope.launch {
            isBusy = true
            runCatching {
                when (currentLocation.source) {
                    StorageSource.LOCAL -> withContext(Dispatchers.IO) { LocalRepository.createFolder(currentLocation.path, name) }
                    StorageSource.REMOTE -> {
                        val c = clientFor(currentLocation.accountId) ?: error("Account missing.")
                        c.createFolder(currentLocation.mountName, currentLocation.path, name)
                    }
                    StorageSource.CATEGORY -> error("Cannot create folder in category view.")
                }
            }.onSuccess {
                setStatus("Created \"$name\"")
                loadLocation(currentLocation, pushHistory = false, clearStatusFirst = false)
            }.onFailure { setStatus(it.message ?: "Create folder failed.", isError = true, accountId = if (currentLocation.source == StorageSource.REMOTE) currentLocation.accountId else null) }
            isBusy = false
        }
    }

    private fun renameNode(node: FileNode, newName: String) {
        if (newName == node.name) return
        scope.launch {
            isBusy = true
            runCatching {
                when (node.source) {
                    StorageSource.LOCAL, StorageSource.CATEGORY -> withContext(Dispatchers.IO) { LocalRepository.rename(node.path, newName) }
                    StorageSource.REMOTE -> {
                        val c = clientFor(node.accountId) ?: error("Account missing.")
                        val parent = node.path.trimEnd('/').substringBeforeLast('/', "/")
                        c.renameOrMove(node.mountName, node, parent, newName)
                    }
                }
            }.onSuccess {
                setStatus("Renamed to \"$newName\"")
                loadLocation(currentLocation, pushHistory = false, clearStatusFirst = false)
            }.onFailure { setStatus(it.message ?: "Rename failed.", isError = true, accountId = if (node.source == StorageSource.REMOTE) node.accountId else null) }
            isBusy = false
        }
    }

    private fun deleteNodes(nodes: List<FileNode>) {
        scope.launch {
            isBusy = true
            var ok = 0
            var lastErr = ""
            val newTrash = mutableListOf<TrashEntry>()
            for (node in nodes) {
                val res = runCatching {
                    when (node.source) {
                        StorageSource.LOCAL, StorageSource.CATEGORY -> withContext(Dispatchers.IO) {
                            if (config.useRecycleBin) newTrash.add(LocalRepository.moveToRecycleBin(node.path))
                            else LocalRepository.deleteRecursively(node.path)
                        }
                        StorageSource.REMOTE -> {
                            val c = clientFor(node.accountId) ?: error("Account missing.")
                            c.delete(node.mountName, node)
                        }
                    }
                }
                if (res.isSuccess) ok++ else lastErr = res.exceptionOrNull()?.message.orEmpty()
            }
            if (newTrash.isNotEmpty()) {
                trashEntries.addAll(0, newTrash)
                secretStore.saveTrash(trashEntries)
            }
            val deletedIds = nodes.map { it.id }.toSet()
            if (inspectorNode?.id in deletedIds) inspectorNode = null
            if (searchActive && searchScope != SearchScope.FOLDER) {
                globalSearchResults = globalSearchResults.filterNot { it.id in deletedIds }
            }
            exitMultiSelect()
            storageTotalFree = LocalRepository.storageSpace()
            val delAccId = if (ok < nodes.size) nodes.firstOrNull { it.source == StorageSource.REMOTE }?.accountId else null
            setStatus(
                if (ok == nodes.size) {
                    if (newTrash.isNotEmpty()) "Moved $ok item(s) to Recycle Bin." else "Deleted $ok item(s)."
                } else "Processed $ok/${nodes.size}. $lastErr",
                isError = ok < nodes.size,
                accountId = delAccId
            )
            loadLocation(currentLocation, pushHistory = false, clearStatusFirst = false)
            isBusy = false
        }
    }

    private fun restoreTrashEntry(entry: TrashEntry) {
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { LocalRepository.restoreFromRecycleBin(entry) } }
                .onSuccess { restored ->
                    trashEntries.removeAll { it.trashId == entry.trashId }
                    secretStore.saveTrash(trashEntries)
                    setStatus("Restored ${restored.name}")
                    if (currentLocation.source == StorageSource.LOCAL) loadLocation(currentLocation, pushHistory = false)
                }
                .onFailure { setStatus("Restore failed: ${it.message}", isError = true) }
        }
    }

    private fun deleteTrashForever(entry: TrashEntry) {
        scope.launch {
            withContext(Dispatchers.IO) { LocalRepository.deleteTrashItem(entry) }
            trashEntries.removeAll { it.trashId == entry.trashId }
            secretStore.saveTrash(trashEntries)
            storageTotalFree = LocalRepository.storageSpace()
        }
    }

    private fun emptyRecycleBin() {
        val copy = trashEntries.toList()
        scope.launch {
            withContext(Dispatchers.IO) { copy.forEach { LocalRepository.deleteTrashItem(it) } }
            trashEntries.clear()
            secretStore.saveTrash(trashEntries)
            storageTotalFree = LocalRepository.storageSpace()
            setStatus("Recycle Bin emptied.")
        }
    }

    private fun runStorageAnalyzer() {
        scope.launch {
            isAnalyzing = true
            analyzerReport = withContext(Dispatchers.IO) { LocalRepository.analyzeStorage() }
            isAnalyzing = false
        }
    }

    private fun loadMacApplications() {
        scope.launch {
            isLoadingApps = true
            val list = withContext(Dispatchers.IO) { LocalRepository.loadMacApplications() }
            installedApps.clear()
            installedApps.addAll(list)
            isLoadingApps = false
        }
    }

    private fun pasteClipboardHere() {
        val clip = clipboard ?: return
        if (currentLocation.isKoofrVirtualRoot || currentLocation.source == StorageSource.CATEGORY) {
            setStatus("Open a writable local or cloud folder first.")
            return
        }
        scope.launch {
            isBusy = true
            var errors = 0
            var lastErr = ""
            for (src in clip.items) {
                val res = runCatching { transferItem(src, currentLocation, isMove = clip.op == ClipboardOp.CUT) }
                if (res.isFailure) {
                    errors++
                    lastErr = res.exceptionOrNull()?.message.orEmpty()
                }
            }
            if (clip.op == ClipboardOp.CUT && errors == 0) clipboard = null
            val xferAccId = if (errors > 0) {
                (if (currentLocation.source == StorageSource.REMOTE) currentLocation.accountId else null)
                    ?: clip.items.firstOrNull { it.source == StorageSource.REMOTE }?.accountId
            } else null
            setStatus(if (errors == 0) "Transfer complete." else "Transfer issue: $lastErr", isError = errors > 0, accountId = xferAccId)
            loadLocation(currentLocation, pushHistory = false, clearStatusFirst = false)
            isBusy = false
        }
    }

    private suspend fun transferItem(src: FileNode, dstLoc: LocationRef, isMove: Boolean) {
        val srcLocal = src.source == StorageSource.LOCAL || src.source == StorageSource.CATEGORY
        val dstLocal = dstLoc.source == StorageSource.LOCAL
        when {
            srcLocal && dstLocal -> withContext(Dispatchers.IO) {
                val dst = LocalRepository.copyInto(File(src.path), File(dstLoc.path))
                if (isMove && dst.absolutePath != src.path) LocalRepository.deleteRecursively(src.path)
            }
            srcLocal && !dstLocal -> {
                val c = clientFor(dstLoc.accountId) ?: error("Destination account missing.")
                c.uploadEntry(File(src.path), dstLoc.mountName, dstLoc.path, src.name) { msg ->
                    withContext(Dispatchers.Main) { setStatus(msg) }
                }
                if (isMove) withContext(Dispatchers.IO) { LocalRepository.deleteRecursively(src.path) }
            }
            !srcLocal && dstLocal -> {
                val c = clientFor(src.accountId) ?: error("Source account missing.")
                c.downloadEntry(src.mountName, src, File(dstLoc.path, src.name)) { msg ->
                    withContext(Dispatchers.Main) { setStatus(msg) }
                }
                if (isMove) c.delete(src.mountName, src)
            }
            else -> {
                val srcClient = clientFor(src.accountId) ?: error("Source missing.")
                val dstClient = clientFor(dstLoc.accountId) ?: error("Destination missing.")
                if (isMove && src.accountId == dstLoc.accountId && src.mountName == dstLoc.mountName && !srcClient.account.usesItemIds) {
                    srcClient.renameOrMove(src.mountName, src, dstLoc.path, src.name)
                } else {
                    val temp = if (src.isDir) {
                        File(ActionRouter.cacheDir, "xfer_${System.currentTimeMillis()}/${src.name}").apply { parentFile?.mkdirs() }
                    } else {
                        ActionRouter.shareCacheFile(src.name)
                    }
                    try {
                        srcClient.downloadEntry(src.mountName, src, temp) { msg ->
                            withContext(Dispatchers.Main) { setStatus(msg) }
                        }
                        dstClient.uploadEntry(temp, dstLoc.mountName, dstLoc.path, src.name) { msg ->
                            withContext(Dispatchers.Main) { setStatus(msg) }
                        }
                        if (isMove) srcClient.delete(src.mountName, src)
                    } finally {
                        withContext(Dispatchers.IO) { temp.deleteRecursively() }
                    }
                }
            }
        }
    }

    private fun pushPendingEdit(edit: PendingEdit, force: Boolean) {
        val c = clientFor(edit.accountId) ?: return
        scope.launch {
            isBusy = true
            setStatus("Syncing ${edit.displayName}…")
            val probeNode = FileNode("edit", StorageSource.REMOTE, edit.accountId, edit.mountName, edit.remotePath, edit.remoteId, edit.displayName, false, mimeType = edit.mimeType)
            if (!force && edit.remoteETag.isNotBlank()) {
                val nowTag = runCatching { c.headETag(edit.mountName, probeNode) }.getOrDefault("")
                if (nowTag.isNotBlank() && nowTag != edit.remoteETag) {
                    isBusy = false
                    conflictEdit = edit
                    return@launch
                }
            }
            val targetArg = if (c.account.usesItemIds && edit.remoteId.isNotBlank()) {
                "UPDATE:${edit.remoteId}"
            } else {
                edit.remotePath.substringBeforeLast('/', "/")
            }
            runCatching {
                c.uploadFrom(File(edit.localFilePath), edit.mountName, targetArg, edit.displayName)
            }.onSuccess {
                dismissPendingEdit(edit)
                setStatus("Synced ${edit.displayName} back to ${edit.mountName}.")
            }.onFailure { setStatus(it.message ?: "Sync failed.", isError = true, accountId = edit.accountId) }
            isBusy = false
        }
    }

    private fun dismissPendingEdit(edit: PendingEdit) {
        dirtyEdits.removeAll { it.accountId == edit.accountId && it.remotePath == edit.remotePath && it.remoteId == edit.remoteId }
        pendingEdits.removeAll { it.accountId == edit.accountId && it.remotePath == edit.remotePath && it.remoteId == edit.remoteId }
        runCatching { File(edit.localFilePath).delete() }
        secretStore.savePendingEdits(pendingEdits)
    }

    private fun revealNode(node: FileNode) {
        if (node.source == StorageSource.LOCAL || node.source == StorageSource.CATEGORY) {
            ActionRouter.revealInFinder(File(node.path))
            return
        }
        materializeLocalCopy(node, ActionRouter.shareCacheFile(node.name)) {
            ActionRouter.revealInFinder(it)
        }
    }

    private fun importPickedFiles() {
        if (currentLocation.isKoofrVirtualRoot || currentLocation.source == StorageSource.CATEGORY) {
            setStatus("Open a writable local or cloud folder first.")
            return
        }
        val files = ActionRouter.pickFilesNative("Select Files to Import / Upload")
        if (files.isEmpty()) return
        val target = currentLocation
        scope.launch {
            isBusy = true
            var ok = 0
            for (f in files) {
                val res = runCatching {
                    if (target.source == StorageSource.LOCAL) {
                        withContext(Dispatchers.IO) { LocalRepository.copyInto(f, File(target.path)) }
                    } else {
                        val c = clientFor(target.accountId) ?: error("Account missing.")
                        c.uploadEntry(f, target.mountName, target.path, f.name) { msg ->
                            withContext(Dispatchers.Main) { setStatus(msg) }
                        }
                    }
                }
                if (res.isSuccess) ok++
            }
            setStatus("Added $ok/${files.size} file(s).", isError = ok < files.size, accountId = if (ok < files.size && target.source == StorageSource.REMOTE) target.accountId else null)
            loadLocation(target, pushHistory = false, clearStatusFirst = false)
            isBusy = false
        }
    }

    // Photo Hub methods
    private fun addCustomPhotoFolder() {
        val chosen = ActionRouter.pickFolderNative("Select Photo Folder to Scan") ?: return
        val abs = chosen.absolutePath
        if (abs !in customPhotoFolders) {
            customPhotoFolders.add(abs)
            secretStore.saveCustomPhotoFolders(customPhotoFolders)
        }
        loadDevicePhotos(triggerGeoAfter = true)
    }

    private fun loadDevicePhotos(triggerGeoAfter: Boolean = true) {
        scope.launch {
            isLoadingDevicePhotos = true
            val extra = customPhotoFolders.toList()
            val media = withContext(Dispatchers.IO) { MediaRepository.loadLocalMedia(extra) }
            devicePhotos.clear()
            devicePhotos.addAll(media)
            isLoadingDevicePhotos = false
            if (triggerGeoAfter && media.isNotEmpty() && !didAutoGeoScan) {
                scanPhotoGeoMetadata(forceRescan = false)
            }
        }
    }

    private fun scanPhotoGeoMetadata(forceRescan: Boolean) {
        val snapshot = devicePhotos.toList()
        if (snapshot.isEmpty()) return
        didAutoGeoScan = true
        geoScanJob?.cancel()
        geoScanJob = scope.launch {
            isScanningGeo = true
            geoScanProgress = if (forceRescan) "Rescanning EXIF GPS & dates…" else "Reading photo GPS & dates…"
            val enriched = withContext(Dispatchers.IO) {
                MediaRepository.scanPhotoMetadata(
                    photos = snapshot,
                    forceRescan = forceRescan
                ) { scanned, total, withGps ->
                    geoScanProgress = "Scanning $scanned/$total · $withGps geotagged"
                }
            }
            devicePhotos.clear()
            devicePhotos.addAll(enriched)
            isScanningGeo = false
            geoScanProgress = ""
        }
    }

    private fun togglePhotoFavorite(item: PhotoItem) {
        val k = item.favoriteKey
        if (k in favoritePhotoKeys) favoritePhotoKeys.remove(k) else favoritePhotoKeys.add(k)
        secretStore.saveFavoritePhotos(favoritePhotoKeys.toSet())
    }

    private fun batchFavoritePhotos(items: List<PhotoItem>) {
        items.forEach { if (it.favoriteKey !in favoritePhotoKeys) favoritePhotoKeys.add(it.favoriteKey) }
        secretStore.saveFavoritePhotos(favoritePhotoKeys.toSet())
        setStatus("Starred ${items.size} photo(s).")
    }

    private fun selectPhotoCloudAccount(acc: CloudAccount) {
        selectedPhotoCloudAccountId = acc.id
        cloudPhotoMountName = when (acc.type) {
            CloudAccountType.KOOFR -> rootsByAccount[acc.id]?.firstOrNull()?.mountName.orEmpty()
            else -> acc.label
        }
        cloudPhotoPath = when (acc.type) {
            CloudAccountType.KOOFR -> if (cloudPhotoMountName.isBlank()) "__mounts__" else "/"
            CloudAccountType.GOOGLE_DRIVE, CloudAccountType.ONEDRIVE -> "root"
            else -> acc.rootPath.ifBlank { "/" }
        }
        loadCloudPhotosForCurrent()
    }

    private fun openPhotoCloudFolder(node: FileNode) {
        if (selectedPhotoCloudAccountId.isBlank()) return
        val acc = accounts.firstOrNull { it.id == selectedPhotoCloudAccountId } ?: return
        if (acc.type == CloudAccountType.KOOFR && cloudPhotoPath == "__mounts__") {
            cloudPhotoMountName = node.mountName
            cloudPhotoPath = "/"
        } else {
            cloudPhotoPath = if (acc.usesItemIds && node.remoteId.isNotBlank()) node.remoteId else node.path
        }
        loadCloudPhotosForCurrent()
    }

    private fun photoCloudUp() {
        val acc = accounts.firstOrNull { it.id == selectedPhotoCloudAccountId } ?: return
        if (acc.usesItemIds) {
            cloudPhotoPath = "root"
        } else if (cloudPhotoPath == "/" || cloudPhotoPath.isBlank()) {
            if (acc.type == CloudAccountType.KOOFR) {
                cloudPhotoMountName = ""
                cloudPhotoPath = "__mounts__"
            }
        } else {
            cloudPhotoPath = cloudPhotoPath.trimEnd('/').substringBeforeLast('/', "").ifEmpty { "/" }.let {
                if (it.endsWith("/")) it else "$it/"
            }
        }
        loadCloudPhotosForCurrent()
    }

    private fun loadCloudPhotosForCurrent() {
        val accId = selectedPhotoCloudAccountId
        val c = clientFor(accId) ?: return
        scope.launch {
            isLoadingCloudPhotos = true
            runCatching { c.list(cloudPhotoMountName, cloudPhotoPath) }
                .onSuccess { list ->
                    cloudPhotoFolders.clear()
                    cloudPhotoFolders.addAll(list.filter { it.isDir })
                    val auth = if (c.account.usesItemIds) null else c.authHeader()
                    val imgs = list.filter { !it.isDir && it.isImage && it.thumbnailUrl.isNotBlank() }.map { n ->
                        PhotoItem(
                            id = n.id,
                            remoteUrl = n.thumbnailUrl,
                            authHeader = auth,
                            name = n.name,
                            bucketName = cloudPhotoMountName.ifBlank { c.account.label },
                            dateTakenMs = n.lastModifiedMs,
                            sizeBytes = n.sizeBytes,
                            mimeType = n.mimeType.ifBlank { "image/jpeg" },
                            isVideo = false,
                            isRemote = true,
                            sourceNode = n
                        )
                    }
                    cloudPhotos.clear()
                    cloudPhotos.addAll(imgs)
                }
                .onFailure { setStatus(it.message ?: "Cloud photos error.", isError = true, accountId = accId) }
            isLoadingCloudPhotos = false
        }
    }

    private fun materializePhotoFile(item: PhotoItem, dest: File, onReady: (File) -> Unit) {
        if (!item.isRemote && item.localPath.isNotBlank() && File(item.localPath).exists()) {
            onReady(File(item.localPath))
            return
        }
        val n = item.sourceNode ?: return
        materializeLocalCopy(n, dest, onReady)
    }

    private fun revealPhotos(items: List<PhotoItem>) {
        val first = items.firstOrNull() ?: return
        if (!first.isRemote && first.localPath.isNotBlank()) {
            ActionRouter.revealInFinder(File(first.localPath))
        } else if (first.sourceNode != null) {
            revealNode(first.sourceNode)
        }
    }

    private fun uploadPhotosToDefaultCloud(items: List<PhotoItem>) {
        val acc = defaultCloudAccount() ?: run {
            setStatus("Add a cloud account first.")
            accountEditorTarget = null
            showAccountEditor = true
            return
        }
        val c = clientFor(acc.id) ?: return
        val mount = if (acc.type == CloudAccountType.KOOFR) rootsByAccount[acc.id]?.firstOrNull()?.mountName ?: "Koofr" else acc.label
        val target = if (acc.usesItemIds) "root" else acc.rootPath.ifBlank { "/" }
        scope.launch {
            isBusy = true
            var ok = 0
            items.forEach { p ->
                val f = if (p.localPath.isNotBlank() && File(p.localPath).exists()) File(p.localPath) else null
                if (f != null && runCatching { c.uploadFrom(f, mount, target, p.name) }.isSuccess) ok++
            }
            setStatus("Backed up $ok/${items.size} photo(s) to ${acc.label}.", isError = ok < items.size, accountId = if (ok < items.size) acc.id else null)
            isBusy = false
        }
    }

    private fun zipPhotos(items: List<PhotoItem>) {
        val localFiles = items.filter { !it.isRemote && it.localPath.isNotBlank() }.map { File(it.localPath) }
        if (localFiles.isEmpty()) return
        val destZip = File(LocalRepository.downloadsDir, "photos_${System.currentTimeMillis() / 1000}.zip")
        scope.launch {
            isBusy = true
            runCatching { withContext(Dispatchers.IO) { LocalRepository.compressToZip(localFiles, destZip) } }
                .onSuccess { setStatus("Saved ${destZip.name} in ~/Downloads.") }
                .onFailure { setStatus("ZIP failed: ${it.message}", isError = true) }
            isBusy = false
        }
    }

    private fun deletePhotos(items: List<PhotoItem>) {
        scope.launch {
            isBusy = true
            var ok = 0
            var lastErr = ""
            var failAccId: String? = null
            val newTrash = mutableListOf<TrashEntry>()
            items.forEach { p ->
                val res = runCatching {
                    if (p.isRemote && p.sourceNode != null) {
                        val c = clientFor(p.sourceNode.accountId) ?: error("No client")
                        c.delete(p.sourceNode.mountName, p.sourceNode)
                    } else if (p.localPath.isNotBlank()) {
                        withContext(Dispatchers.IO) {
                            if (config.useRecycleBin) newTrash.add(LocalRepository.moveToRecycleBin(p.localPath))
                            else LocalRepository.deleteRecursively(p.localPath)
                        }
                    }
                }
                if (res.isSuccess) ok++ else {
                    lastErr = res.exceptionOrNull()?.message.orEmpty()
                    if (p.isRemote) failAccId = p.sourceNode?.accountId
                }
            }
            if (newTrash.isNotEmpty()) {
                trashEntries.addAll(0, newTrash)
                secretStore.saveTrash(trashEntries)
            }
            val msg = if (ok == items.size || lastErr.isBlank()) "Removed $ok/${items.size} photo(s)." else lastErr
            setStatus(msg, isError = ok < items.size, accountId = if (ok < items.size) failAccId else null)
            loadDevicePhotos()
            if (items.any { it.isRemote }) loadCloudPhotosForCurrent()
            isBusy = false
        }
    }

    private fun openPhotoInPrint(item: PhotoItem) {
        val dest = File(LocalRepository.printQueueDir, item.name)
        materializePhotoFile(item, dest) { file ->
            ActionRouter.openPrintToolEmbedded(file)
        }
    }

    private fun openPhotoInGemini(item: PhotoItem) {
        val dest = File(LocalRepository.stagingDir, item.name)
        materializePhotoFile(item, dest) { file ->
            if (file.parentFile?.absolutePath != LocalRepository.stagingDir.absolutePath) {
                runCatching { LocalRepository.copyInto(file, LocalRepository.stagingDir) }
            }
            ActionRouter.revealInFinder(File(LocalRepository.stagingDir, file.name))
            ActionRouter.openInBrowser(ActionRouter.GEMINI_WEB_URL)
        }
    }

    private fun openPhotoExternal(item: PhotoItem) {
        val dest = ActionRouter.shareCacheFile(item.name)
        materializePhotoFile(item, dest) { ActionRouter.openWithDefaultApp(it) }
    }

    // Helpers
    private fun togglePinForNode(node: FileNode) {
        val existing = pinnedItems.firstOrNull {
            it.source == node.source &&
                it.accountId == node.accountId &&
                it.path.trimEnd('/') == node.path.trimEnd('/')
        }
        if (existing != null) {
            unpin(existing)
            return
        }
        pinnedItems.add(
            PinnedItem(
                id = "${node.source.name}|${node.accountId}|${node.path}",
                label = node.name,
                source = if (node.source == StorageSource.CATEGORY) StorageSource.LOCAL else node.source,
                accountId = node.accountId,
                mountName = node.mountName,
                path = node.path,
                remoteId = node.remoteId,
                isDir = node.isDir
            )
        )
        secretStore.savePinnedItems(pinnedItems)
        setStatus("Pinned \"${node.name}\"")
    }

    private fun pinCurrentLocation() {
        if (currentLocation.source == StorageSource.CATEGORY) return
        val existing = pinnedItems.firstOrNull {
            it.source == currentLocation.source &&
                it.accountId == currentLocation.accountId &&
                it.path.trimEnd('/') == currentLocation.path.trimEnd('/')
        }
        if (existing != null) {
            unpin(existing)
            return
        }
        val label = currentLocation.displayTitle(LocalRepository.downloadsDir.absolutePath, accounts)
        pinnedItems.add(
            PinnedItem(
                id = currentLocation.key,
                label = label,
                source = currentLocation.source,
                accountId = currentLocation.accountId,
                mountName = currentLocation.mountName,
                path = currentLocation.path,
                remoteId = "",
                isDir = true
            )
        )
        secretStore.savePinnedItems(pinnedItems)
        setStatus("Pinned \"$label\"")
    }

    private fun unpin(pin: PinnedItem) {
        pinnedItems.removeAll { it.id == pin.id }
        secretStore.savePinnedItems(pinnedItems)
        setStatus("Unpinned \"${pin.label}\"")
    }

    private fun movePin(pin: PinnedItem, delta: Int) {
        val idx = pinnedItems.indexOfFirst { it.id == pin.id }
        val target = idx + delta
        if (idx < 0 || target !in pinnedItems.indices) return
        val item = pinnedItems.removeAt(idx)
        pinnedItems.add(target, item)
        secretStore.savePinnedItems(pinnedItems)
    }

    private fun buildBreadcrumbs(loc: LocationRef): List<BreadcrumbSegment> {
        val list = mutableListOf<BreadcrumbSegment>()
        when (loc.source) {
            StorageSource.CATEGORY -> list += BreadcrumbSegment(loc.category?.label ?: "Library", loc)
            StorageSource.LOCAL -> {
                val home = LocalRepository.homeDir.absolutePath.trimEnd('/')
                val current = loc.path.trimEnd('/')
                if (current.startsWith(home)) {
                    list += BreadcrumbSegment("Home", LocationRef(StorageSource.LOCAL, "", "", home))
                    if (current != home) {
                        var running = home
                        current.removePrefix(home).split('/').filter { it.isNotBlank() }.forEach { part ->
                            running = "$running/$part"
                            list += BreadcrumbSegment(part, LocationRef(StorageSource.LOCAL, "", "", running))
                        }
                    }
                } else {
                    list += BreadcrumbSegment("Macintosh HD", LocationRef(StorageSource.LOCAL, "", "", "/"))
                    var running = ""
                    current.split('/').filter { it.isNotBlank() }.forEach { part ->
                        running = "$running/$part"
                        list += BreadcrumbSegment(part, LocationRef(StorageSource.LOCAL, "", "", running))
                    }
                }
            }
            StorageSource.REMOTE -> {
                val acc = accounts.firstOrNull { it.id == loc.accountId }
                val accLabel = acc?.label ?: "Cloud"
                list += BreadcrumbSegment(accLabel, if (acc != null) {
                    LocationRef(StorageSource.REMOTE, acc.id, if (acc.type == CloudAccountType.KOOFR) "" else acc.label, if (acc.type == CloudAccountType.KOOFR) "__mounts__" else if (acc.usesItemIds) "root" else "/")
                } else loc)
                if (acc?.usesItemIds == true) {
                    if (loc.path != "root" && loc.path != "/") {
                        list += BreadcrumbSegment(loc.mountName.ifBlank { "Folder" }, loc)
                    }
                } else if (!loc.isKoofrVirtualRoot) {
                    if (acc?.type == CloudAccountType.KOOFR && loc.mountName.isNotBlank()) {
                        list += BreadcrumbSegment(loc.mountName, LocationRef(StorageSource.REMOTE, acc.id, loc.mountName, "/"))
                    }
                    var running = ""
                    loc.path.split('/').filter { it.isNotBlank() }.forEach { part ->
                        running = "$running/$part"
                        list += BreadcrumbSegment(part, LocationRef(StorageSource.REMOTE, loc.accountId, loc.mountName, "$running/"))
                    }
                }
            }
        }
        return list
    }

    private fun applyFilterAndSort(
        list: List<FileNode>,
        query: String,
        filter: FileTypeFilter,
        field: SortField,
        asc: Boolean
    ): List<FileNode> {
        val byType = when (filter) {
            FileTypeFilter.ALL -> list
            FileTypeFilter.DOCS -> list.filter { it.isDir || it.isOfficeDoc || it.isPdf || it.extension in setOf("txt", "md", "rtf") }
            FileTypeFilter.PDF -> list.filter { it.isDir || it.isPdf }
            FileTypeFilter.IMAGES -> list.filter { it.isDir || it.isImage }
            FileTypeFilter.VIDEOS -> list.filter { it.isDir || it.isVideo }
            FileTypeFilter.AUDIO -> list.filter { it.isDir || it.isAudio }
            FileTypeFilter.ARCHIVES -> list.filter { it.isDir || it.isAnyArchive }
            FileTypeFilter.FOLDERS -> list.filter { it.isDir }
        }
        val filtered = if (query.isBlank()) byType else {
            val q = query.trim().lowercase(Locale.ROOT)
            byType.filter { it.name.lowercase(Locale.ROOT).contains(q) }
        }
        val baseComp: Comparator<FileNode> = when (field) {
            SortField.NAME -> compareBy { it.name.lowercase(Locale.ROOT) }
            SortField.DATE -> compareBy { it.lastModifiedMs }
            SortField.SIZE -> compareBy { it.sizeBytes }
            SortField.KIND -> compareBy<FileNode> { it.kindLabel }.thenBy { it.name.lowercase(Locale.ROOT) }
        }
        val directed = if (asc) baseComp else baseComp.reversed()
        return filtered.sortedWith(compareByDescending<FileNode> { it.isDir }.then(directed))
    }
}

fun main() = application {
    val controller = remember { DesktopHubController() }
    LaunchedEffect(Unit) {
        controller.initialize()
    }

    val windowState = rememberWindowState(
        size = DpSize(1240.dp, 820.dp),
        position = WindowPosition.Aligned(androidx.compose.ui.Alignment.Center)
    )

    Window(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "Koofr Hub",
        icon = runCatching { painterResource("icon.png") }.getOrNull()
    ) {
        MenuBar {
            Menu("File", mnemonic = 'F') {
                Item("New Tab", shortcut = KeyShortcut(Key.T, meta = true)) {
                    controller.actions.onNewBrowserTab()
                }
                Item("Close Tab", enabled = controller.browserTabs.size > 1, shortcut = KeyShortcut(Key.W, meta = true)) {
                    controller.actions.onCloseBrowserTab(controller.activeBrowserTabId)
                }
                Separator()
                Item("New Folder", shortcut = KeyShortcut(Key.N, meta = true)) {
                    controller.actions.onRequestNewFolder(true)
                }
                Item("Import / Upload Files…", shortcut = KeyShortcut(Key.O, meta = true)) {
                    controller.actions.onTriggerImportFiles()
                }
                Separator()
                Item("Open Print Preprocessor", shortcut = KeyShortcut(Key.P, meta = true)) {
                    controller.actions.onOpenWithPrintEmbedded(null)
                }
                Item("Settings…", shortcut = KeyShortcut(Key.Comma, meta = true)) {
                    controller.actions.onRequestSettings(true)
                }
            }
            Menu("View", mnemonic = 'V') {
                Item("Refresh", shortcut = KeyShortcut(Key.R, meta = true)) {
                    controller.actions.onRefresh()
                }
                Item("Search", shortcut = KeyShortcut(Key.F, meta = true)) {
                    if (controller.activeTab == DesktopTab.PHOTOS) controller.actions.onPhotoSearchToggle(true)
                    else controller.actions.onSearchToggle(true)
                }
                Item("Toggle List / Grid View") {
                    controller.actions.onToggleViewMode()
                }
                Item("Toggle Light / Dark Theme") {
                    controller.actions.onToggleLightDark()
                }
                Separator()
                Item("Next Tab", enabled = controller.browserTabs.size > 1, shortcut = KeyShortcut(Key.RightBracket, meta = true, shift = true)) {
                    controller.actions.onNextBrowserTab()
                }
                Item("Previous Tab", enabled = controller.browserTabs.size > 1, shortcut = KeyShortcut(Key.LeftBracket, meta = true, shift = true)) {
                    controller.actions.onPrevBrowserTab()
                }
            }
            Menu("Go", mnemonic = 'G') {
                Item("Back", enabled = controller.backStack.isNotEmpty(), shortcut = KeyShortcut(Key.LeftBracket, meta = true)) {
                    controller.actions.onGoBack()
                }
                Separator()
                Item("Home Dashboard") { controller.actions.onTabChange(DesktopTab.HOME) }
                Item("Files Explorer") { controller.actions.onTabChange(DesktopTab.FILES) }
                Item("Photo Hub") { controller.actions.onTabChange(DesktopTab.PHOTOS) }
                Item("Staging Folder") {
                    controller.actions.onNavigate(LocationRef(StorageSource.LOCAL, "", "", LocalRepository.stagingDir.absolutePath))
                }
                Item("Print-Queue Folder") {
                    controller.actions.onNavigate(LocationRef(StorageSource.LOCAL, "", "", LocalRepository.printQueueDir.absolutePath))
                }
            }
            Menu("Cloud", mnemonic = 'C') {
                Item("Add Cloud Account…") { controller.actions.onOpenAddAccount() }
                Item("Manage Cloud Accounts…") { controller.actions.onOpenManageClouds(true) }
            }
        }

        FinderTheme(accentStyle = controller.config.accentStyle, themeMode = controller.config.themeMode) {
            DesktopHubScreen(
                state = controller.buildHubUiState(),
                photoState = controller.buildPhotoHubUiState(),
                dialogs = controller.buildHubDialogsState(),
                actions = controller.actions
            )
        }
    }
}
