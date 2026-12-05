package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ClipboardMode
import com.example.data.DataFileItem
import com.example.data.DirectoryLocation
import com.example.data.FileFilter
import com.example.data.SortBy
import com.example.data.SortOrder
import com.example.data.StatusMessage
import com.example.data.StorageSource
import com.example.data.StorageTelemetry
import com.example.data.ViewMode
import com.example.ui.components.CyberDragDropState
import com.example.ui.components.CyberDragOverlay
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.DropTargetKind
import com.example.ui.components.FileGridCard
import com.example.ui.components.FileInfoDialog
import com.example.ui.components.FileListRow
import com.example.ui.components.NewFolderDialog
import com.example.ui.components.RenameDialog
import com.example.ui.components.cyberGridBackground
import com.example.ui.components.formatFileSize
import com.example.ui.components.registerCyberDropTarget
import com.example.ui.components.rememberCyberDragDropState
import com.example.viewmodel.ExplorerUiState
import kotlinx.coroutines.delay

@Composable
fun ExplorerScreen(
    uiState: ExplorerUiState,
    onSelectSource: (StorageSource) -> Unit,
    onMountFolderClick: () -> Unit,
    onUnmountSafSource: (StorageSource.SafTree) -> Unit,
    onOpenItem: (DataFileItem) -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onNavigateBreadcrumb: (Int) -> Unit,
    onNavigateUp: () -> Boolean,
    onCopyItems: (List<DataFileItem>) -> Unit,
    onCutItems: (List<DataFileItem>) -> Unit,
    onCopySelected: () -> Unit,
    onCutSelected: () -> Unit,
    onPasteHere: () -> Unit,
    onClearClipboard: () -> Unit,
    onDropToFolder: (DataFileItem, DirectoryLocation) -> Unit,
    onDropToTrash: (DataFileItem) -> Unit,
    onShowNewFolderDialog: (Boolean) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRequestRename: (DataFileItem?) -> Unit,
    onConfirmRename: (String) -> Unit,
    onRequestDelete: (List<DataFileItem>) -> Unit,
    onRequestDeleteSelected: () -> Unit,
    onDismissDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onShowInfo: (DataFileItem?) -> Unit,
    onImportPhotosClick: () -> Unit,
    onImportFilesClick: () -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSetFilter: (FileFilter) -> Unit,
    onSetSort: (SortBy) -> Unit,
    onToggleViewMode: () -> Unit,
    onDismissStatus: () -> Unit
) {
    val dragState = rememberCyberDragDropState()
    var fabMenuExpanded by remember { mutableStateOf(false) }

    // Auto-dismiss status banner after 4.5 seconds
    LaunchedEffect(uiState.statusMessage) {
        if (uiState.statusMessage != null) {
            delay(4500)
            onDismissStatus()
        }
    }

    BackHandler(enabled = uiState.canNavigateUp || uiState.isSelectionMode || uiState.isSearchVisible || fabMenuExpanded) {
        if (fabMenuExpanded) {
            fabMenuExpanded = false
        } else {
            onNavigateUp()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .cyberGridBackground(
                gridColor = MaterialTheme.colorScheme.outline,
                accentColor = MaterialTheme.colorScheme.primary
            )
    ) {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                        .statusBarsPadding()
                ) {
                    if (uiState.isSelectionMode) {
                        SelectionTopBar(
                            selectedCount = uiState.selectedIds.size,
                            onClear = onClearSelection,
                            onSelectAll = onSelectAll,
                            onCopy = onCopySelected,
                            onCut = onCutSelected,
                            onDelete = onRequestDeleteSelected
                        )
                    } else {
                        CyberHudTopBar(
                            canGoUp = uiState.canNavigateUp,
                            viewMode = uiState.viewMode,
                            sortBy = uiState.sortBy,
                            sortOrder = uiState.sortOrder,
                            onBackUp = { onNavigateUp() },
                            onToggleSearch = { onToggleSearch(!uiState.isSearchVisible) },
                            onToggleView = onToggleViewMode,
                            onSelectSort = onSetSort
                        )
                    }

                    // Storage Sources Strip
                    StorageSourceStrip(
                        sources = uiState.sources,
                        activeSource = uiState.activeSource,
                        onSelectSource = onSelectSource,
                        onMountClick = onMountFolderClick,
                        onUnmountSaf = onUnmountSafSource
                    )

                    // Real StatFs Storage Telemetry Bar
                    StorageTelemetryStrip(telemetry = uiState.telemetry)

                    // Interactive Breadcrumb Bar (also drag-drop targets!)
                    BreadcrumbDropStrip(
                        breadcrumbs = uiState.breadcrumbs,
                        dragState = dragState,
                        onNavigate = onNavigateBreadcrumb
                    )

                    // Search bar (expandable)
                    AnimatedVisibility(
                        visible = uiState.isSearchVisible,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.search_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            trailingIcon = {
                                IconButton(onClick = { onToggleSearch(false) }) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                cursorColor = MaterialTheme.colorScheme.primary,
                                focusedContainerColor = MaterialTheme.colorScheme.background,
                                unfocusedContainerColor = MaterialTheme.colorScheme.background
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("search_input")
                        )
                    }

                    // Filter Chips Row
                    FilterChipRow(
                        activeFilter = uiState.activeFilter,
                        onSelectFilter = onSetFilter
                    )

                    // Bottom neon hairline
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    )
                }
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    // Status Toast Banner
                    AnimatedVisibility(
                        visible = uiState.statusMessage != null && !dragState.isDragging,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        uiState.statusMessage?.let { msg ->
                            CyberStatusBanner(
                                message = msg,
                                onDismiss = onDismissStatus
                            )
                        }
                    }

                    // Clipboard Dock (COPY / CUT -> PASTE HERE)
                    AnimatedVisibility(
                        visible = uiState.clipboard != null && !dragState.isDragging,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        uiState.clipboard?.let { clip ->
                            CyberClipboardDock(
                                mode = clip.mode,
                                itemCount = clip.items.size,
                                onPaste = onPasteHere,
                                onClear = onClearClipboard
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (!dragState.isDragging) {
                    CyberActionFabCluster(
                        expanded = fabMenuExpanded,
                        onToggle = { fabMenuExpanded = !fabMenuExpanded },
                        onNewFolder = {
                            fabMenuExpanded = false
                            onShowNewFolderDialog(true)
                        },
                        onImportPhoto = {
                            fabMenuExpanded = false
                            onImportPhotosClick()
                        },
                        onImportFiles = {
                            fabMenuExpanded = false
                            onImportFilesClick()
                        }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when {
                    uiState.isLoading -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "SCANNING SECTOR...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    uiState.visibleItems.isEmpty() -> {
                        CyberEmptySector(
                            isFiltered = uiState.searchQuery.isNotBlank() || uiState.activeFilter != FileFilter.ALL,
                            onCreateFolder = { onShowNewFolderDialog(true) },
                            onMountFolder = onMountFolderClick,
                            onResetFilters = {
                                onSetFilter(FileFilter.ALL)
                                onToggleSearch(false)
                            }
                        )
                    }

                    uiState.viewMode == ViewMode.LIST -> {
                        val cutIds = if (uiState.clipboard?.mode == ClipboardMode.CUT) {
                            uiState.clipboard.items.map { it.id }.toSet()
                        } else emptySet()

                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 10.dp,
                                bottom = 104.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("file_list")
                        ) {
                            items(uiState.visibleItems, key = { it.id }) { item ->
                                FileListRow(
                                    item = item,
                                    isSelected = item.id in uiState.selectedIds,
                                    isCutPending = item.id in cutIds,
                                    selectedBatchCount = uiState.selectedIds.size,
                                    dragState = dragState,
                                    onClick = { onOpenItem(item) },
                                    onLongClick = { onToggleSelection(item.id) },
                                    onCopy = { onCopyItems(listOf(item)) },
                                    onCut = { onCutItems(listOf(item)) },
                                    onRename = { onRequestRename(item) },
                                    onDelete = { onRequestDelete(listOf(item)) },
                                    onInfo = { onShowInfo(item) },
                                    onDropToFolder = onDropToFolder,
                                    onDropToTrash = onDropToTrash
                                )
                            }
                        }
                    }

                    else -> {
                        val cutIds = if (uiState.clipboard?.mode == ClipboardMode.CUT) {
                            uiState.clipboard.items.map { it.id }.toSet()
                        } else emptySet()

                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 152.dp),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 10.dp,
                                bottom = 104.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("file_grid")
                        ) {
                            items(uiState.visibleItems, key = { it.id }) { item ->
                                FileGridCard(
                                    item = item,
                                    isSelected = item.id in uiState.selectedIds,
                                    isCutPending = item.id in cutIds,
                                    selectedBatchCount = uiState.selectedIds.size,
                                    dragState = dragState,
                                    onClick = { onOpenItem(item) },
                                    onLongClick = { onToggleSelection(item.id) },
                                    onCopy = { onCopyItems(listOf(item)) },
                                    onCut = { onCutItems(listOf(item)) },
                                    onRename = { onRequestRename(item) },
                                    onDelete = { onRequestDelete(listOf(item)) },
                                    onInfo = { onShowInfo(item) },
                                    onDropToFolder = onDropToFolder,
                                    onDropToTrash = onDropToTrash
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top-level Holographic Drag-and-Drop Overlay & Purge Dock
        CyberDragOverlay(dragState = dragState)

        // Modals
        if (uiState.showNewFolderDialog) {
            NewFolderDialog(
                onDismiss = { onShowNewFolderDialog(false) },
                onCreate = onCreateFolder
            )
        }
        uiState.renameTarget?.let { target ->
            RenameDialog(
                item = target,
                onDismiss = { onRequestRename(null) },
                onConfirm = onConfirmRename
            )
        }
        if (uiState.deleteTargets.isNotEmpty()) {
            DeleteConfirmDialog(
                targets = uiState.deleteTargets,
                onDismiss = onDismissDelete,
                onConfirm = onConfirmDelete
            )
        }
        uiState.infoTarget?.let { target ->
            FileInfoDialog(
                item = target,
                onDismiss = { onShowInfo(null) },
                onCopy = { onCopyItems(listOf(target)) },
                onCut = { onCutItems(listOf(target)) },
                onDelete = { onRequestDelete(listOf(target)) }
            )
        }
    }
}

@Composable
private fun CyberHudTopBar(
    canGoUp: Boolean,
    viewMode: ViewMode,
    sortBy: SortBy,
    sortOrder: SortOrder,
    onBackUp: () -> Unit,
    onToggleSearch: () -> Unit,
    onToggleView: () -> Unit,
    onSelectSort: (SortBy) -> Unit
) {
    var sortMenuOpen by remember { mutableStateOf(false) }
    val pulse = rememberInfiniteTransition(label = "status_pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulse_alpha"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        if (canGoUp) {
            IconButton(
                onClick = onBackUp,
                modifier = Modifier.testTag("nav_up_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        Column(modifier = Modifier.weight(1f).padding(start = if (canGoUp) 2.dp else 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(dotAlpha)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Text(
                text = "SYS // DRAG-DROP FILE TERMINAL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
            )
        }

        IconButton(
            onClick = onToggleSearch,
            modifier = Modifier.testTag("search_toggle_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.cd_search),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }

        IconButton(
            onClick = onToggleView,
            modifier = Modifier.testTag("view_mode_toggle_button")
        ) {
            Icon(
                imageVector = if (viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                contentDescription = stringResource(R.string.cd_toggle_view),
                tint = MaterialTheme.colorScheme.primary
            )
        }

        Box {
            IconButton(
                onClick = { sortMenuOpen = true },
                modifier = Modifier.testTag("sort_menu_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = stringResource(R.string.cd_sort),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            DropdownMenu(
                expanded = sortMenuOpen,
                onDismissRequest = { sortMenuOpen = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                SortBy.entries.forEach { option ->
                    val isCurrent = sortBy == option
                    val arrow = if (isCurrent) {
                        if (sortOrder == SortOrder.ASC) " ▲" else " ▼"
                    } else ""
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "${option.label}$arrow",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        onClick = {
                            sortMenuOpen = false
                            onSelectSort(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionTopBar(
    selectedCount: Int,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        IconButton(onClick = onClear, modifier = Modifier.testTag("clear_selection_button")) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_clear_selection),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = "$selectedCount SELECTED",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onSelectAll, modifier = Modifier.testTag("select_all_button")) {
            Icon(
                Icons.Rounded.SelectAll,
                contentDescription = stringResource(R.string.cd_select_all),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        IconButton(onClick = onCopy, modifier = Modifier.testTag("selection_copy_button")) {
            Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = stringResource(R.string.copy),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        IconButton(onClick = onCut, modifier = Modifier.testTag("selection_cut_button")) {
            Icon(
                Icons.Rounded.ContentCut,
                contentDescription = stringResource(R.string.cut),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.testTag("selection_delete_button")) {
            Icon(
                Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.delete),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun StorageSourceStrip(
    sources: List<StorageSource>,
    activeSource: StorageSource?,
    onSelectSource: (StorageSource) -> Unit,
    onMountClick: () -> Unit,
    onUnmountSaf: (StorageSource.SafTree) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        sources.forEach { source ->
            val selected = source.id == activeSource?.id
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .clickable { onSelectSource(source) }
                    .testTag("source_chip_${source.label}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = source.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    if (source is StorageSource.SafTree) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Unmount ${source.label}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { onUnmountSaf(source) }
                        )
                    }
                }
            }
        }

        // Mount external Android device directory via SAF
        Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
            modifier = Modifier
                .clickable(onClick = onMountClick)
                .testTag("mount_folder_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = stringResource(R.string.cd_mount_folder),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "+ ${stringResource(R.string.mount_folder_label)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun StorageTelemetryStrip(telemetry: StorageTelemetry) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "STORAGE // ${formatFileSize(telemetry.usedBytes)} / ${formatFileSize(telemetry.totalBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${telemetry.currentFolderItemCount} NODES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(telemetry.usedFraction.coerceIn(0.04f, 1f))
                    .height(3.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun BreadcrumbDropStrip(
    breadcrumbs: List<DirectoryLocation>,
    dragState: CyberDragDropState,
    onNavigate: (Int) -> Unit
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(breadcrumbs.size) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        breadcrumbs.forEachIndexed { index, loc ->
            val isCurrent = index == breadcrumbs.lastIndex
            val dropTargetId = "crumb_${loc.id}"
            val isDropHovered = !isCurrent && dragState.isTargetHovered(dropTargetId)

            val dropMod = if (!isCurrent) {
                Modifier.registerCyberDropTarget(
                    state = dragState,
                    id = dropTargetId,
                    label = loc.name,
                    kind = DropTargetKind.Folder(loc)
                )
            } else {
                Modifier
            }

            Box(
                modifier = dropMod
                    .background(
                        color = when {
                            isDropHovered -> MaterialTheme.colorScheme.primary
                            isCurrent -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainer
                        },
                        shape = MaterialTheme.shapes.extraSmall
                    )
                    .border(
                        width = 1.dp,
                        color = if (isCurrent || isDropHovered) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        shape = MaterialTheme.shapes.extraSmall
                    )
                    .clickable(enabled = !isCurrent) { onNavigate(index) }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
                    .testTag("breadcrumb_$index")
            ) {
                Text(
                    text = loc.name.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isDropHovered -> MaterialTheme.colorScheme.onPrimary
                        isCurrent -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isCurrent) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun FilterChipRow(
    activeFilter: FileFilter,
    onSelectFilter: (FileFilter) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, bottom = 8.dp)
    ) {
        FileFilter.entries.forEach { filter ->
            val selected = filter == activeFilter
            Box(
                modifier = Modifier
                    .background(
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
                        shape = MaterialTheme.shapes.extraSmall
                    )
                    .border(
                        width = 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = MaterialTheme.shapes.extraSmall
                    )
                    .clickable { onSelectFilter(filter) }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("filter_${filter.name.lowercase()}")
            ) {
                Text(
                    text = filter.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CyberClipboardDock(
    mode: ClipboardMode,
    itemCount: Int,
    onPaste: () -> Unit,
    onClear: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        shape = MaterialTheme.shapes.small,
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("clipboard_dock")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = if (mode == ClipboardMode.COPY) Icons.Rounded.ContentCopy else Icons.Rounded.ContentCut,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (mode == ClipboardMode.COPY) "CLIPBOARD // COPY" else "CLIPBOARD // CUT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "$itemCount ${if (itemCount == 1) "NODE READY" else "NODES READY"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Button(
                onClick = onPaste,
                shape = MaterialTheme.shapes.extraSmall,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("paste_here_button")
            ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.paste), style = MaterialTheme.typography.labelMedium)
            }
            IconButton(
                onClick = onClear,
                modifier = Modifier.testTag("clear_clipboard_button")
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cancel),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CyberStatusBanner(
    message: StatusMessage,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (message.isError) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.primary
        ),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("status_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.labelMedium,
                color = if (message.isError) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (message.undoAction != null) {
                TextButton(
                    onClick = {
                        message.undoAction.invoke()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("undo_move_button")
                ) {
                    Text(
                        text = "UNDO",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }
    }
}

@Composable
private fun CyberActionFabCluster(
    expanded: Boolean,
    onToggle: () -> Unit,
    onNewFolder: () -> Unit,
    onImportPhoto: () -> Unit,
    onImportFiles: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FabMiniAction(
                    label = stringResource(R.string.import_files),
                    icon = Icons.Rounded.UploadFile,
                    tag = "fab_import_files",
                    onClick = onImportFiles
                )
                FabMiniAction(
                    label = stringResource(R.string.import_photo),
                    icon = Icons.Rounded.Image,
                    tag = "fab_import_photo",
                    onClick = onImportPhoto
                )
                FabMiniAction(
                    label = "NEW FOLDER",
                    icon = Icons.Rounded.CreateNewFolder,
                    tag = "fab_new_folder",
                    onClick = onNewFolder
                )
            }
        }

        FloatingActionButton(
            onClick = onToggle,
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.testTag("primary_fab")
        ) {
            Icon(
                imageVector = if (expanded) Icons.Rounded.Close else Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_fab_menu),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun FabMiniAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        SmallFloatingActionButton(
            onClick = onClick,
            shape = MaterialTheme.shapes.small,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag(tag)
        ) {
            Icon(icon, contentDescription = label)
        }
    }
}

@Composable
private fun CyberEmptySector(
    isFiltered: Boolean,
    onCreateFolder: () -> Unit,
    onMountFolder: () -> Unit,
    onResetFilters: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (isFiltered) "NO MATCHING NODES" else stringResource(R.string.empty_folder_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isFiltered) {
                        "Clear search or category filter to inspect all files in this directory."
                    } else {
                        stringResource(R.string.empty_folder_subtitle)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(18.dp))
                if (isFiltered) {
                    Button(
                        onClick = onResetFilters,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("RESET FILTERS", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onCreateFolder,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("NEW FOLDER", style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(onClick = onMountFolder) {
                            Text("MOUNT DEVICE DIR", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
