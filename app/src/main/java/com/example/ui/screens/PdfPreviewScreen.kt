package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActivePreview
import com.example.data.DataFileItem
import com.example.ui.components.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Composable
fun PdfPreviewScreen(
    preview: ActivePreview.Pdf,
    onClose: () -> Unit,
    onCopy: (DataFileItem) -> Unit,
    onCut: (DataFileItem) -> Unit,
    onDelete: (DataFileItem) -> Unit
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val renderMutex = remember { Mutex() }
    var renderer by remember(preview.item.id) { mutableStateOf<PdfRenderer?>(null) }
    var fileDescriptor by remember(preview.item.id) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var pageCount by remember(preview.item.id) { mutableIntStateOf(0) }
    var errorMessage by remember(preview.item.id) { mutableStateOf<String?>(null) }
    var isOpening by remember(preview.item.id) { mutableStateOf(true) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    val pageBitmaps = remember(preview.item.id) { mutableStateMapOf<Int, Bitmap>() }
    val listState = rememberLazyListState()

    val currentPageNumber by remember {
        derivedStateOf { (listState.firstVisibleItemIndex + 1).coerceIn(1, pageCount.coerceAtLeast(1)) }
    }

    LaunchedEffect(preview.item.id) {
        isOpening = true
        errorMessage = null
        val openResult = withContext(Dispatchers.IO) {
            runCatching {
                val pfd = when {
                    preview.item.localFile != null -> {
                        ParcelFileDescriptor.open(preview.item.localFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    }
                    preview.item.contentUri != null -> {
                        context.contentResolver.openFileDescriptor(preview.item.contentUri, "r")
                            ?: throw IllegalStateException("Cannot open PDF stream")
                    }
                    else -> throw IllegalStateException("No readable PDF handle")
                }
                val pdfRenderer = PdfRenderer(pfd)
                pfd to pdfRenderer
            }
        }
        openResult.onSuccess { (pfd, pdfRenderer) ->
            fileDescriptor = pfd
            renderer = pdfRenderer
            pageCount = pdfRenderer.pageCount
            isOpening = false
        }.onFailure { err ->
            errorMessage = err.message ?: "Unable to decode PDF document"
            isOpening = false
        }
    }

    DisposableEffect(preview.item.id) {
        onDispose {
            pageBitmaps.values.forEach { runCatching { it.recycle() } }
            pageBitmaps.clear()
            runCatching { renderer?.close() }
            runCatching { fileDescriptor?.close() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("pdf_preview_screen")
    ) {
        // Top Cyber HUD Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("pdf_preview_close")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = preview.item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "PDF // ${formatFileSize(preview.item.sizeBytes)} // $pageCount ${if (pageCount == 1) "PAGE" else "PAGES"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = { onCopy(preview.item) }) {
                    Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.copy),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { onCut(preview.item) }) {
                    Icon(
                        Icons.Rounded.ContentCut,
                        contentDescription = stringResource(R.string.cut),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { onDelete(preview.item) }) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // PDF Content Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                isOpening -> {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "RASTERIZING PDF STREAM...",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                errorMessage != null -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "PDF DECODE FAULT",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = errorMessage ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                else -> {
                    val activeRenderer = renderer
                    val horizontalScroll = rememberScrollState()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (zoomScale > 1.01f) Modifier.horizontalScroll(horizontalScroll) else Modifier
                            )
                    ) {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (zoomScale > 1.01f) Modifier.width((360 * zoomScale).dp) else Modifier.fillMaxWidth()
                                )
                        ) {
                            items(pageCount) { pageIndex ->
                                PdfPageTile(
                                    pageIndex = pageIndex,
                                    totalPages = pageCount,
                                    renderer = activeRenderer,
                                    mutex = renderMutex,
                                    cachedBitmap = pageBitmaps[pageIndex],
                                    onBitmapRendered = { bmp -> pageBitmaps[pageIndex] = bmp }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom PDF HUD Control Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (pageCount > 0) "PAGE %02d / %02d".format(currentPageNumber, pageCount) else "PAGE 00 / 00",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { zoomScale = (zoomScale - 0.25f).coerceAtLeast(1f) },
                        enabled = zoomScale > 1f
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.cd_zoom_out),
                            tint = if (zoomScale > 1f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                    }
                    Text(
                        text = "${(zoomScale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = { zoomScale = (zoomScale + 0.25f).coerceAtMost(2.5f) },
                        enabled = zoomScale < 2.5f
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_zoom_in),
                            tint = if (zoomScale < 2.5f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageTile(
    pageIndex: Int,
    totalPages: Int,
    renderer: PdfRenderer?,
    mutex: Mutex,
    cachedBitmap: Bitmap?,
    onBitmapRendered: (Bitmap) -> Unit
) {
    LaunchedEffect(pageIndex, renderer) {
        if (cachedBitmap != null || renderer == null) return@LaunchedEffect
        val rendered = withContext(Dispatchers.IO) {
            mutex.withLock {
                runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        val scale = 2.0f
                        val width = (page.width * scale).toInt().coerceIn(300, 1800)
                        val height = (page.height * scale).toInt().coerceIn(300, 2600)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }.getOrNull()
            }
        }
        if (rendered != null) {
            onBitmapRendered(rendered)
        }
    }

    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (cachedBitmap != null) {
                val ratio = (cachedBitmap.width.toFloat() / cachedBitmap.height.toFloat()).coerceIn(0.4f, 2.5f)
                Image(
                    bitmap = cachedBitmap.asImageBitmap(),
                    contentDescription = "PDF page ${pageIndex + 1} of $totalPages",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio)
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.71f)
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "SHEET // %02d".format(pageIndex + 1),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "OF %02d".format(totalPages),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
