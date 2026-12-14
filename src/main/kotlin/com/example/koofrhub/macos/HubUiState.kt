package com.example.koofrhub.macos

data class HubUiState(
    val config: HubConfig,
    val activeTab: DesktopTab,
    val browserTabs: List<BrowserTab>,
    val activeBrowserTabId: String,
    val currentLocation: LocationRef,
    val items: List<FileNode>,
    val breadcrumbs: List<BreadcrumbSegment>,
    val searchQuery: String,
    val searchActive: Boolean,
    val searchScope: SearchScope,
    val isSearchingGlobal: Boolean,
    val photoSearchQuery: String,
    val photoSearchActive: Boolean,
    val typeFilter: FileTypeFilter,
    val isBusy: Boolean,
    val statusText: String,
    val statusIsError: Boolean,
    val statusAccountId: String?,
    val canGoBack: Boolean,
    val multiSelectActive: Boolean,
    val selectedIds: Set<String>,
    val inspectorNode: FileNode?,
    val accounts: List<CloudAccount>,
    val rootsByAccount: Map<String, List<RemoteRoot>>,
    val pinnedItems: List<PinnedItem>,
    val clipboard: ClipboardState?,
    val dirtyEdits: List<PendingEdit>,
    val trashEntries: List<TrashEntry>,
    val storageTotalFree: Pair<Long, Long>
)

data class PhotoHubUiState(
    val devicePhotos: List<PhotoItem>,
    val cloudPhotos: List<PhotoItem>,
    val selectedPhotoCloudAccountId: String,
    val cloudPhotoPath: String,
    val cloudPhotoFolders: List<FileNode>,
    val favoritePhotoKeys: Set<String>,
    val isLoadingDevicePhotos: Boolean,
    val isLoadingCloudPhotos: Boolean,
    val isScanningGeo: Boolean,
    val geoScanProgress: String
)

data class HubDialogsState(
    val actionSheetNode: FileNode?,
    val showSettingsDialog: Boolean,
    val showNewFolderDialog: Boolean,
    val renameTarget: FileNode?,
    val deleteTargets: List<FileNode>,
    val conflictEdit: PendingEdit?,
    val accountEditorTarget: CloudAccount?,
    val showAccountEditor: Boolean,
    val showManageCloudsSheet: Boolean,
    val deleteAccountTarget: CloudAccount?,
    val showStatusDetailDialog: Boolean,
    val deviceCodePrompt: DeviceCodePrompt?,
    val showRecycleBin: Boolean,
    val showAnalyzer: Boolean,
    val analyzerReport: StorageAnalysisReport?,
    val isAnalyzing: Boolean,
    val showAppsSheet: Boolean,
    val installedApps: List<MacAppInfo>,
    val isLoadingApps: Boolean,
    val batchRenameTargets: List<FileNode>,
    val propertiesTarget: FileNode?
)

interface HubActions {
    fun onTabChange(tab: DesktopTab)
    fun onToggleLightDark()
    fun onOpenCategory(category: LibraryCategory)
    fun onOpenAccountRoot(account: CloudAccount)
    fun onNavigate(location: LocationRef)
    fun onNewBrowserTab(location: LocationRef? = null)
    fun onSelectBrowserTab(tabId: String)
    fun onCloseBrowserTab(tabId: String)
    fun onOpenInNewTab(node: FileNode)
    fun onNextBrowserTab()
    fun onPrevBrowserTab()
    fun onGoBack()
    fun onRefresh()
    fun onSearchToggle(active: Boolean)
    fun onSearchChange(query: String)
    fun onSearchScopeChange(scope: SearchScope)
    fun onQuickGlobalSearchFromHome()
    fun onPhotoSearchToggle(active: Boolean)
    fun onPhotoSearchChange(query: String)
    fun onTypeFilterChange(filter: FileTypeFilter)
    fun onToggleViewMode()
    fun onSortChange(field: SortField)
    fun onItemTap(node: FileNode)
    fun onItemSelectInspector(node: FileNode?)
    fun onItemMore(node: FileNode)
    fun onDismissActionSheet()
    fun onToggleMultiSelect(enable: Boolean)
    fun onSelectAllToggle()
    fun onBatchCopy()
    fun onBatchCut()
    fun onBatchDelete()
    fun onBatchReveal()
    fun onBatchTransfer()
    fun onBatchCompressZip()
    fun onBatchRename()
    fun onTriggerImportFiles()
    fun onRequestNewFolder(open: Boolean)
    fun onConfirmNewFolder(name: String)
    fun onRequestRename(node: FileNode?)
    fun onConfirmRename(node: FileNode, newName: String)
    fun onRequestDelete(nodes: List<FileNode>)
    fun onConfirmDelete(nodes: List<FileNode>)
    fun onCopyNode(node: FileNode)
    fun onCutNode(node: FileNode)
    fun onPasteHere()
    fun onClearClipboard()
    fun onCompressNode(node: FileNode)
    fun onExtractZipNode(node: FileNode)
    fun onShowProperties(node: FileNode?)
    fun onPinNode(node: FileNode)
    fun onPinCurrentFolder()
    fun onOpenPinned(pin: PinnedItem)
    fun onUnpin(pin: PinnedItem)
    fun onMovePin(pin: PinnedItem, delta: Int)
    fun onOpenDefault(node: FileNode)
    fun onOpenWithChooser(node: FileNode)
    fun onOpenWithMicrosoftWeb(node: FileNode)
    fun onOpenWithGeminiWeb(node: FileNode)
    fun onLaunchGeminiWeb()
    fun onOpenWithPrintEmbedded(node: FileNode?)
    fun onOpenWithPrintHosted(node: FileNode?)
    fun onSendToStaging(node: FileNode)
    fun onUploadToDefaultCloud(node: FileNode)
    fun onRevealNode(node: FileNode)
    fun onRequestSettings(open: Boolean)
    fun onSaveConfig(updated: HubConfig)
    fun onOpenAddAccount()
    fun onEditAccount(account: CloudAccount)
    fun onDismissAccountEditor()
    fun onSaveAccount(account: CloudAccount)
    fun onRequestRemoveAccount(account: CloudAccount)
    fun onDismissRemoveAccount()
    fun onConfirmRemoveAccount(account: CloudAccount)
    fun onOpenManageClouds(open: Boolean)
    fun onReconnectAccount(account: CloudAccount)
    fun onDismissStatus()
    fun onShowStatusDetail(show: Boolean)
    fun onStartGooglePkce(account: CloudAccount)
    fun onStartOneDriveDeviceCode(account: CloudAccount)
    fun onDismissDeviceCode()
    fun onSyncPendingEdit(edit: PendingEdit, force: Boolean)
    fun onDismissPendingEdit(edit: PendingEdit)
    fun onResolveConflict(edit: PendingEdit, overwrite: Boolean)
    fun onOpenRecycleBin(open: Boolean)
    fun onRestoreTrash(entry: TrashEntry)
    fun onDeleteTrashForever(entry: TrashEntry)
    fun onEmptyTrash()
    fun onOpenAnalyzer(open: Boolean)
    fun onRescanAnalyzer()
    fun onDeleteAnalyzerFile(node: FileNode)
    fun onOpenAppsSheet(open: Boolean)
    fun onDismissBatchRename()
    fun onConfirmBatchRename(prefix: String, suffix: String, findText: String, replaceText: String, addNumber: Boolean)
    // Photo Hub actions
    fun onAddPhotoFolder()
    fun onRefreshDevicePhotos()
    fun onRescanGeo()
    fun onMapLayerChange(style: MapLayerStyle)
    fun onPhotoGridColumnsChange(cols: Int)
    fun onToggleFavoritePhoto(item: PhotoItem)
    fun onSelectPhotoCloudAccount(account: CloudAccount)
    fun onOpenPhotoCloudFolder(node: FileNode)
    fun onPhotoCloudFolderUp()
    fun onRefreshPhotoCloud()
    fun onRevealPhotos(items: List<PhotoItem>)
    fun onUploadPhotosToCloud(items: List<PhotoItem>)
    fun onZipPhotos(items: List<PhotoItem>)
    fun onDeletePhotos(items: List<PhotoItem>)
    fun onOpenPhotoInPrint(item: PhotoItem)
    fun onOpenPhotoInGemini(item: PhotoItem)
    fun onOpenPhotoExternal(item: PhotoItem)
    fun onFavoritePhotoBatch(items: List<PhotoItem>)
}
