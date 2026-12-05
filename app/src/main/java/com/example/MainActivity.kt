package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ActivePreview
import com.example.data.ClipboardMode
import com.example.ui.screens.ExplorerScreen
import com.example.ui.screens.ImagePreviewScreen
import com.example.ui.screens.PdfPreviewScreen
import com.example.ui.screens.TextPreviewScreen
import com.example.ui.theme.DataTheme
import com.example.viewmodel.ExplorerViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            DataTheme {
                DataFileManagerApp()
            }
        }
    }
}

@Composable
private fun DataFileManagerApp(
    viewModel: ExplorerViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Zero-permission Storage Access Framework directory picker
    val mountFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.onSafTreeMounted(uri)
        }
    }

    // Zero-permission Android Photo Picker for importing images
    val importPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importExternalUris(uris)
        }
    }

    // Zero-permission SAF document picker for importing PDFs / arbitrary files
    val importFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importExternalUris(uris)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ExplorerScreen(
            uiState = uiState,
            onSelectSource = viewModel::selectSource,
            onMountFolderClick = { mountFolderLauncher.launch(null) },
            onUnmountSafSource = viewModel::unmountSafSource,
            onOpenItem = viewModel::openItem,
            onToggleSelection = viewModel::toggleSelection,
            onSelectAll = viewModel::selectAllVisible,
            onClearSelection = viewModel::clearSelection,
            onNavigateBreadcrumb = viewModel::navigateToBreadcrumb,
            onNavigateUp = viewModel::navigateUp,
            onCopyItems = { items -> viewModel.setClipboard(items, ClipboardMode.COPY) },
            onCutItems = { items -> viewModel.setClipboard(items, ClipboardMode.CUT) },
            onCopySelected = viewModel::copySelected,
            onCutSelected = viewModel::cutSelected,
            onPasteHere = viewModel::pasteClipboardHere,
            onClearClipboard = viewModel::clearClipboard,
            onDropToFolder = viewModel::handleDragDropToFolder,
            onDropToTrash = viewModel::requestDragDropDelete,
            onShowNewFolderDialog = viewModel::showNewFolderDialog,
            onCreateFolder = viewModel::createNewFolder,
            onRequestRename = viewModel::requestRename,
            onConfirmRename = viewModel::confirmRename,
            onRequestDelete = viewModel::requestDelete,
            onRequestDeleteSelected = viewModel::requestDeleteSelected,
            onDismissDelete = viewModel::dismissDeleteDialog,
            onConfirmDelete = viewModel::confirmDelete,
            onShowInfo = viewModel::showInfo,
            onImportPhotosClick = {
                importPhotoLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onImportFilesClick = {
                importFilesLauncher.launch(arrayOf("*/*"))
            },
            onToggleSearch = viewModel::toggleSearch,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onSetFilter = viewModel::setFilter,
            onSetSort = viewModel::setSort,
            onToggleViewMode = viewModel::toggleViewMode,
            onDismissStatus = viewModel::dismissStatus
        )

        // Full-Screen Image, PDF, and Text Previews
        AnimatedVisibility(
            visible = uiState.activePreview !is ActivePreview.None,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            when (val preview = uiState.activePreview) {
                is ActivePreview.Image -> ImagePreviewScreen(
                    preview = preview,
                    onClose = viewModel::closePreview,
                    onSwitchImage = viewModel::switchPreviewImage,
                    onCopy = { item ->
                        viewModel.setClipboard(listOf(item), ClipboardMode.COPY)
                        viewModel.closePreview()
                    },
                    onCut = { item ->
                        viewModel.setClipboard(listOf(item), ClipboardMode.CUT)
                        viewModel.closePreview()
                    },
                    onDelete = { item -> viewModel.requestDelete(listOf(item)) }
                )

                is ActivePreview.Pdf -> PdfPreviewScreen(
                    preview = preview,
                    onClose = viewModel::closePreview,
                    onCopy = { item ->
                        viewModel.setClipboard(listOf(item), ClipboardMode.COPY)
                        viewModel.closePreview()
                    },
                    onCut = { item ->
                        viewModel.setClipboard(listOf(item), ClipboardMode.CUT)
                        viewModel.closePreview()
                    },
                    onDelete = { item -> viewModel.requestDelete(listOf(item)) }
                )

                is ActivePreview.Text -> TextPreviewScreen(
                    preview = preview,
                    onClose = viewModel::closePreview,
                    onCopy = { item ->
                        viewModel.setClipboard(listOf(item), ClipboardMode.COPY)
                        viewModel.closePreview()
                    },
                    onCut = { item ->
                        viewModel.setClipboard(listOf(item), ClipboardMode.CUT)
                        viewModel.closePreview()
                    },
                    onDelete = { item -> viewModel.requestDelete(listOf(item)) }
                )

                ActivePreview.None -> Unit
            }
        }
    }
}
