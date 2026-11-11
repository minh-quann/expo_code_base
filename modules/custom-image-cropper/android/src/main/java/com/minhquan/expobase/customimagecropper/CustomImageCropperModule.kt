package com.minhquan.expobase.customimagecropper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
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

class CustomImageCropperModule : Module() {
    private val context: Context
        get() = requireNotNull(appContext.reactContext) { "ReactContext is null" }

    override fun definition() = ModuleDefinition {
        Name("CustomImageCropper")

        AsyncFunction("cropImage") { imageUri: String, cropData: Map<String, Any?>, promise: Promise ->
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val originalBitmap = loadBitmap(imageUri)
                    if (originalBitmap == null) {
                        promise.reject("ERR_LOAD_IMAGE", "Could not load image from: $imageUri", null)
                        return@launch
                    }

                    // Apply optional pre-crop rotation
                    val rotation = (cropData["rotation"] as? Number)?.toInt() ?: 0
                    val sourceBitmap = if (rotation != 0) {
                        rotateBitmap(originalBitmap, rotation)
                    } else {
                        originalBitmap
                    }

                    // Extract offset and size coordinates
                    @Suppress("UNCHECKED_CAST")
                    val offset = cropData["offset"] as? Map<String, Any?> ?: emptyMap()
                    @Suppress("UNCHECKED_CAST")
                    val size = cropData["size"] as? Map<String, Any?> ?: emptyMap()
                    @Suppress("UNCHECKED_CAST")
                    val displaySize = cropData["displaySize"] as? Map<String, Any?>

                    val rawX = (offset["x"] as? Number)?.toInt() ?: 0
                    val rawY = (offset["y"] as? Number)?.toInt() ?: 0
                    val rawW = (size["width"] as? Number)?.toInt() ?: sourceBitmap.width
                    val rawH = (size["height"] as? Number)?.toInt() ?: sourceBitmap.height

                    // Clamp bounds to prevent IllegalArgumentException
                    val cropX = rawX.coerceIn(0, sourceBitmap.width - 1)
                    val cropY = rawY.coerceIn(0, sourceBitmap.height - 1)
                    val cropW = rawW.coerceIn(1, sourceBitmap.width - cropX)
                    val cropH = rawH.coerceIn(1, sourceBitmap.height - cropY)

                    var croppedBitmap = Bitmap.createBitmap(sourceBitmap, cropX, cropY, cropW, cropH)

                    // Optional scaling if displaySize is specified
                    if (displaySize != null) {
                        val targetW = (displaySize["width"] as? Number)?.toInt()
                        val targetH = (displaySize["height"] as? Number)?.toInt()
                        if (targetW != null && targetH != null && targetW > 0 && targetH > 0) {
                            if (targetW != cropW || targetH != cropH) {
                                val scaled = Bitmap.createScaledBitmap(croppedBitmap, targetW, targetH, true)
                                if (scaled != croppedBitmap) {
                                    croppedBitmap.recycle()
                                    croppedBitmap = scaled
                                }
                            }
                        }
                    }

                    // Determine format and quality
                    val formatStr = (cropData["format"] as? String)?.lowercase() ?: "jpeg"
                    val rawQuality = (cropData["quality"] as? Number)?.toDouble() ?: 0.9
                    val quality = if (rawQuality <= 1.0) (rawQuality * 100).toInt() else rawQuality.toInt().coerceIn(0, 100)

                    val compressFormat = when (formatStr) {
                        "png" -> Bitmap.CompressFormat.PNG
                        "webp" -> Bitmap.CompressFormat.WEBP
                        else -> Bitmap.CompressFormat.JPEG
                    }
                    val extension = when (formatStr) {
                        "png" -> "png"
                        "webp" -> "webp"
                        else -> "jpg"
                    }

                    val cacheDir = context.cacheDir
                    val outputFile = File(cacheDir, "cropped_${UUID.randomUUID()}.$extension")
                    FileOutputStream(outputFile).use { out ->
                        croppedBitmap.compress(compressFormat, quality, out)
                        out.flush()
                    }

                    // Recycle bitmaps to free memory
                    if (sourceBitmap != originalBitmap) {
                        sourceBitmap.recycle()
                    }
                    if (originalBitmap != croppedBitmap) {
                        originalBitmap.recycle()
                    }
                    croppedBitmap.recycle()

                    promise.resolve("file://${outputFile.absolutePath}")
                } catch (e: Exception) {
                    promise.reject("ERR_CROP_FAILED", "Crop failed: ${e.message}", e)
                }
            }
        }
    }

    private fun loadBitmap(uriStr: String): Bitmap? {
        val cleanPath = uriStr.removePrefix("file://")
        val file = File(cleanPath)

        if (file.exists()) {
            val original = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            val degrees = getRotationDegrees(file.absolutePath)
            return rotateBitmap(original, degrees)
        }

        return try {
            val uri = Uri.parse(uriStr)
            var degrees = 0
            context.contentResolver.openInputStream(uri)?.use { exifStream ->
                degrees = getRotationDegreesFromStream(exifStream)
            }
            val original = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null
            rotateBitmap(original, degrees)
        } catch (e: Exception) {
            null
        }
    }

    private fun getRotationDegrees(path: String): Int {
        return try {
            val exif = ExifInterface(path)
            getRotationDegreesFromExif(exif)
        } catch (e: Exception) {
            0
        }
    }

    private fun getRotationDegreesFromStream(stream: InputStream): Int {
        return try {
            val exif = ExifInterface(stream)
            getRotationDegreesFromExif(exif)
        } catch (e: Exception) {
            0
        }
    }

    private fun getRotationDegreesFromExif(exif: ExifInterface): Int {
        return when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }

    private fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix()
        matrix.postRotate(degrees.toFloat())
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
