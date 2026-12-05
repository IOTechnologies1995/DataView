package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivePreview
import com.example.data.ClipboardMode
import com.example.data.DataFileItem
import com.example.data.DirectoryLocation
import com.example.data.FileCategory
import com.example.data.FileClipboard
import com.example.data.FileFilter
import com.example.data.FileRepository
import com.example.data.SortBy
import com.example.data.SortOrder
import com.example.data.StatusMessage
import com.example.data.StorageSource
import com.example.data.StorageTelemetry
import com.example.data.ViewMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExplorerUiState(
    val sources: List<StorageSource> = emptyList(),
    val activeSource: StorageSource? = null,
    val breadcrumbs: List<DirectoryLocation> = emptyList(),
    val rawItems: List<DataFileItem> = emptyList(),
    val visibleItems: List<DataFileItem> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val clipboard: FileClipboard? = null,
    val searchQuery: String = "",
    val isSearchVisible: Boolean = false,
    val activeFilter: FileFilter = FileFilter.ALL,
    val sortBy: SortBy = SortBy.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val viewMode: ViewMode = ViewMode.LIST,
    val isLoading: Boolean = true,
    val telemetry: StorageTelemetry = StorageTelemetry(),
    val activePreview: ActivePreview = ActivePreview.None,
    val showNewFolderDialog: Boolean = false,
    val renameTarget: DataFileItem? = null,
    val deleteTargets: List<DataFileItem> = emptyList(),
    val infoTarget: DataFileItem? = null,
    val statusMessage: StatusMessage? = null
) {
    val currentLocation: DirectoryLocation? get() = breadcrumbs.lastOrNull()
    val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    val canNavigateUp: Boolean get() = breadcrumbs.size > 1
}

class ExplorerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = FileRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(ExplorerUiState())
    val uiState: StateFlow<ExplorerUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureStarterWorkspace()
            val localSource = StorageSource.LocalVault(repository.getLocalVaultRoot())
            val safSources = repository.loadMountedSafSources()
            val allSources = listOf(localSource) + repository.discoverDeviceSources() + safSources
            val initial = allSources.filterIsInstance<StorageSource.DeviceVolume>().firstOrNull() ?: localSource
            val rootLoc = repository.getRootLocation(initial)
            _uiState.update {
                it.copy(
                    sources = allSources,
                    activeSource = initial,
                    breadcrumbs = listOf(rootLoc)
                )
            }
            refreshCurrentDirectory()
        }
    }

    fun refreshStorageSources() {
        val state = _uiState.value
        if (state.sources.isEmpty()) return
        val sources = state.sources.filterIsInstance<StorageSource.LocalVault>() + repository.discoverDeviceSources() + repository.loadMountedSafSources()
        _uiState.update { it.copy(sources = sources) }
        if (sources.none { it.id == state.activeSource?.id }) {
            sources.firstOrNull()?.let { selectSource(it) }
            emitStatus("Storage disconnected or permission revoked", isError = true)
        } else if (state.activeSource is StorageSource.LocalVault && state.sources.none { it is StorageSource.DeviceVolume }) {
            sources.filterIsInstance<StorageSource.DeviceVolume>().firstOrNull()?.let { selectSource(it) }
        }
    }

    fun refreshCurrentDirectory() {
        val loc = _uiState.value.currentLocation ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val listed = repository.listDirectory(loc)
            val telemetry = repository.getStorageTelemetry(listed.size, loc)
            _uiState.update { state ->
                if (state.currentLocation?.id != loc.id) return@update state
                val validSelected = state.selectedIds.intersect(listed.map { it.id }.toSet())
                state.copy(
                    rawItems = listed,
                    visibleItems = applyFilterAndSort(
                        items = listed,
                        query = state.searchQuery,
                        filter = state.activeFilter,
                        sortBy = state.sortBy,
                        sortOrder = state.sortOrder
                    ),
                    selectedIds = validSelected,
                    telemetry = telemetry,
                    isLoading = false
                )
            }
        }
    }

    fun selectSource(source: StorageSource) {
        val rootLoc = repository.getRootLocation(source)
        _uiState.update {
            it.copy(
                activeSource = source,
                rawItems = emptyList(),
                visibleItems = emptyList(),
                activePreview = ActivePreview.None,
                breadcrumbs = listOf(rootLoc),
                selectedIds = emptySet(),
                searchQuery = "",
                isSearchVisible = false,
                activeFilter = FileFilter.ALL
            )
        }
        refreshCurrentDirectory()
    }

    fun onSafTreeMounted(treeUri: Uri) {
        val safSource = repository.persistSafTreePermission(treeUri)
        val existing = _uiState.value.sources
        val updatedSources = if (existing.any { it.id == safSource.id }) {
            existing
        } else {
            existing + safSource
        }
        _uiState.update { it.copy(sources = updatedSources) }
        selectSource(safSource)
        emitStatus("MOUNTED // ${safSource.label}")
    }

    fun unmountSafSource(source: StorageSource.SafTree) {
        repository.releaseSafTreePermission(source.treeUri)
        val remaining = _uiState.value.sources.filterNot { it.id == source.id }
        val wasActive = _uiState.value.activeSource?.id == source.id
        _uiState.update { it.copy(sources = remaining) }
        if (wasActive && remaining.isNotEmpty()) {
            selectSource(remaining.first())
        }
        emitStatus("UNMOUNTED // ${source.label}")
    }

    fun openItem(item: DataFileItem) {
        if (_uiState.value.isSelectionMode) {
            toggleSelection(item.id)
            return
        }
        if (item.isDirectory) {
            val nextLoc = item.toDirectoryLocation() ?: return
            _uiState.update {
                it.copy(
                    breadcrumbs = it.breadcrumbs + nextLoc,
                    selectedIds = emptySet(),
                    searchQuery = "",
                    isSearchVisible = false
                )
            }
            refreshCurrentDirectory()
            return
        }

        when (item.category) {
            FileCategory.IMAGE -> {
                val images = _uiState.value.visibleItems.filter { it.category == FileCategory.IMAGE }
                val index = images.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                _uiState.update {
                    it.copy(
                        activePreview = ActivePreview.Image(
                            item = item,
                            siblingImages = if (images.isEmpty()) listOf(item) else images,
                            currentIndex = index
                        )
                    )
                }
            }
            FileCategory.PDF -> {
                _uiState.update { it.copy(activePreview = ActivePreview.Pdf(item)) }
            }
            FileCategory.TEXT -> {
                viewModelScope.launch {
                    val result = repository.readTextPreview(item)
                    result.onSuccess { text ->
                        _uiState.update {
                            it.copy(activePreview = ActivePreview.Text(item, text))
                        }
                    }.onFailure { err ->
                        emitStatus("READ ERROR: ${err.message}", isError = true)
                    }
                }
            }
            else -> {
                _uiState.update { it.copy(infoTarget = item) }
            }
        }
    }

    fun navigateToBreadcrumb(index: Int) {
        val current = _uiState.value.breadcrumbs
        if (index < 0 || index >= current.size) return
        if (index == current.lastIndex) return
        _uiState.update {
            it.copy(
                breadcrumbs = current.take(index + 1),
                selectedIds = emptySet()
            )
        }
        refreshCurrentDirectory()
    }

    fun navigateUp(): Boolean {
        if (_uiState.value.activePreview !is ActivePreview.None) {
            closePreview()
            return true
        }
        if (_uiState.value.isSelectionMode) {
            clearSelection()
            return true
        }
        if (_uiState.value.isSearchVisible) {
            toggleSearch(false)
            return true
        }
        val crumbs = _uiState.value.breadcrumbs
        if (crumbs.size > 1) {
            _uiState.update { it.copy(breadcrumbs = crumbs.dropLast(1), selectedIds = emptySet()) }
            refreshCurrentDirectory()
            return true
        }
        return false
    }

    fun closePreview() {
        _uiState.update { it.copy(activePreview = ActivePreview.None) }
    }

    fun switchPreviewImage(newIndex: Int) {
        val preview = _uiState.value.activePreview as? ActivePreview.Image ?: return
        if (newIndex in preview.siblingImages.indices) {
            _uiState.update {
                it.copy(
                    activePreview = preview.copy(
                        item = preview.siblingImages[newIndex],
                        currentIndex = newIndex
                    )
                )
            }
        }
    }

    fun toggleSelection(id: String) {
        _uiState.update { state ->
            val updated = if (id in state.selectedIds) state.selectedIds - id else state.selectedIds + id
            state.copy(selectedIds = updated)
        }
    }

    fun selectAllVisible() {
        _uiState.update { state ->
            state.copy(selectedIds = state.visibleItems.map { it.id }.toSet())
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedIds = emptySet()) }
    }

    fun setClipboard(items: List<DataFileItem>, mode: ClipboardMode) {
        val currentId = _uiState.value.currentLocation?.id ?: return
        if (items.isEmpty()) return
        _uiState.update {
            it.copy(
                clipboard = FileClipboard(items = items, mode = mode, sourceDirId = currentId),
                selectedIds = emptySet()
            )
        }
        val verb = if (mode == ClipboardMode.COPY) "COPIED" else "CUT"
        val label = if (items.size == 1) items.first().name else "${items.size} ITEMS"
        emitStatus("$verb // $label")
    }

    fun copySelected() {
        val items = selectedItems()
        setClipboard(items, ClipboardMode.COPY)
    }

    fun cutSelected() {
        val items = selectedItems()
        setClipboard(items, ClipboardMode.CUT)
    }

    fun clearClipboard() {
        _uiState.update { it.copy(clipboard = null) }
    }

    fun pasteClipboardHere() {
        val clip = _uiState.value.clipboard ?: return
        val dest = _uiState.value.currentLocation ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val result = repository.pasteItems(clip, dest)
            result.onSuccess { count ->
                val verb = if (clip.mode == ClipboardMode.COPY) "PASTED" else "MOVED"
                if (clip.mode == ClipboardMode.CUT) {
                    _uiState.update { it.copy(clipboard = null) }
                }
                emitStatus("$verb $count ${if (count == 1) "NODE" else "NODES"} -> ${dest.name}")
                refreshCurrentDirectory()
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false) }
                emitStatus("TRANSFER FAILED: ${err.message}", isError = true)
            }
        }
    }

    fun handleDragDropToFolder(draggedItem: DataFileItem, targetFolder: DirectoryLocation) {
        val itemsToMove = if (draggedItem.id in _uiState.value.selectedIds && _uiState.value.selectedIds.size > 1) {
            selectedItems()
        } else {
            listOf(draggedItem)
        }
        val filtered = itemsToMove.filter { it.id != targetFolder.id }
        if (filtered.isEmpty()) return

        viewModelScope.launch {
            val result = repository.moveItemsDirect(filtered, targetFolder)
            result.onSuccess { (movedCount, undoRecords) ->
                _uiState.update { it.copy(selectedIds = emptySet()) }
                if (movedCount > 0) {
                    val undoCallback: (() -> Unit)? = if (undoRecords.isNotEmpty()) {
                        {
                            viewModelScope.launch {
                                repository.undoLocalMoves(undoRecords)
                                emitStatus("TRANSFER REVERTED")
                                refreshCurrentDirectory()
                            }
                        }
                    } else null
                    emitStatus(
                        text = "MOVED $movedCount ${if (movedCount == 1) "ITEM" else "ITEMS"} -> ${targetFolder.name}",
                        undoAction = undoCallback
                    )
                    refreshCurrentDirectory()
                }
            }.onFailure { err ->
                emitStatus("DROP FAILED: ${err.message}", isError = true)
            }
        }
    }

    fun requestDragDropDelete(draggedItem: DataFileItem) {
        val targets = if (draggedItem.id in _uiState.value.selectedIds && _uiState.value.selectedIds.size > 1) {
            selectedItems()
        } else {
            listOf(draggedItem)
        }
        _uiState.update { it.copy(deleteTargets = targets) }
    }

    fun showNewFolderDialog(show: Boolean) {
        _uiState.update { it.copy(showNewFolderDialog = show) }
    }

    fun createNewFolder(name: String) {
        val current = _uiState.value.currentLocation ?: return
        viewModelScope.launch {
            val res = repository.createFolder(current, name)
            res.onSuccess {
                _uiState.update { it.copy(showNewFolderDialog = false) }
                emitStatus("CREATED DIR // ${name.trim()}")
                refreshCurrentDirectory()
            }.onFailure { err ->
                emitStatus(err.message ?: "Could not create folder", isError = true)
            }
        }
    }

    fun requestRename(item: DataFileItem?) {
        _uiState.update { it.copy(renameTarget = item) }
    }

    fun confirmRename(newName: String) {
        val target = _uiState.value.renameTarget ?: return
        viewModelScope.launch {
            val res = repository.renameItem(target, newName)
            res.onSuccess {
                _uiState.update { it.copy(renameTarget = null) }
                emitStatus("RENAMED -> ${newName.trim()}")
                refreshCurrentDirectory()
            }.onFailure { err ->
                emitStatus(err.message ?: "Rename failed", isError = true)
            }
        }
    }

    fun requestDelete(items: List<DataFileItem>) {
        _uiState.update { it.copy(deleteTargets = items) }
    }

    fun requestDeleteSelected() {
        val items = selectedItems()
        if (items.isNotEmpty()) {
            _uiState.update { it.copy(deleteTargets = items) }
        }
    }

    fun dismissDeleteDialog() {
        _uiState.update { it.copy(deleteTargets = emptyList()) }
    }

    fun confirmDelete() {
        val targets = _uiState.value.deleteTargets
        if (targets.isEmpty()) return
        val previewItem = when (val p = _uiState.value.activePreview) {
            is ActivePreview.Image -> p.item
            is ActivePreview.Pdf -> p.item
            is ActivePreview.Text -> p.item
            ActivePreview.None -> null
        }
        val shouldClosePreview = previewItem != null && targets.any { it.id == previewItem.id }

        viewModelScope.launch {
            val res = repository.deleteItems(targets)
            res.onSuccess { count ->
                _uiState.update {
                    it.copy(
                        deleteTargets = emptyList(),
                        selectedIds = emptySet(),
                        activePreview = if (shouldClosePreview) ActivePreview.None else it.activePreview
                    )
                }
                emitStatus("PURGED $count ${if (count == 1) "NODE" else "NODES"}")
                refreshCurrentDirectory()
            }.onFailure { err ->
                _uiState.update { it.copy(deleteTargets = emptyList()) }
                emitStatus(err.message ?: "Purge failed", isError = true)
            }
        }
    }

    fun showInfo(item: DataFileItem?) {
        _uiState.update { it.copy(infoTarget = item) }
    }

    fun importExternalUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val current = _uiState.value.currentLocation ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val res = repository.importUris(uris, current)
            res.onSuccess { count ->
                emitStatus("IMPORTED $count ${if (count == 1) "FILE" else "FILES"}")
                refreshCurrentDirectory()
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false) }
                emitStatus("IMPORT ERROR: ${err.message}", isError = true)
            }
        }
    }

    fun toggleSearch(visible: Boolean) {
        _uiState.update { state ->
            val nextQuery = if (visible) state.searchQuery else ""
            state.copy(
                isSearchVisible = visible,
                searchQuery = nextQuery,
                visibleItems = applyFilterAndSort(
                    state.rawItems,
                    nextQuery,
                    state.activeFilter,
                    state.sortBy,
                    state.sortOrder
                )
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { state ->
            state.copy(
                searchQuery = query,
                visibleItems = applyFilterAndSort(
                    state.rawItems,
                    query,
                    state.activeFilter,
                    state.sortBy,
                    state.sortOrder
                )
            )
        }
    }

    fun setFilter(filter: FileFilter) {
        _uiState.update { state ->
            state.copy(
                activeFilter = filter,
                visibleItems = applyFilterAndSort(
                    state.rawItems,
                    state.searchQuery,
                    filter,
                    state.sortBy,
                    state.sortOrder
                )
            )
        }
    }

    fun setSort(sortBy: SortBy) {
        _uiState.update { state ->
            val nextOrder = if (state.sortBy == sortBy) {
                if (state.sortOrder == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC
            } else {
                SortOrder.ASC
            }
            state.copy(
                sortBy = sortBy,
                sortOrder = nextOrder,
                visibleItems = applyFilterAndSort(
                    state.rawItems,
                    state.searchQuery,
                    state.activeFilter,
                    sortBy,
                    nextOrder
                )
            )
        }
    }

    fun toggleViewMode() {
        _uiState.update { state ->
            state.copy(viewMode = if (state.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST)
        }
    }

    fun dismissStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun emitStatus(text: String, isError: Boolean = false, undoAction: (() -> Unit)? = null) {
        _uiState.update { it.copy(statusMessage = StatusMessage(text, isError, undoAction)) }
    }

    private fun selectedItems(): List<DataFileItem> {
        val ids = _uiState.value.selectedIds
        return _uiState.value.rawItems.filter { it.id in ids }
    }

    private fun applyFilterAndSort(
        items: List<DataFileItem>,
        query: String,
        filter: FileFilter,
        sortBy: SortBy,
        sortOrder: SortOrder
    ): List<DataFileItem> {
        val filtered = items.filter { item ->
            val matchesQuery = query.isBlank() || item.name.contains(query.trim(), ignoreCase = true)
            val matchesFilter = when (filter) {
                FileFilter.ALL -> true
                FileFilter.FOLDERS -> item.isDirectory
                FileFilter.IMAGES -> item.category == FileCategory.IMAGE
                FileFilter.PDF -> item.category == FileCategory.PDF
                FileFilter.TEXT -> item.category == FileCategory.TEXT
            }
            matchesQuery && matchesFilter
        }

        val comparator: Comparator<DataFileItem> = when (sortBy) {
            SortBy.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortBy.DATE -> compareBy { it.lastModified }
            SortBy.SIZE -> compareBy { it.sizeBytes }
            SortBy.TYPE -> compareBy<DataFileItem> { it.extension }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }

        val directed = if (sortOrder == SortOrder.ASC) comparator else comparator.reversed()

        // Always keep folders grouped before files
        return filtered.sortedWith(
            compareByDescending<DataFileItem> { it.isDirectory }.then(directed)
        )
    }
}
