package com.example.data

import android.net.Uri
import java.io.File

sealed class StorageSource {
    abstract val id: String
    abstract val label: String

    data class LocalVault(
        val rootDir: File,
        override val label: String = "LOCAL VAULT"
    ) : StorageSource() {
        override val id: String = "local_vault"
    }

    data class DeviceVolume(val rootDir: File, override val label: String) : StorageSource() {
        override val id: String = "volume_${rootDir.absolutePath}"
    }

    data class SafTree(
        val treeUri: Uri,
        override val label: String
    ) : StorageSource() {
        override val id: String = "saf_${treeUri}"
    }
}

enum class FileCategory {
    FOLDER,
    IMAGE,
    PDF,
    TEXT,
    ARCHIVE,
    AUDIO,
    VIDEO,
    OTHER
}

data class DataFileItem(
    val id: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val mimeType: String,
    val category: FileCategory,
    val childCount: Int? = null,
    val localFile: File? = null,
    val contentUri: Uri? = null,
    val treeUri: Uri? = null,
    val documentId: String? = null
) {
    val extension: String
        get() = if (isDirectory) "" else name.substringAfterLast('.', "").lowercase()

    fun toDirectoryLocation(): DirectoryLocation? {
        if (!isDirectory) return null
        return DirectoryLocation(
            id = id,
            name = name,
            localDir = localFile,
            treeUri = treeUri,
            documentId = documentId
        )
    }
}

data class DirectoryLocation(
    val id: String,
    val name: String,
    val localDir: File? = null,
    val treeUri: Uri? = null,
    val documentId: String? = null
) {
    val isLocal: Boolean get() = localDir != null
}

enum class ClipboardMode {
    COPY,
    CUT
}

data class FileClipboard(
    val items: List<DataFileItem>,
    val mode: ClipboardMode,
    val sourceDirId: String
)

enum class SortBy(val label: String) {
    NAME("NAME"),
    DATE("DATE"),
    SIZE("SIZE"),
    TYPE("TYPE")
}

enum class SortOrder {
    ASC,
    DESC
}

enum class ViewMode {
    LIST,
    GRID
}

enum class FileFilter(val label: String) {
    ALL("ALL"),
    FOLDERS("DIRS"),
    IMAGES("IMG"),
    PDF("PDF"),
    TEXT("TXT")
}

data class StorageTelemetry(
    val usedBytes: Long = 0L,
    val totalBytes: Long = 1L,
    val freeBytes: Long = 0L,
    val currentFolderItemCount: Int = 0
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class LocalMoveUndo(
    val movedFile: File,
    val originalParentDir: File,
    val originalName: String
)

sealed class ActivePreview {
    data object None : ActivePreview()
    data class Image(
        val item: DataFileItem,
        val siblingImages: List<DataFileItem>,
        val currentIndex: Int
    ) : ActivePreview()
    data class Pdf(val item: DataFileItem) : ActivePreview()
    data class Text(val item: DataFileItem, val content: String) : ActivePreview()
}

data class StatusMessage(
    val text: String,
    val isError: Boolean = false,
    val undoAction: (() -> Unit)? = null
)
