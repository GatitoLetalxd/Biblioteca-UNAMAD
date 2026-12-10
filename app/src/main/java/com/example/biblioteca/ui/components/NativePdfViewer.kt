package com.example.biblioteca.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

private const val MAX_CACHE_BYTES = 120L * 1024L * 1024L
private const val RENDER_TARGET_WIDTH_PX = 1080
private const val DEFAULT_PAGE_ASPECT_RATIO = 0.707f

private val pdfDownloadClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
}

/**
 * Thread-safe wrapper around Android's [PdfRenderer] ensuring serialized page access
 * and deferred native cleanup so in-flight renders never collide with closure.
 */
class SafePdfDocument private constructor(
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    val defaultAspectRatio: Float
) {
    private val mutex = Mutex()

    @Volatile
    private var closed = false

    val pageCount: Int = renderer.pageCount

    suspend fun renderPage(index: Int, targetWidthPx: Int = RENDER_TARGET_WIDTH_PX): Bitmap? =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (closed || index !in 0 until pageCount) {
                    return@withLock null
                }
                val page = renderer.openPage(index)
                try {
                    val safeWidth = page.width.coerceAtLeast(1)
                    val safeHeight = page.height.coerceAtLeast(1)
                    val renderW = targetWidthPx.coerceIn(480, 1200)
                    val renderH = (renderW.toFloat() * safeHeight / safeWidth).toInt().coerceIn(120, 2600)
                    val bitmap = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                    // Fill white background because transparent PDF pages look illegible on dark surfaces
                    Canvas(bitmap).drawColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                } finally {
                    page.close()
                }
            }
        }

    fun close() {
        if (closed) return
        closed = true
        cleanupScope.launch {
            mutex.withLock {
                runCatching { renderer.close() }
                runCatching { pfd.close() }
            }
        }
    }

    companion object {
        private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + NonCancellable)

        suspend fun open(file: File): SafePdfDocument = withContext(Dispatchers.IO) {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = try {
                PdfRenderer(pfd)
            } catch (e: Exception) {
                runCatching { pfd.close() }
                throw IllegalStateException("El archivo PDF está dañado o protegido (${e.message}).", e)
            }
            if (renderer.pageCount <= 0) {
                runCatching { renderer.close() }
                runCatching { pfd.close() }
                throw IllegalStateException("El documento PDF no contiene páginas legibles.")
            }
            val firstRatio = try {
                val p0 = renderer.openPage(0)
                try {
                    if (p0.height > 0) (p0.width.toFloat() / p0.height.toFloat()).coerceIn(0.45f, 1.8f)
                    else DEFAULT_PAGE_ASPECT_RATIO
                } finally {
                    p0.close()
                }
            } catch (_: Exception) {
                DEFAULT_PAGE_ASPECT_RATIO
            }
            SafePdfDocument(pfd, renderer, firstRatio)
        }
    }
}

private sealed class PdfViewerState {
    data class Loading(val progress: Float?) : PdfViewerState()
    data class Ready(val document: SafePdfDocument) : PdfViewerState()
    data class Error(val message: String) : PdfViewerState()
}

/**
 * Native embedded PDF viewer backed by Android [PdfRenderer] with disk caching,
 * lazy page rendering, bounded LRU bitmap memory, and zoom controls.
 */
@Composable
fun NativePdfViewer(
    pdfUrl: String,
    onOpenExternal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var retryCounter by remember { mutableIntStateOf(0) }
    var viewerState by remember { mutableStateOf<PdfViewerState>(PdfViewerState.Loading(null)) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    val zoomSteps = remember { listOf(1.0f, 1.35f, 1.75f) }

    val activeDocument = (viewerState as? PdfViewerState.Ready)?.document

    DisposableEffect(activeDocument) {
        onDispose {
            activeDocument?.close()
        }
    }

    LaunchedEffect(pdfUrl, retryCounter) {
        viewerState = PdfViewerState.Loading(null)
        try {
            val cachedFile = downloadAndCachePdf(context, pdfUrl) { progress ->
                if (viewerState is PdfViewerState.Loading) {
                    viewerState = PdfViewerState.Loading(progress)
                }
            }
            val doc = SafePdfDocument.open(cachedFile)
            viewerState = PdfViewerState.Ready(doc)
        } catch (e: Exception) {
            viewerState = PdfViewerState.Error(
                e.message ?: "No se pudo cargar el documento PDF."
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF1E293B),
        modifier = modifier
    ) {
        when (val state = viewerState) {
            is PdfViewerState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val progress = state.progress
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color(0xFF334155),
                                modifier = Modifier.fillMaxWidth(0.7f)
                            )
                            Text(
                                text = "Descargando PDF (${(progress * 100).toInt()}%)...",
                                color = Color(0xFFF8FAFC),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Preparando documento PDF...",
                                color = Color(0xFFF8FAFC),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            is PdfViewerState.Error -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = state.message,
                            color = Color(0xFFF8FAFC),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { retryCounter++ },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reintentar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onOpenExternal,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = Color(0xFFF8FAFC),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Abrir Externo",
                                    color = Color(0xFFF8FAFC),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            is PdfViewerState.Ready -> {
                val doc = state.document
                val listState = rememberLazyListState()
                val horizontalScrollState = rememberScrollState()
                val bitmapCache = remember(doc) { LruCache<Int, Bitmap>(8) }
                val currentPage by remember(doc) {
                    derivedStateOf {
                        (listState.firstVisibleItemIndex + 1).coerceIn(1, doc.pageCount)
                    }
                }
                val zoomIdx = zoomSteps.indexOfFirst { kotlin.math.abs(it - zoomScale) < 0.05f }
                    .let { if (it >= 0) it else 0 }

                Column(modifier = Modifier.fillMaxSize()) {
                    // Compact toolbar: page counter & zoom controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0F172A))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF1E293B)
                        ) {
                            Text(
                                text = "Pág. $currentPage / ${doc.pageCount}",
                                color = Color(0xFFF8FAFC),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (zoomIdx > 0) zoomScale = zoomSteps[zoomIdx - 1]
                                },
                                enabled = zoomIdx > 0,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = "Reducir zoom",
                                    tint = if (zoomIdx > 0) Color(0xFFF8FAFC) else Color(0xFF64748B),
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Text(
                                text = "${(zoomScale * 100).toInt()}%",
                                color = Color(0xFF38BDF8),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )

                            IconButton(
                                onClick = {
                                    if (zoomIdx < zoomSteps.lastIndex) zoomScale = zoomSteps[zoomIdx + 1]
                                },
                                enabled = zoomIdx < zoomSteps.lastIndex,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Aumentar zoom",
                                    tint = if (zoomIdx < zoomSteps.lastIndex) Color(0xFFF8FAFC) else Color(0xFF64748B),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Lazy page viewport with horizontal pan when zoomed
                    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        val baseWidth = maxWidth
                        val baseHeight = maxHeight
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (zoomScale > 1.01f) Modifier.horizontalScroll(horizontalScrollState)
                                    else Modifier
                                )
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .width(baseWidth * zoomScale)
                                    .height(baseHeight),
                                contentPadding = PaddingValues(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(
                                    count = doc.pageCount,
                                    key = { pageIndex -> pageIndex }
                                ) { pageIndex ->
                                    PdfPageCard(
                                        document = doc,
                                        pageIndex = pageIndex,
                                        bitmapCache = bitmapCache
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageCard(
    document: SafePdfDocument,
    pageIndex: Int,
    bitmapCache: LruCache<Int, Bitmap>
) {
    var pageBitmap by remember(document, pageIndex) {
        mutableStateOf(bitmapCache.get(pageIndex))
    }

    LaunchedEffect(document, pageIndex) {
        if (pageBitmap == null) {
            val cached = bitmapCache.get(pageIndex)
            if (cached != null) {
                pageBitmap = cached
            } else {
                val rendered = document.renderPage(pageIndex, RENDER_TARGET_WIDTH_PX)
                if (rendered != null) {
                    bitmapCache.put(pageIndex, rendered)
                    pageBitmap = rendered
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        val bmp = pageBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Página ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(document.defaultAspectRatio),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.5.dp
                )
            }
        }
    }
}

private suspend fun downloadAndCachePdf(
    context: Context,
    pdfUrl: String,
    onProgress: suspend (Float?) -> Unit
): File = withContext(Dispatchers.IO) {
    val cleanUrl = pdfUrl.trim()
    require(cleanUrl.startsWith("http://", ignoreCase = true) || cleanUrl.startsWith("https://", ignoreCase = true)) {
        "URL de PDF inválida: $cleanUrl"
    }

    val cacheDir = File(context.cacheDir, "pdf_cache").apply { mkdirs() }
    val targetFile = File(cacheDir, "${sha256Prefix(cleanUrl)}.pdf")

    if (isValidPdfFile(targetFile)) {
        targetFile.setLastModified(System.currentTimeMillis())
        return@withContext targetFile
    }

    val tempFile = File(cacheDir, "${targetFile.name}.${System.currentTimeMillis()}.tmp")
    try {
        val request = Request.Builder()
            .url(cleanUrl)
            .header("User-Agent", "BibliotecaUNAMAD-Android/2.0")
            .build()

        pdfDownloadClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("El servidor respondió HTTP ${response.code} al descargar el PDF.")
            }
            val body = response.body ?: throw IllegalStateException("El servidor devolvió un archivo vacío.")
            val totalBytes = body.contentLength()
            var downloaded = 0L
            var lastReportedBytes = 0L

            body.byteStream().use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0 && downloaded - lastReportedBytes >= 65536L) {
                            lastReportedBytes = downloaded
                            val ratio = downloaded.toFloat() / totalBytes.toFloat()
                            withContext(Dispatchers.Main) {
                                onProgress(ratio)
                            }
                        }
                    }
                    output.flush()
                }
            }
        }

        if (!isValidPdfFile(tempFile)) {
            throw IllegalStateException("El archivo recibido no es un documento PDF válido.")
        }

        if (targetFile.exists()) {
            targetFile.delete()
        }
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }

        evictOldCachedPdfs(cacheDir, keepFile = targetFile)
        targetFile
    } finally {
        if (tempFile.exists()) {
            tempFile.delete()
        }
    }
}

private fun isValidPdfFile(file: File): Boolean {
    if (!file.exists() || file.length() < 64L) return false
    return try {
        FileInputStream(file).use { fis ->
            val header = ByteArray(16)
            val read = fis.read(header)
            if (read < 5) return@use false
            String(header, 0, read, Charsets.US_ASCII).contains("%PDF-")
        }
    } catch (_: Exception) {
        false
    }
}

private fun evictOldCachedPdfs(cacheDir: File, keepFile: File) {
    val pdfs = cacheDir.listFiles { file ->
        file.isFile && file.extension.equals("pdf", ignoreCase = true)
    }?.sortedBy { it.lastModified() }?.toMutableList() ?: return

    var totalBytes = pdfs.sumOf { it.length() }
    for (file in pdfs) {
        if (totalBytes <= MAX_CACHE_BYTES) break
        if (file.absolutePath == keepFile.absolutePath) continue
        val len = file.length()
        if (file.delete()) {
            totalBytes -= len
        }
    }
}

private fun sha256Prefix(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }.take(24)
}
