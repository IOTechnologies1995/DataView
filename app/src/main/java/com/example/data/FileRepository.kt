package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

class FileRepository(private val context: Context) {

    fun getLocalVaultRoot(): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        val vault = File(base, "DATA_VAULT")
        if (!vault.exists()) {
            vault.mkdirs()
        }
        return vault
    }

    suspend fun ensureStarterWorkspace() = withContext(Dispatchers.IO) {
        val marker = File(context.filesDir, ".data_workspace_v1_ready")
        val vaultRoot = getLocalVaultRoot()
        if (marker.exists()) return@withContext

        val blueprintsDir = File(vaultRoot, "Blueprints").apply { mkdirs() }
        val documentsDir = File(vaultRoot, "Documents").apply { mkdirs() }
        val visualsDir = File(vaultRoot, "Visuals").apply { mkdirs() }
        val logsDir = File(vaultRoot, "Logs").apply { mkdirs() }

        // Export bundled cyberpunk artwork into real files inside the vault so image preview works immediately
        exportDrawableToFile(
            drawableResId = R.drawable.img_cyber_blueprint_1796494713959,
            targetFile = File(blueprintsDir, "Data_Vault_Omega.jpg")
        )
        exportDrawableToFile(
            drawableResId = R.drawable.img_neural_core_1796494712772,
            targetFile = File(visualsDir, "Neural_Core_V4.jpg")
        )
        generateCyberGridPng(File(visualsDir, "Sector_07_Map.png"))

        // Generate real multi-page PDF documents using Android PdfDocument
        generateManualPdf(File(documentsDir, "DATA_System_Manual.pdf"))
        generateTelemetryPdf(File(documentsDir, "Sector_09_Report.pdf"))

        // Create real text/log files
        File(vaultRoot, "README_DATA.txt").writeText(
            """
            ================================================
            DATA // ANDROID FILE SYSTEM TERMINAL v1.0
            ================================================

            ACTIVE CAPABILITIES:
            [01] IMAGE PREVIEW    : Tap any .jpg / .png / .webp file
                                    Pinch-to-zoom, pan, swipe siblings
            [02] PDF PREVIEW      : Tap any .pdf document
                                    Native multi-page PdfRenderer viewer
            [03] DRAG & DROP      : Drag any file using its grip handle
                                    or long-press drag into any folder,
                                    breadcrumb path, or bottom purge zone
            [04] CLIPBOARD OPS    : Copy, Cut, Paste across directories
                                    and mounted device folders
            [05] DIRECTORY OPS    : Create folders, Rename, Purge, Search
            [06] DEVICE MOUNTING  : Tap +MOUNT to connect any real Android
                                    storage folder via Storage Access Framework
            """.trimIndent()
        )

        File(logsDir, "boot_sequence.log").writeText(
            """
            [00:00.012] KERNEL_IO   :: Mounting LOCAL VAULT
            [00:00.044] PDF_ENGINE  :: Android PdfRenderer ONLINE
            [00:00.068] IMG_DECODER :: Coil Hardware Pipeline READY
            [00:00.091] DRAG_BUS    :: Pointer Drop-Target Matrix ARMED
            [00:00.115] SAF_BRIDGE  :: Storage Access Framework STANDBY
            [00:00.140] STATUS      :: ALL SYSTEMS NOMINAL
            """.trimIndent()
        )

        marker.writeText("ready")
    }

    fun getRootLocation(source: StorageSource): DirectoryLocation {
        return when (source) {
            is StorageSource.LocalVault -> DirectoryLocation(
                id = source.rootDir.absolutePath,
                name = "ROOT",
                localDir = source.rootDir
            )
            is StorageSource.DeviceVolume -> DirectoryLocation(source.rootDir.absolutePath, source.label, localDir = source.rootDir)
            is StorageSource.SafTree -> {
                val docId = DocumentsContract.getTreeDocumentId(source.treeUri)
                DirectoryLocation(
                    id = "${source.treeUri}|$docId",
                    name = source.label,
                    treeUri = source.treeUri,
                    documentId = docId
                )
            }
        }
    }

    fun discoverDeviceSources(): List<StorageSource.DeviceVolume> {
        if (android.os.Build.VERSION.SDK_INT < 30 || !android.os.Environment.isExternalStorageManager()) return emptyList()
        val manager = context.getSystemService(android.os.storage.StorageManager::class.java)
        return manager.storageVolumes.mapNotNull { volume ->
            if (volume.state != android.os.Environment.MEDIA_MOUNTED && volume.state != android.os.Environment.MEDIA_MOUNTED_READ_ONLY) return@mapNotNull null
            val root = volume.directory ?: return@mapNotNull null
            if (!root.canRead()) return@mapNotNull null
            StorageSource.DeviceVolume(root, if (volume.isPrimary) "INTERNAL STORAGE" else volume.getDescription(context))
        }.distinctBy { it.id }
    }

    fun loadMountedSafSources(): List<StorageSource.SafTree> {
        return context.contentResolver.persistedUriPermissions
            .filter { it.isReadPermission }
            .mapNotNull { perm ->
                val uri = perm.uri
                if (DocumentsContract.isTreeUri(uri)) {
                    val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
                    val cleanName = docId
                        ?.substringAfterLast(':')
                        ?.substringAfterLast('/')
                        ?.takeIf { it.isNotBlank() }
                        ?.uppercase()
                        ?: "DEVICE DIR"
                    StorageSource.SafTree(treeUri = uri, label = cleanName)
                } else {
                    null
                }
            }
            .distinctBy { it.treeUri.toString() }
    }

    fun persistSafTreePermission(treeUri: Uri): StorageSource.SafTree {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        val cleanName = docId
            ?.substringAfterLast(':')
            ?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
            ?.uppercase()
            ?: "DEVICE DIR"
        return StorageSource.SafTree(treeUri = treeUri, label = cleanName)
    }

    fun releaseSafTreePermission(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.releasePersistableUriPermission(treeUri, flags)
        }
    }

    suspend fun listDirectory(location: DirectoryLocation): List<DataFileItem> = withContext(Dispatchers.IO) {
        if (location.localDir != null) {
            listLocalDirectory(location.localDir)
        } else if (location.treeUri != null && location.documentId != null) {
            listSafDirectory(location.treeUri, location.documentId)
        } else {
            emptyList()
        }
    }

    private fun listLocalDirectory(dir: File): List<DataFileItem> {
        val children = dir.listFiles() ?: return emptyList()
        return children
            .filter { !it.name.startsWith(".") }
            .map { file ->
                val isDir = file.isDirectory
                val mime = if (isDir) DocumentsContract.Document.MIME_TYPE_DIR else guessMimeType(file.name)
                val count = if (isDir) file.listFiles()?.count { !it.name.startsWith(".") } ?: 0 else null
                DataFileItem(
                    id = file.absolutePath,
                    name = file.name,
                    isDirectory = isDir,
                    sizeBytes = if (isDir) 0L else file.length(),
                    lastModified = file.lastModified(),
                    mimeType = mime,
                    category = categorize(isDir, file.name, mime),
                    childCount = count,
                    localFile = file,
                    contentUri = Uri.fromFile(file)
                )
            }
    }

    private fun listSafDirectory(treeUri: Uri, parentDocId: String, strict: Boolean = false): List<DataFileItem> {
        val results = mutableListOf<DataFileItem>()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "Unnamed" else "Unnamed"
                    if (!strict && name.startsWith(".")) continue
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "application/octet-stream" else "application/octet-stream"
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                    results.add(
                        DataFileItem(
                            id = "$treeUri|$docId",
                            name = name,
                            isDirectory = isDir,
                            sizeBytes = if (isDir) 0L else size,
                            lastModified = modified,
                            mimeType = mime,
                            category = categorize(isDir, name, mime),
                            childCount = null,
                            localFile = null,
                            contentUri = docUri,
                            treeUri = treeUri,
                            documentId = docId
                        )
                    )
                }
            } ?: throw java.io.IOException("Missing directory cursor")
        }.onFailure { if (strict) throw it }
        return results
    }

    suspend fun createFolder(parent: DirectoryLocation, rawName: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanName = rawName.trim()
        if (cleanName.isEmpty() || cleanName.contains('/') || cleanName.contains('\\') || cleanName == "." || cleanName == "..") {
            return@withContext Result.failure(IllegalArgumentException("Invalid directory name"))
        }
        runCatching {
            if (parent.localDir != null) {
                requireSafePath(parent.localDir)
                val target = File(parent.localDir, cleanName)
                if (target.exists()) throw IllegalStateException("Directory already exists")
                if (!target.mkdir()) throw IllegalStateException("Could not create directory")
                cleanName
            } else if (parent.treeUri != null && parent.documentId != null) {
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(parent.treeUri, parent.documentId)
                val created = DocumentsContract.createDocument(
                    context.contentResolver,
                    parentUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    cleanName
                ) ?: throw IllegalStateException("Storage provider rejected folder creation")
                created.lastPathSegment ?: cleanName
            } else {
                throw IllegalStateException("Invalid parent location")
            }
        }
    }

    suspend fun deleteItems(items: List<DataFileItem>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var deletedCount = 0
            for (item in items) {
                val success = if (item.localFile != null) {
                    requireSafePath(item.localFile)
                    item.localFile.deleteRecursively()
                } else if (item.contentUri != null) {
                    DocumentsContract.deleteDocument(context.contentResolver, item.contentUri)
                } else {
                    false
                }
                if (success) deletedCount++
            }
            if (deletedCount == 0 && items.isNotEmpty()) {
                throw IllegalStateException("Unable to purge selected items")
            }
            deletedCount
        }
    }

    suspend fun renameItem(item: DataFileItem, rawNewName: String): Result<String> = withContext(Dispatchers.IO) {
        val newName = rawNewName.trim()
        if (newName.isEmpty() || newName.contains('/') || newName.contains('\\')) {
            return@withContext Result.failure(IllegalArgumentException("Invalid name"))
        }
        runCatching {
            if (item.localFile != null) {
                requireSafePath(item.localFile)
                val parent = item.localFile.parentFile ?: throw IllegalStateException("Missing parent")
                val target = File(parent, newName)
                if (target.exists()) throw IllegalStateException("Name already in use")
                if (!item.localFile.renameTo(target)) throw IllegalStateException("Rename failed")
                newName
            } else if (item.contentUri != null) {
                val renamed = DocumentsContract.renameDocument(context.contentResolver, item.contentUri, newName)
                    ?: throw IllegalStateException("Provider rejected rename")
                renamed.lastPathSegment ?: newName
            } else {
                throw IllegalStateException("Unsupported file handle")
            }
        }
    }

    suspend fun pasteItems(
        clipboard: FileClipboard,
        destination: DirectoryLocation
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var processed = 0
            for (item in clipboard.items) {
                item.localFile?.let(::requireSafePath)
                destination.localDir?.let(::requireSafePath)
                if (isMovingIntoSelfOrDescendant(item, destination)) {
                    throw IllegalStateException("Cannot place folder '${item.name}' inside itself")
                }
                when (clipboard.mode) {
                    ClipboardMode.COPY -> {
                        copyItemToDestination(item, destination)
                        processed++
                    }
                    ClipboardMode.CUT -> {
                        if (item.localFile != null && destination.localDir != null) {
                            if (item.localFile.parentFile?.canonicalPath == destination.localDir.canonicalPath) {
                                // Already in destination
                                continue
                            }
                            val target = uniqueLocalTarget(destination.localDir, item.name)
                            if (!item.localFile.renameTo(target)) {
                                copyLocalRecursive(item.localFile, target)
                                if (!item.localFile.deleteRecursively()) throw java.io.IOException("Source deletion incomplete")
                            }
                            processed++
                        } else {
                            copyItemToDestination(item, destination)
                            deleteItems(listOf(item)).getOrThrow()
                            processed++
                        }
                    }
                }
            }
            processed
        }
    }

    suspend fun moveItemsDirect(
        items: List<DataFileItem>,
        destination: DirectoryLocation
    ): Result<Pair<Int, List<LocalMoveUndo>>> = withContext(Dispatchers.IO) {
        runCatching {
            var movedCount = 0
            val undoRecords = mutableListOf<LocalMoveUndo>()
            for (item in items) {
                item.localFile?.let(::requireSafePath)
                destination.localDir?.let(::requireSafePath)
                if (isMovingIntoSelfOrDescendant(item, destination)) {
                    continue
                }
                if (item.localFile != null && destination.localDir != null) {
                    val srcParent = item.localFile.parentFile ?: continue
                    if (srcParent.canonicalPath == destination.localDir.canonicalPath) {
                        continue
                    }
                    val target = uniqueLocalTarget(destination.localDir, item.name)
                    val renamed = item.localFile.renameTo(target)
                    if (!renamed) {
                        copyLocalRecursive(item.localFile, target)
                        if (!item.localFile.deleteRecursively()) throw java.io.IOException("Source deletion incomplete")
                    }
                    undoRecords.add(
                        LocalMoveUndo(
                            movedFile = target,
                            originalParentDir = srcParent,
                            originalName = item.name
                        )
                    )
                    movedCount++
                } else {
                    if (item.treeUri != null && destination.treeUri != null &&
                        item.documentId == destination.documentId
                    ) {
                        continue
                    }
                    copyItemToDestination(item, destination)
                    deleteItems(listOf(item)).getOrThrow()
                    movedCount++
                }
            }
            movedCount to undoRecords
        }
    }

    suspend fun undoLocalMoves(records: List<LocalMoveUndo>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var restored = 0
            for (rec in records) {
                if (!rec.movedFile.exists()) continue
                val restoreTarget = uniqueLocalTarget(rec.originalParentDir, rec.originalName)
                if (rec.movedFile.renameTo(restoreTarget)) {
                    restored++
                } else {
                    copyLocalRecursive(rec.movedFile, restoreTarget)
                    if (!rec.movedFile.deleteRecursively()) throw java.io.IOException("Source deletion incomplete")
                    restored++
                }
            }
            restored
        }
    }

    suspend fun importUris(
        uris: List<Uri>,
        destination: DirectoryLocation
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var imported = 0
            for (uri in uris) {
                val displayName = queryDisplayName(uri) ?: "imported_${System.currentTimeMillis()}"
                val mime = context.contentResolver.getType(uri) ?: guessMimeType(displayName)
                val finalName = if (displayName.contains('.')) {
                    displayName
                } else {
                    val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                    if (ext != null) "$displayName.$ext" else displayName
                }

                if (destination.localDir != null) {
                    requireSafePath(destination.localDir)
                    val target = uniqueLocalTarget(destination.localDir, finalName)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(target).use { output ->
                            input.copyTo(output)
                        }
                    } ?: continue
                    imported++
                } else if (destination.treeUri != null && destination.documentId != null) {
                    val parentUri = DocumentsContract.buildDocumentUriUsingTree(destination.treeUri, destination.documentId)
                    val newDocUri = DocumentsContract.createDocument(
                        context.contentResolver,
                        parentUri,
                        mime,
                        finalName
                    ) ?: continue
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        context.contentResolver.openOutputStream(newDocUri)?.use { output ->
                            input.copyTo(output)
                        }
                    }
                    imported++
                }
            }
            imported
        }
    }

    suspend fun readTextPreview(item: DataFileItem): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val maxBytes = 128 * 1024
            val bytes = if (item.localFile != null) {
                FileInputStream(item.localFile).use { it.readNBytesCompat(maxBytes) }
            } else if (item.contentUri != null) {
                context.contentResolver.openInputStream(item.contentUri)?.use { it.readNBytesCompat(maxBytes) }
                    ?: ByteArray(0)
            } else {
                ByteArray(0)
            }
            String(bytes, Charsets.UTF_8)
        }
    }

    suspend fun getStorageTelemetry(currentItemCount: Int, location: DirectoryLocation): StorageTelemetry = withContext(Dispatchers.IO) {
        runCatching {
            val stat = StatFs(location.localDir?.path ?: throw java.io.IOException("Provider capacity unavailable"))
            val total = stat.totalBytes
            val free = stat.availableBytes
            val used = (total - free).coerceAtLeast(0L)
            StorageTelemetry(
                usedBytes = used,
                totalBytes = total.coerceAtLeast(1L),
                freeBytes = free,
                currentFolderItemCount = currentItemCount
            )
        }.getOrElse {
            StorageTelemetry(totalBytes = 0L, currentFolderItemCount = currentItemCount)
        }
    }

    private fun requireSafePath(file: File) {
        if (Regex("(?i)(^|/)Android/(data|obb)(/|$)").containsMatchIn(file.canonicalPath))
            throw java.io.IOException("Protected Android directory")
    }

    private fun isMovingIntoSelfOrDescendant(item: DataFileItem, destination: DirectoryLocation): Boolean {
        if (!item.isDirectory) return false
        if (item.localFile != null && destination.localDir != null) {
            val srcPath = item.localFile.canonicalPath
            val dstPath = destination.localDir.canonicalPath
            return dstPath == srcPath || dstPath.startsWith("$srcPath${File.separator}")
        }
        if (item.documentId != null && destination.documentId != null && item.treeUri?.authority == destination.treeUri?.authority) {
            return destination.documentId == item.documentId ||
                destination.documentId.startsWith("${item.documentId}/")
        }
        return (item.localFile != null) != (destination.localDir != null)
    }

    private fun copyItemToDestination(item: DataFileItem, destination: DirectoryLocation) {
        if (destination.localDir != null) {
            val target = uniqueLocalTarget(destination.localDir, item.name)
            if (item.localFile != null) {
                copyLocalRecursive(item.localFile, target)
            } else if (item.treeUri != null && item.documentId != null) {
                copySafToLocalRecursive(item.treeUri, item.documentId, item.isDirectory, target)
            }
        } else if (destination.treeUri != null && destination.documentId != null) {
            if (item.localFile != null) {
                copyLocalToSafRecursive(item.localFile, destination.treeUri, destination.documentId)
            } else if (item.treeUri != null && item.documentId != null) {
                copySafToSafRecursive(
                    srcTreeUri = item.treeUri,
                    srcDocId = item.documentId,
                    name = item.name,
                    mimeType = item.mimeType,
                    isDir = item.isDirectory,
                    dstTreeUri = destination.treeUri,
                    dstParentDocId = destination.documentId
                )
            }
        }
    }

    private fun copyLocalRecursive(src: File, dst: File) {
        requireSafePath(src)
        requireSafePath(dst)
        if (src.isDirectory) {
            if (!dst.mkdirs() && !dst.isDirectory) throw java.io.IOException("Cannot create destination")
            (src.listFiles() ?: throw java.io.IOException("Cannot enumerate source directory")).forEach { child ->
                copyLocalRecursive(child, File(dst, child.name))
            }
        } else {
            src.inputStream().use { input ->
                dst.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    private fun copySafToLocalRecursive(treeUri: Uri, docId: String, isDir: Boolean, dst: File) {
        requireSafePath(dst)
        if (isDir) {
            if (!dst.mkdirs()) throw java.io.IOException("Cannot create destination")
            val children = listSafDirectory(treeUri, docId, strict = true)
            for (child in children) {
                val childDocId = child.documentId ?: throw java.io.IOException("Missing document ID")
                copySafToLocalRecursive(treeUri, childDocId, child.isDirectory, File(dst, child.name))
            }
        } else {
            val srcUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            (context.contentResolver.openInputStream(srcUri) ?: throw java.io.IOException("Cannot open source")).use { input ->
                FileOutputStream(dst).use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    private fun copyLocalToSafRecursive(src: File, dstTreeUri: Uri, dstParentDocId: String) {
        requireSafePath(src)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(dstTreeUri, dstParentDocId)
        if (src.isDirectory) {
            val createdDirUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                src.name
            ) ?: throw java.io.IOException("Provider rejected destination")
            val newParentDocId = DocumentsContract.getDocumentId(createdDirUri)
            (src.listFiles() ?: throw java.io.IOException("Cannot enumerate source")).forEach { child ->
                copyLocalToSafRecursive(child, dstTreeUri, newParentDocId)
            }
        } else {
            val mime = guessMimeType(src.name)
            val createdFileUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentUri,
                mime,
                src.name
            ) ?: throw java.io.IOException("Provider rejected destination")
            src.inputStream().use { input ->
                (context.contentResolver.openOutputStream(createdFileUri) ?: throw java.io.IOException("Cannot open destination")).use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    private fun copySafToSafRecursive(
        srcTreeUri: Uri,
        srcDocId: String,
        name: String,
        mimeType: String,
        isDir: Boolean,
        dstTreeUri: Uri,
        dstParentDocId: String
    ) {
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(dstTreeUri, dstParentDocId)
        if (isDir) {
            val createdDirUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                name
            ) ?: throw java.io.IOException("Provider rejected destination")
            val newDirDocId = DocumentsContract.getDocumentId(createdDirUri)
            val children = listSafDirectory(srcTreeUri, srcDocId, strict = true)
            for (child in children) {
                val childDocId = child.documentId ?: throw java.io.IOException("Missing document ID")
                copySafToSafRecursive(
                    srcTreeUri,
                    childDocId,
                    child.name,
                    child.mimeType,
                    child.isDirectory,
                    dstTreeUri,
                    newDirDocId
                )
            }
        } else {
            val srcUri = DocumentsContract.buildDocumentUriUsingTree(srcTreeUri, srcDocId)
            val createdFileUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentUri,
                mimeType,
                name
            ) ?: throw java.io.IOException("Provider rejected destination")
            (context.contentResolver.openInputStream(srcUri) ?: throw java.io.IOException("Cannot open source")).use { input ->
                (context.contentResolver.openOutputStream(createdFileUri) ?: throw java.io.IOException("Cannot open destination")).use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    private fun uniqueLocalTarget(dir: File, originalName: String): File {
        var candidate = File(dir, originalName)
        if (!candidate.exists()) return candidate
        val dotIndex = originalName.lastIndexOf('.')
        val base = if (dotIndex > 0) originalName.substring(0, dotIndex) else originalName
        val ext = if (dotIndex > 0) originalName.substring(dotIndex) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_$counter$ext")
            counter++
        }
        return candidate
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    private fun InputStream.readNBytesCompat(maxBytes: Int): ByteArray {
        val buffer = ByteArray(4096)
        val out = java.io.ByteArrayOutputStream()
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(buffer.size, maxBytes - total)
            val read = read(buffer, 0, toRead)
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun exportDrawableToFile(drawableResId: Int, targetFile: File) {
        if (targetFile.exists()) return
        runCatching {
            val drawable = ContextCompat.getDrawable(context, drawableResId) ?: return
            val w = drawable.intrinsicWidth.coerceAtLeast(512)
            val h = drawable.intrinsicHeight.coerceAtLeast(512)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, w, h)
            drawable.draw(canvas)
            FileOutputStream(targetFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
            bitmap.recycle()
        }
    }

    private fun generateCyberGridPng(targetFile: File) {
        if (targetFile.exists()) return
        runCatching {
            val w = 960
            val h = 720
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.parseColor("#05070A"))

            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#162330")
                strokeWidth = 2f
            }
            for (x in 0..w step 48) canvas.drawLine(x.toFloat(), 0f, x.toFloat(), h.toFloat(), gridPaint)
            for (y in 0..h step 48) canvas.drawLine(0f, y.toFloat(), w.toFloat(), y.toFloat(), gridPaint)

            val cyanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#00F0FF")
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
            canvas.drawRect(60f, 60f, w - 60f, h - 60f, cyanPaint)
            canvas.drawCircle(w / 2f, h / 2f, 180f, cyanPaint)
            canvas.drawCircle(w / 2f, h / 2f, 110f, cyanPaint.apply { strokeWidth = 2f })
            canvas.drawLine(w / 2f - 240f, h / 2f, w / 2f + 240f, h / 2f, cyanPaint)
            canvas.drawLine(w / 2f, h / 2f - 240f, w / 2f, h / 2f + 240f, cyanPaint)

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F5F9FC")
                textSize = 36f
                typeface = Typeface.MONOSPACE
            }
            canvas.drawText("SECTOR 07 // TOPOLOGY MAP", 90f, 125f, textPaint)
            textPaint.color = Color.parseColor("#00F0FF")
            textPaint.textSize = 24f
            canvas.drawText("GRID: 960x720  |  STATUS: SYNCHRONIZED", 90f, h - 90f, textPaint)

            FileOutputStream(targetFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            bmp.recycle()
        }
    }

    private fun generateManualPdf(targetFile: File) {
        if (targetFile.exists()) return
        runCatching {
            val doc = PdfDocument()
            val pages = listOf(
                Triple(
                    "DATA // SYSTEM MANUAL",
                    "SECTION 01: ARCHITECTURE OVERVIEW",
                    listOf(
                        "DATA is a cybernetic Android file terminal built for rapid local",
                        "and Storage Access Framework (SAF) directory management.",
                        "",
                        "CORE SUBSYSTEMS:",
                        "  [>] Zero-Permission Local Vault & Mounted SAF Trees",
                        "  [>] Interactive Pointer Drag-and-Drop File Relocation",
                        "  [>] Multi-Select Copy, Cut, Paste & Conflict Resolution",
                        "  [>] High-DPI Native PDF Document Renderer (PdfRenderer)",
                        "  [>] Pinch-to-Zoom Hardware-Accelerated Image Inspector",
                        "",
                        "SECURITY POSTURE:",
                        "  All file operations execute strictly within user-approved",
                        "  Android directories without broad invasive permissions."
                    )
                ),
                Triple(
                    "DATA // OPERATIONS GUIDE",
                    "SECTION 02: DRAG-AND-DROP & CLIPBOARD",
                    listOf(
                        "DRAG-AND-DROP PROTOCOL:",
                        "  1. Touch and drag any item's grip handle (or long-press drag).",
                        "  2. Hover over any visible folder tile to arm transfer lock.",
                        "  3. Hover over any top breadcrumb node to move up-tree.",
                        "  4. Hover over the bottom PURGE zone to remove the file.",
                        "  5. Release finger to execute with 1-tap UNDO support.",
                        "",
                        "CLIPBOARD OPERATIONS:",
                        "  - Tap the item menu or select multiple nodes to COPY or CUT.",
                        "  - Navigate to any destination directory (local or mounted).",
                        "  - Tap PASTE HERE on the neon clipboard dock to commit."
                    )
                ),
                Triple(
                    "DATA // DIAGNOSTICS",
                    "SECTION 03: SUPPORTED PREVIEW FORMATS",
                    listOf(
                        "BUILTIN VIEWERS:",
                        "  * IMAGES : .JPG, .JPEG, .PNG, .WEBP, .GIF, .BMP",
                        "             Supports pinch-zoom, double-tap, sibling swipe.",
                        "  * PDF    : .PDF (Native multi-page vector rasterization)",
                        "             Supports zoom controls and vertical page scroll.",
                        "  * TEXT   : .TXT, .LOG, .JSON, .MD, .XML, .CSV",
                        "             Monospace terminal inspector.",
                        "",
                        "END OF TRANSMISSION // DATA TERMINAL v1.0"
                    )
                )
            )

            pages.forEachIndexed { idx, (title, subtitle, lines) ->
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, idx + 1).create()
                val page = doc.startPage(pageInfo)
                drawCyberPdfPage(page.canvas, title, subtitle, lines, idx + 1, pages.size)
                doc.finishPage(page)
            }

            FileOutputStream(targetFile).use { fos -> doc.writeTo(fos) }
            doc.close()
        }
    }

    private fun generateTelemetryPdf(targetFile: File) {
        if (targetFile.exists()) return
        runCatching {
            val doc = PdfDocument()
            val pages = listOf(
                Triple(
                    "SECTOR 09 // FIELD REPORT",
                    "STORAGE NODE TELEMETRY SUMMARY",
                    listOf(
                        "REPORT ID   : SEC-09-2026-ALPHA",
                        "CLEARANCE   : OPERATOR LEVEL 4",
                        "ENCRYPTION  : LOCAL SANDBOX ACTIVE",
                        "",
                        "NODE INVENTORY:",
                        "  /Blueprints  ->  Architectural schematics (JPG)",
                        "  /Documents   ->  PDF technical manuals & reports",
                        "  /Visuals     ->  High-contrast holographic renders",
                        "  /Logs        ->  Monospace diagnostic streams",
                        "",
                        "NOTE: Tap +MOUNT in the top HUD bar to attach any",
                        "external folder on your Android device via SAF."
                    )
                ),
                Triple(
                    "SECTOR 09 // INTEGRITY CHECK",
                    "VERIFICATION CHECKLIST",
                    listOf(
                        "  [PASS] Directory creation & validation",
                        "  [PASS] Recursive folder copy & move",
                        "  [PASS] Drag-and-drop hit-testing matrix",
                        "  [PASS] Native multi-page PDF rendering",
                        "  [PASS] Zero-permission Photo Picker import",
                        "",
                        "STATUS: READY FOR FIELD DEPLOYMENT"
                    )
                )
            )
            pages.forEachIndexed { idx, (title, subtitle, lines) ->
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, idx + 1).create()
                val page = doc.startPage(pageInfo)
                drawCyberPdfPage(page.canvas, title, subtitle, lines, idx + 1, pages.size)
                doc.finishPage(page)
            }
            FileOutputStream(targetFile).use { fos -> doc.writeTo(fos) }
            doc.close()
        }
    }

    private fun drawCyberPdfPage(
        canvas: Canvas,
        title: String,
        subtitle: String,
        lines: List<String>,
        pageNum: Int,
        totalPages: Int
    ) {
        canvas.drawColor(Color.parseColor("#0B0F14"))

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00F0FF")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRect(28f, 28f, 567f, 814f, borderPaint)

        val headerBg = Paint().apply { color = Color.parseColor("#121821") }
        canvas.drawRect(30f, 30f, 565f, 126f, headerBg)

        val accentBar = Paint().apply { color = Color.parseColor("#00F0FF") }
        canvas.drawRect(30f, 124f, 565f, 128f, accentBar)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFFFF")
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(title, 48f, 74f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00F0FF")
            textSize = 13f
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText(subtitle, 48f, 104f, subPaint)

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCE6F0")
            textSize = 13f
            typeface = Typeface.MONOSPACE
        }
        var y = 174f
        for (line in lines) {
            if (line.startsWith("  [") || line.startsWith("  *")) {
                bodyPaint.color = Color.parseColor("#00F0FF")
            } else if (line.endsWith(":")) {
                bodyPaint.color = Color.parseColor("#FFFFFF")
            } else {
                bodyPaint.color = Color.parseColor("#B4C2CF")
            }
            canvas.drawText(line, 48f, y, bodyPaint)
            y += 24f
        }

        // Geometric footer schematic
        val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#263344")
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        canvas.drawLine(48f, 760f, 547f, 760f, dimPaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7B8B9C")
            textSize = 11f
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText("DATA // ANDROID FILE TERMINAL", 48f, 788f, footerPaint)
        canvas.drawText("PAGE 0$pageNum / 0$totalPages", 460f, 788f, subPaint)
    }

    companion object {
        fun guessMimeType(name: String): String {
            val ext = name.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "pdf" -> "application/pdf"
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "bmp" -> "image/bmp"
                "txt", "log", "md", "csv" -> "text/plain"
                "json" -> "application/json"
                "xml" -> "application/xml"
                "zip" -> "application/zip"
                else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
            }
        }

        fun categorize(isDir: Boolean, name: String, mime: String): FileCategory {
            if (isDir) return FileCategory.FOLDER
            val ext = name.substringAfterLast('.', "").lowercase()
            return when {
                mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic") ->
                    FileCategory.IMAGE
                mime == "application/pdf" || ext == "pdf" ->
                    FileCategory.PDF
                mime.startsWith("text/") || ext in setOf("txt", "log", "md", "json", "xml", "csv", "kt", "java", "py", "yml", "yaml") ->
                    FileCategory.TEXT
                ext in setOf("zip", "rar", "7z", "tar", "gz") ->
                    FileCategory.ARCHIVE
                mime.startsWith("audio/") || ext in setOf("mp3", "wav", "ogg", "flac", "m4a") ->
                    FileCategory.AUDIO
                mime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "webm", "avi") ->
                    FileCategory.VIDEO
                else -> FileCategory.OTHER
            }
        }
    }
}
