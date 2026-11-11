package com.minhquan.expobase.custombackgroundremover

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import expo.modules.kotlin.Promise
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

class CustomBackgroundRemoverModule : Module() {
    private val context: Context
        get() = requireNotNull(appContext.reactContext) { "ReactContext is null" }

    override fun definition() = ModuleDefinition {
        Name("CustomBackgroundRemover")

        AsyncFunction("isSupported") {
            return@AsyncFunction true
        }

        AsyncFunction("removeBackground") { imageUri: String, options: Map<String, Any?>?, promise: Promise ->
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val bitmap = loadBitmap(imageUri)
                    if (bitmap == null) {
                        promise.reject("ERR_LOAD_IMAGE", "Could not load bitmap from: $imageUri", null)
                        return@launch
                    }

                    val segmenterOptions = SubjectSegmenterOptions.Builder()
                        .enableForegroundBitmap()
                        .build()

                    val segmenter = SubjectSegmentation.getClient(segmenterOptions)
                    val inputImage = InputImage.fromBitmap(bitmap, 0)

                    segmenter.process(inputImage)
                        .addOnSuccessListener { result ->
                            var foreground = result.foregroundBitmap
                            if (foreground == null) {
                                promise.reject("ERR_NO_FOREGROUND", "No foreground subject detected", null)
                                return@addOnSuccessListener
                            }

                            val trimPadding = (options?.get("trimPadding") as? Boolean) ?: true
                            if (trimPadding) {
                                foreground = trimTransparentPadding(foreground)
                            }

                            try {
                                val outputFile = File(context.cacheDir, "bg_removed_${UUID.randomUUID()}.png")
                                FileOutputStream(outputFile).use { out ->
                                    foreground.compress(Bitmap.CompressFormat.PNG, 100, out)
                                }
                                promise.resolve("file://${outputFile.absolutePath}")
                            } catch (e: Exception) {
                                promise.reject("ERR_SAVE_IMAGE", e.localizedMessage ?: "Failed to save PNG", e)
                            }
                        }
                        .addOnFailureListener { e ->
                            promise.reject("ERR_SEGMENTATION_FAILED", e.localizedMessage ?: "Segmentation failed", e)
                        }
                } catch (e: Exception) {
                    promise.reject("ERR_PROCESSING", e.localizedMessage ?: "Error during background removal", e)
                }
            }
        }
    }

    private fun loadBitmap(uriStr: String): Bitmap? {
        if (uriStr.startsWith("http://") || uriStr.startsWith("https://")) {
            return try {
                val connection = java.net.URL(uriStr).openConnection()
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                val stream = connection.getInputStream()
                val original = BitmapFactory.decodeStream(stream)
                stream.close()
                original
            } catch (e: Exception) {
                null
            }
        }

        val cleanPath = if (uriStr.startsWith("file://")) uriStr.substring(7) else uriStr
        val file = File(cleanPath)

        if (file.exists()) {
            val original = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            val degrees = getRotationDegrees(file.absolutePath)
            return rotateBitmap(original, degrees)
        }

        return try {
            val uri = Uri.parse(uriStr)
            val stream: InputStream? = context.contentResolver.openInputStream(uri)
            val original = BitmapFactory.decodeStream(stream)
            stream?.close()
            original
        } catch (e: Exception) {
            null
        }
    }

    private fun getRotationDegrees(path: String): Int {
        return try {
            val exif = ExifInterface(path)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (e: Exception) {
            0
        }
    }

    private fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix()
        matrix.postRotate(degrees.toFloat())
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun trimTransparentPadding(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val alpha = (pixels[y * width + x] ushr 24) and 0xff
                if (alpha > 20) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX < minX || maxY < minY) {
            return bitmap
        }

        val pad = 4
        val cropX = (minX - pad).coerceAtLeast(0)
        val cropY = (minY - pad).coerceAtLeast(0)
        val cropWidth = ((maxX - cropX) + pad).coerceAtMost(width - cropX)
        val cropHeight = ((maxY - cropY) + pad).coerceAtMost(height - cropY)

        return Bitmap.createBitmap(bitmap, cropX, cropY, cropWidth, cropHeight)
    }
}
