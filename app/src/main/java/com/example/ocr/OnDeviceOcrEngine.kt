package com.example.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 100% offline, on-device OCR engine powered by bundled Google ML Kit Text Recognition.
 * Processes gallery photos, camera captures, and PDF invoices strictly in local memory
 * and immediately deletes temporary capture files after scanning.
 */
object OnDeviceOcrEngine {

    private const val MAX_IMAGE_DIMENSION = 2048
    private const val MAX_PDF_PAGE_DIMENSION = 2000
    private const val MAX_PDF_PAGES_TO_SCAN = 2

    fun createTempCameraCaptureFile(context: Context): Pair<File, Uri> {
        val scanDir = File(context.cacheDir, "ocr_scans").apply { mkdirs() }
        val file = File(scanDir, "receipt_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    fun cleanupTempFile(file: File?) {
        if (file == null) return
        runCatching {
            if (file.exists()) file.delete()
        }
    }

    suspend fun extractTextFromImageUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            var bitmap: Bitmap? = null
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                bitmap = decodeScaledBitmap(context, uri)
                    ?: return@withContext Result.failure(IllegalArgumentException("Could not open selected image"))
                val inputImage = InputImage.fromBitmap(bitmap, 0)
                val visionText = recognizer.process(inputImage).await()
                val extracted = visionText.text.trim()
                if (extracted.isBlank()) {
                    Result.failure(IllegalStateException("No readable text found in this image. Try better lighting or a sharper crop."))
                } else {
                    Result.success(extracted)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException("Could not scan image: ${e.localizedMessage ?: "unexpected error"}"))
            } finally {
                bitmap?.recycle()
                runCatching { recognizer.close() }
            }
        }

    suspend fun extractTextFromPdfUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val pfd = try {
                context.contentResolver.openFileDescriptor(uri, "r")
            } catch (e: Exception) {
                null
            } ?: return@withContext Result.failure(IllegalArgumentException("Could not open selected PDF file"))

            var renderer: PdfRenderer? = null
            try {
                renderer = PdfRenderer(pfd)
                if (renderer.pageCount <= 0) {
                    return@withContext Result.failure(IllegalStateException("This PDF has no readable pages."))
                }
                val pagesToProcess = min(renderer.pageCount, MAX_PDF_PAGES_TO_SCAN)
                val combined = StringBuilder()

                for (pageIndex in 0 until pagesToProcess) {
                    var pageBitmap: Bitmap? = null
                    val page = renderer.openPage(pageIndex)
                    try {
                        val scale = min(
                            2.5f,
                            MAX_PDF_PAGE_DIMENSION.toFloat() / max(page.width, page.height).coerceAtLeast(1).toFloat()
                        ).coerceAtLeast(1f)
                        val width = (page.width * scale).roundToInt().coerceIn(300, MAX_PDF_PAGE_DIMENSION)
                        val height = (page.height * scale).roundToInt().coerceIn(300, MAX_PDF_PAGE_DIMENSION)

                        pageBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(pageBitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(pageBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        val visionText = recognizer.process(InputImage.fromBitmap(pageBitmap, 0)).await()
                        val pageText = visionText.text.trim()
                        if (pageText.isNotEmpty()) {
                            if (combined.isNotEmpty()) combined.append("\n\n")
                            combined.append(pageText)
                        }
                        // If page 1 already yielded rich receipt/invoice details, skip scanning page 2 for speed
                        if (pageIndex == 0 && pageText.length >= 120) {
                            break
                        }
                    } finally {
                        page.close()
                        pageBitmap?.recycle()
                    }
                }

                val finalText = combined.toString().trim()
                if (finalText.isBlank()) {
                    Result.failure(IllegalStateException("No readable text found in this PDF."))
                } else {
                    Result.success(finalText)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                Result.failure(IllegalStateException("This PDF is password-protected or inaccessible."))
            } catch (e: Exception) {
                Result.failure(IllegalStateException("Could not scan PDF: ${e.localizedMessage ?: "unexpected error"}"))
            } finally {
                runCatching { renderer?.close() }
                runCatching { pfd.close() }
                runCatching { recognizer.close() }
            }
        }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > MAX_IMAGE_DIMENSION) {
                    val ratio = MAX_IMAGE_DIMENSION.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                        (info.size.height * ratio).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > MAX_IMAGE_DIMENSION) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }
    }
}
