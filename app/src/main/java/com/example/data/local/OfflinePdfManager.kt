package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class GeneratedPdfResult(
    val bytes: ByteArray,
    val pageCount: Int
)

class OfflinePdfManager(private val context: Context) {

    private val offlineDir: File
        get() = File(context.filesDir, "offline_pdfs").apply { if (!exists()) mkdirs() }

    private val tempCacheDir: File
        get() = File(context.cacheDir, "temp_pdfs").apply { if (!exists()) mkdirs() }

    fun getOfflineFile(materialId: String): File = File(offlineDir, "$materialId.pdf")

    suspend fun saveOfflinePdf(materialId: String, pdfBytes: ByteArray): File = withContext(Dispatchers.IO) {
        val file = getOfflineFile(materialId)
        FileOutputStream(file).use { it.write(pdfBytes) }
        file
    }

    suspend fun saveTempPdf(materialId: String, pdfBytes: ByteArray): File = withContext(Dispatchers.IO) {
        val file = File(tempCacheDir, "$materialId.pdf")
        FileOutputStream(file).use { it.write(pdfBytes) }
        file
    }

    suspend fun deleteOfflinePdf(materialId: String) = withContext(Dispatchers.IO) {
        val file = getOfflineFile(materialId)
        if (file.exists()) file.delete()
    }

    suspend fun readPdfFromUri(uri: Uri): GeneratedPdfResult = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read selected PDF file")
        require(bytes.isNotEmpty()) { "Selected PDF is empty" }
        require(bytes.size <= 12_000_000) { "PDF exceeds 12 MB limit" }
        val tempFile = File(tempCacheDir, "inspect_${System.currentTimeMillis()}.pdf")
        try {
            FileOutputStream(tempFile).use { it.write(bytes) }
            val pageCount = countPages(tempFile)
            GeneratedPdfResult(bytes, pageCount.coerceAtLeast(1))
        } finally {
            tempFile.delete()
        }
    }

    suspend fun generatePdfFromText(
        title: String,
        subtitle: String,
        bodyText: String
    ): GeneratedPdfResult = withContext(Dispatchers.IO) {
        val pageWidth = 595 // A4 width in points
        val pageHeight = 842 // A4 height in points
        val margin = 44f
        val contentWidth = pageWidth - margin * 2

        val pdf = PdfDocument()
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D97706")
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1.5f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 9.5f
        }

        val wrappedLines = wrapParagraphs(bodyText, bodyPaint, contentWidth)
        val linesPerFirstPage = 38
        val linesPerLaterPage = 44

        var lineIdx = 0
        var pageNum = 1
        while (lineIdx < wrappedLines.size || pageNum == 1) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            val page = pdf.startPage(pageInfo)
            val canvas: Canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            var y = margin + 12f
            if (pageNum == 1) {
                canvas.drawText(subtitle.uppercase(), margin, y, subtitlePaint)
                y += 22f
                val titleLines = wrapParagraphs(title, titlePaint, contentWidth)
                for (tl in titleLines.take(3)) {
                    canvas.drawText(tl, margin, y, titlePaint)
                    y += 24f
                }
                y += 4f
                canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
                y += 22f
            } else {
                canvas.drawText(title.take(65), margin, y, footerPaint)
                y += 18f
                canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
                y += 22f
            }

            val maxLinesThisPage = if (pageNum == 1) linesPerFirstPage else linesPerLaterPage
            var drawn = 0
            while (lineIdx < wrappedLines.size && drawn < maxLinesThisPage) {
                canvas.drawText(wrappedLines[lineIdx], margin, y, bodyPaint)
                y += 16.5f
                lineIdx++
                drawn++
            }

            canvas.drawText("TestMitra • BSEB Study Material  •  Page $pageNum", margin, pageHeight - 24f, footerPaint)
            pdf.finishPage(page)
            pageNum++
            if (lineIdx >= wrappedLines.size) break
        }

        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        val bytes = out.toByteArray()
        GeneratedPdfResult(bytes, pageNum - 1)
    }

    private fun wrapParagraphs(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        val paragraphs = text.replace("\r\n", "\n").split("\n")
        for (para in paragraphs) {
            if (para.isBlank()) {
                result.add("")
                continue
            }
            val words = para.split(" ")
            var current = StringBuilder()
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = StringBuilder(candidate)
                } else {
                    if (current.isNotEmpty()) result.add(current.toString())
                    current = StringBuilder(word)
                }
            }
            if (current.isNotEmpty()) result.add(current.toString())
        }
        return result
    }

    fun splitToBase64Chunks(bytes: ByteArray, rawChunkSize: Int = 270_000): List<String> {
        if (bytes.isEmpty()) return emptyList()
        val chunks = mutableListOf<String>()
        var offset = 0
        while (offset < bytes.size) {
            val end = (offset + rawChunkSize).coerceAtMost(bytes.size)
            val slice = bytes.copyOfRange(offset, end)
            chunks.add(Base64.encodeToString(slice, Base64.NO_WRAP))
            offset = end
        }
        return chunks
    }

    fun combineBase64Chunks(chunks: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        for (chunk in chunks) {
            val decoded = Base64.decode(chunk, Base64.DEFAULT)
            out.write(decoded)
        }
        return out.toByteArray()
    }

    suspend fun countPages(file: File): Int = withContext(Dispatchers.IO) {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                renderer.pageCount
            }
        }
    }

    suspend fun renderPdfPage(file: File, pageIndex: Int): Bitmap = withContext(Dispatchers.IO) {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val safeIdx = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                renderer.openPage(safeIdx).use { page ->
                    val scale = 2
                    val bitmap = Bitmap.createBitmap(
                        page.width * scale,
                        page.height * scale,
                        Bitmap.Config.ARGB_8888
                    )
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
        }
    }

    suspend fun compressImageUriToBase64(uri: Uri): String = withContext(Dispatchers.IO) {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to open selected image")
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: error("Unsupported image format")

        val maxDim = 960f
        val scale = minOf(maxDim / decoded.width, maxDim / decoded.height, 1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            decoded
        }

        var quality = 78
        var encoded: String
        do {
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            quality -= 12
        } while (encoded.length > 320_000 && quality >= 30)

        if (scaled != decoded) scaled.recycle()
        decoded.recycle()
        require(encoded.length <= 345_000) { "Image is too large even after compression" }
        encoded
    }

    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
