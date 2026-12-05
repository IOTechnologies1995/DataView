package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DataFileItem
import com.example.data.DirectoryLocation
import com.example.data.FileCategory

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileListRow(
    item: DataFileItem,
    isSelected: Boolean,
    isCutPending: Boolean,
    selectedBatchCount: Int,
    dragState: CyberDragDropState,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onInfo: () -> Unit,
    onDropToFolder: (DataFileItem, DirectoryLocation) -> Unit,
    onDropToTrash: (DataFileItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val isBeingDragged = dragState.isDragging && dragState.draggedItem?.id == item.id
    val isDropTargetHovered = item.isDirectory && dragState.isTargetHovered(item.id)

    var rowRootPos by remember { mutableStateOf(Offset.Zero) }
    var handleRootPos by remember { mutableStateOf(Offset.Zero) }
    var menuExpanded by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = when {
            isDropTargetHovered -> MaterialTheme.colorScheme.primary
            isSelected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
        },
        label = "row_border"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            isDropTargetHovered -> MaterialTheme.colorScheme.primaryContainer
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        label = "row_bg"
    )
    val dropScale by animateFloatAsState(
        targetValue = if (isDropTargetHovered) 1.02f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
        label = "row_scale"
    )

    val folderLoc = item.toDirectoryLocation()
    val dropModifier = if (folderLoc != null) {
        Modifier.registerCyberDropTarget(
            state = dragState,
            id = item.id,
            label = item.name,
            kind = DropTargetKind.Folder(folderLoc)
        )
    } else {
        Modifier
    }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        border = BorderStroke(
            width = if (isDropTargetHovered || isSelected) 1.5.dp else 1.dp,
            color = borderColor
        ),
        modifier = modifier
            .fillMaxWidth()
            .scale(dropScale)
            .alpha(if (isBeingDragged) 0.35f else if (isCutPending) 0.55f else 1f)
            .onGloballyPositioned { rowRootPos = it.positionInRoot() }
            .then(dropModifier)
            .testTag("file_row_${item.name}")
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
        ) {
            // Instant 1-gesture Drag Handle (48dp touch target)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .onGloballyPositioned { handleRootPos = it.positionInRoot() }
                    .testTag("drag_handle_${item.name}")
                    .pointerInput(item.id, selectedBatchCount) {
                        detectDragGestures(
                            onDragStart = { localOffset ->
                                dragState.startDrag(
                                    item = item,
                                    initialRootPosition = handleRootPos + localOffset,
                                    selectedCount = if (isSelected) selectedBatchCount else 1
                                )
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragState.updateDragPosition(dragAmount)
                            },
                            onDragEnd = {
                                dragState.endDrag(onDropToFolder, onDropToTrash)
                            },
                            onDragCancel = {
                                dragState.cancelDrag()
                            }
                        )
                    }
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragIndicator,
                    contentDescription = stringResource(R.string.cd_drag_handle),
                    tint = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    },
                    modifier = Modifier.size(20.dp)
                )
            }

            // Thumbnail or Cyber File Icon Box
            FileThumbnailBox(
                item = item,
                isSelected = isSelected,
                isDropTargetHovered = isDropTargetHovered,
                modifier = Modifier.size(46.dp)
            )

            Spacer(Modifier.width(12.dp))

            // Name & Metadata
            Column(
                modifier = Modifier
                    .weight(1f)
                    .pointerInput(item.id, selectedBatchCount) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { localOffset ->
                                dragState.startDrag(
                                    item = item,
                                    initialRootPosition = rowRootPos + localOffset + Offset(92f, 20f),
                                    selectedCount = if (isSelected) selectedBatchCount else 1
                                )
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragState.updateDragPosition(dragAmount)
                            },
                            onDragEnd = {
                                dragState.endDrag(onDropToFolder, onDropToTrash)
                            },
                            onDragCancel = {
                                dragState.cancelDrag()
                            }
                        )
                    }
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isDropTargetHovered) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CyberTypeBadge(
                        text = categoryTag(item.category, item.extension),
                        highlighted = item.isDirectory || item.category == FileCategory.PDF || item.category == FileCategory.IMAGE
                    )
                    val meta = if (item.isDirectory) {
                        val c = item.childCount
                        if (c != null) "$c ${if (c == 1) "NODE" else "NODES"}" else "FOLDER"
                    } else {
                        formatFileSize(item.sizeBytes)
                    }
                    Text(
                        text = "$meta  //  ${formatTimestamp(item.lastModified)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Overflow Action Menu
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("item_menu_${item.name}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FileActionDropdownMenu(
                    expanded = menuExpanded,
                    onDismiss = { menuExpanded = false },
                    onCopy = onCopy,
                    onCut = onCut,
                    onRename = onRename,
                    onInfo = onInfo,
                    onDelete = onDelete
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileGridCard(
    item: DataFileItem,
    isSelected: Boolean,
    isCutPending: Boolean,
    selectedBatchCount: Int,
    dragState: CyberDragDropState,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onInfo: () -> Unit,
    onDropToFolder: (DataFileItem, DirectoryLocation) -> Unit,
    onDropToTrash: (DataFileItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val isBeingDragged = dragState.isDragging && dragState.draggedItem?.id == item.id
    val isDropTargetHovered = item.isDirectory && dragState.isTargetHovered(item.id)

    var cardRootPos by remember { mutableStateOf(Offset.Zero) }
    var handleRootPos by remember { mutableStateOf(Offset.Zero) }
    var menuExpanded by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = when {
            isDropTargetHovered -> MaterialTheme.colorScheme.primary
            isSelected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        },
        label = "grid_border"
    )
    val dropScale by animateFloatAsState(
        targetValue = if (isDropTargetHovered) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
        label = "grid_scale"
    )

    val folderLoc = item.toDirectoryLocation()
    val dropModifier = if (folderLoc != null) {
        Modifier.registerCyberDropTarget(
            state = dragState,
            id = item.id,
            label = item.name,
            kind = DropTargetKind.Folder(folderLoc)
        )
    } else {
        Modifier
    }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (isDropTargetHovered || isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(if (isDropTargetHovered || isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .scale(dropScale)
            .alpha(if (isBeingDragged) 0.35f else if (isCutPending) 0.55f else 1f)
            .onGloballyPositioned { cardRootPos = it.positionInRoot() }
            .then(dropModifier)
            .testTag("file_grid_${item.name}")
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Preview Frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.25f)
                    .background(MaterialTheme.colorScheme.background)
                    .pointerInput(item.id, selectedBatchCount) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { localOffset ->
                                dragState.startDrag(
                                    item = item,
                                    initialRootPosition = cardRootPos + localOffset,
                                    selectedCount = if (isSelected) selectedBatchCount else 1
                                )
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragState.updateDragPosition(dragAmount)
                            },
                            onDragEnd = { dragState.endDrag(onDropToFolder, onDropToTrash) },
                            onDragCancel = { dragState.cancelDrag() }
                        )
                    }
            ) {
                if (item.category == FileCategory.IMAGE && item.contentUri != null) {
                    AsyncImage(
                        model = item.localFile ?: item.contentUri,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = categoryIcon(item.category),
                            contentDescription = item.name,
                            tint = if (item.isDirectory || item.category == FileCategory.PDF) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                // Top-left drag handle pill
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(34.dp)
                        .background(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                            MaterialTheme.shapes.extraSmall
                        )
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                            MaterialTheme.shapes.extraSmall
                        )
                        .onGloballyPositioned { handleRootPos = it.positionInRoot() }
                        .pointerInput(item.id, selectedBatchCount) {
                            detectDragGestures(
                                onDragStart = { localOffset ->
                                    dragState.startDrag(
                                        item = item,
                                        initialRootPosition = handleRootPos + localOffset,
                                        selectedCount = if (isSelected) selectedBatchCount else 1
                                    )
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragState.updateDragPosition(dragAmount)
                                },
                                onDragEnd = { dragState.endDrag(onDropToFolder, onDropToTrash) },
                                onDragCancel = { dragState.cancelDrag() }
                            )
                        }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = stringResource(R.string.cd_drag_handle),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Top-right selection check or type badge
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(22.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                    ) {
                        CyberTypeBadge(
                            text = categoryTag(item.category, item.extension),
                            highlighted = true
                        )
                    }
                }

                // Top-right overflow menu
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    if (!isSelected) {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_options),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    FileActionDropdownMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        onCopy = onCopy,
                        onCut = onCut,
                        onRename = onRename,
                        onInfo = onInfo,
                        onDelete = onDelete
                    )
                }
            }

            // Bottom label bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val meta = if (item.isDirectory) {
                    val c = item.childCount
                    if (c != null) "$c NODES" else "DIRECTORY"
                } else {
                    formatFileSize(item.sizeBytes)
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun FileThumbnailBox(
    item: DataFileItem,
    isSelected: Boolean,
    isDropTargetHovered: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .background(
                if (item.isDirectory) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.background
                }
            )
            .border(
                width = 1.dp,
                color = if (isSelected || isDropTargetHovered || item.isDirectory) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                } else {
                    MaterialTheme.colorScheme.outline
                },
                shape = MaterialTheme.shapes.extraSmall
            )
    ) {
        if (item.category == FileCategory.IMAGE && item.contentUri != null) {
            AsyncImage(
                model = item.localFile ?: item.contentUri,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = categoryIcon(item.category),
                contentDescription = item.name,
                tint = when {
                    isSelected || isDropTargetHovered -> MaterialTheme.colorScheme.primary
                    item.isDirectory -> MaterialTheme.colorScheme.primary
                    item.category == FileCategory.PDF -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.secondary
                },
                modifier = Modifier.size(24.dp)
            )
        }
        if (isSelected) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.65f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun CyberTypeBadge(
    text: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                color = if (highlighted) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                shape = MaterialTheme.shapes.extraSmall
            )
            .border(
                width = 0.8.dp,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.outline
                },
                shape = MaterialTheme.shapes.extraSmall
            )
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
private fun FileActionDropdownMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onInfo: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        DropdownMenuItem(
            text = { Text("COPY", style = MaterialTheme.typography.labelMedium) },
            leadingIcon = {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            onClick = {
                onDismiss()
                onCopy()
            }
        )
        DropdownMenuItem(
            text = { Text("CUT", style = MaterialTheme.typography.labelMedium) },
            leadingIcon = {
                Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            onClick = {
                onDismiss()
                onCut()
            }
        )
        DropdownMenuItem(
            text = { Text("RENAME", style = MaterialTheme.typography.labelMedium) },
            leadingIcon = {
                Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            },
            onClick = {
                onDismiss()
                onRename()
            }
        )
        DropdownMenuItem(
            text = { Text("INSPECT", style = MaterialTheme.typography.labelMedium) },
            leadingIcon = {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            onClick = {
                onDismiss()
                onInfo()
            }
        )
        DropdownMenuItem(
            text = { Text("PURGE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground) },
            leadingIcon = {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground)
            },
            onClick = {
                onDismiss()
                onDelete()
            }
        )
    }
}
