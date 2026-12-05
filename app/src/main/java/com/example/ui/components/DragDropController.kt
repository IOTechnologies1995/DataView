package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DataFileItem
import com.example.data.DirectoryLocation
import kotlin.math.roundToInt

sealed class DropTargetKind {
    data class Folder(val location: DirectoryLocation) : DropTargetKind()
    data object Trash : DropTargetKind()
}

data class DropTargetInfo(
    val id: String,
    val label: String,
    val boundsInRoot: Rect,
    val kind: DropTargetKind
)

@Stable
class CyberDragDropState {
    var isDragging by mutableStateOf(false)
        private set
    var draggedItem by mutableStateOf<DataFileItem?>(null)
        private set
    var batchCount by mutableStateOf(1)
        private set
    var pointerInRoot by mutableStateOf(Offset.Zero)
        private set
    var hoveredTarget by mutableStateOf<DropTargetInfo?>(null)
        private set

    private val targets = mutableStateMapOf<String, DropTargetInfo>()

    fun registerTarget(id: String, label: String, bounds: Rect, kind: DropTargetKind) {
        targets[id] = DropTargetInfo(id, label, bounds, kind)
    }

    fun unregisterTarget(id: String) {
        targets.remove(id)
        if (hoveredTarget?.id == id) {
            hoveredTarget = null
        }
    }

    fun startDrag(item: DataFileItem, initialRootPosition: Offset, selectedCount: Int) {
        draggedItem = item
        batchCount = selectedCount.coerceAtLeast(1)
        pointerInRoot = initialRootPosition
        isDragging = true
        updateHoveredTarget()
    }

    fun updateDragPosition(delta: Offset) {
        if (!isDragging) return
        pointerInRoot += delta
        updateHoveredTarget()
    }

    fun endDrag(
        onDropToFolder: (DataFileItem, DirectoryLocation) -> Unit,
        onDropToTrash: (DataFileItem) -> Unit
    ) {
        val item = draggedItem
        val target = hoveredTarget
        isDragging = false
        draggedItem = null
        hoveredTarget = null

        if (item != null && target != null) {
            when (val kind = target.kind) {
                is DropTargetKind.Folder -> {
                    if (item.id != kind.location.id) {
                        onDropToFolder(item, kind.location)
                    }
                }
                DropTargetKind.Trash -> {
                    onDropToTrash(item)
                }
            }
        }
    }

    fun cancelDrag() {
        isDragging = false
        draggedItem = null
        hoveredTarget = null
    }

    fun isTargetHovered(targetId: String): Boolean = isDragging && hoveredTarget?.id == targetId

    private fun updateHoveredTarget() {
        val currentItemId = draggedItem?.id
        val pt = pointerInRoot
        // Prioritize trash zone if pointer is inside it, else matching folder/breadcrumb
        val match = targets.values
            .filter { info ->
                info.boundsInRoot.contains(pt) && info.id != currentItemId
            }
            .sortedByDescending { it.kind is DropTargetKind.Trash }
            .firstOrNull()
        hoveredTarget = match
    }
}

@Composable
fun rememberCyberDragDropState(): CyberDragDropState = remember { CyberDragDropState() }

@Composable
fun Modifier.registerCyberDropTarget(
    state: CyberDragDropState,
    id: String,
    label: String,
    kind: DropTargetKind
): Modifier {
    DisposableEffect(state, id) {
        onDispose {
            state.unregisterTarget(id)
        }
    }
    return this.onGloballyPositioned { coords ->
        state.registerTarget(
            id = id,
            label = label,
            bounds = coords.boundsInRoot(),
            kind = kind
        )
    }
}

@Composable
fun CyberDragOverlay(
    dragState: CyberDragDropState,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        // Bottom Purge / Drop-to-Delete zone while dragging
        AnimatedVisibility(
            visible = dragState.isDragging,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            val isHovered = dragState.isTargetHovered(TRASH_TARGET_ID)
            val scale by animateFloatAsState(
                targetValue = if (isHovered) 1.05f else 1f,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
                label = "trash_zone_scale"
            )
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (isHovered) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f)
                },
                border = BorderStroke(
                    width = if (isHovered) 2.dp else 1.5.dp,
                    color = if (isHovered) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.primary
                ),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .scale(scale)
                    .testTag("drop_to_delete_zone")
                    .registerCyberDropTarget(
                        state = dragState,
                        id = TRASH_TARGET_ID,
                        label = "PURGE",
                        kind = DropTargetKind.Trash
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = stringResource(R.string.drop_to_delete_label),
                        tint = if (isHovered) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (isHovered) "RELEASE TO PURGE" else stringResource(R.string.drop_to_delete_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isHovered) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Holographic floating ghost card following pointer
        val item = dragState.draggedItem
        if (dragState.isDragging && item != null) {
            val target = dragState.hoveredTarget
            val statusText = when (val k = target?.kind) {
                is DropTargetKind.Folder -> "MOVE -> ${target.label}"
                DropTargetKind.Trash -> "TARGET // PURGE"
                null -> "DRAG TO FOLDER OR PATH"
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (dragState.pointerInRoot.x - 110.dp.toPx()).roundToInt(),
                            y = (dragState.pointerInRoot.y - 76.dp.toPx()).roundToInt()
                        )
                    }
                    .width(220.dp)
            ) {
                // Live HUD Target Lock Pill
                Box(
                    modifier = Modifier
                        .background(
                            color = if (target != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
                            },
                            shape = MaterialTheme.shapes.extraSmall
                        )
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = MaterialTheme.shapes.extraSmall
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (target != null) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(6.dp))

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    shadowElevation = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = categoryIcon(item.category),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (dragState.batchCount > 1) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .background(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.shapes.extraSmall
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "+${dragState.batchCount - 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

const val TRASH_TARGET_ID = "__cyber_trash_drop_zone__"
