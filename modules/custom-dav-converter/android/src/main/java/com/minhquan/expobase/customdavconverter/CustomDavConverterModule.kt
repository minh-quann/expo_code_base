package com.minhquan.expobase.customdavconverter

import android.content.Context
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import java.io.File
import java.io.FileInputStream
import java.net.URL
import java.util.UUID

class CustomDavConverterModule : Module() {
    private val context: Context
        get() = requireNotNull(appContext.reactContext) { "ReactContext is null" }

    override fun definition() = ModuleDefinition {
        Name("CustomDavConverter")

        AsyncFunction("convertDavToMp4") { inputPath: String, options: Map<String, Any?>? ->
            var actualInputPath = inputPath
            var tempFileToDelete: File? = null

            val customOutputPath = options?.get("outputPath") as? String
            val targetFps = (options?.get("targetFps") as? Number)?.toInt() ?: 25
            val expectedDurationSec = (options?.get("expectedDurationSec") as? Number)?.toDouble()

            // Handle file:// prefix
            if (actualInputPath.startsWith("file://")) {
                actualInputPath = actualInputPath.substring(7)
            }

            // Handle asset:// prefix
            if (actualInputPath.startsWith("asset://")) {
                val assetName = actualInputPath.substring(8)
                val tempDav = File(context.cacheDir, "temp_asset_${UUID.randomUUID()}.dav")
                context.assets.open(assetName).use { input ->
                    tempDav.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                actualInputPath = tempDav.absolutePath
                tempFileToDelete = tempDav
            }

            // Handle remote URLs (http:// or https://)
            if (actualInputPath.startsWith("http://") || actualInputPath.startsWith("https://")) {
                val tempDav = File(context.cacheDir, "temp_download_${UUID.randomUUID()}.dav")
                URL(actualInputPath).openStream().use { input ->
                    tempDav.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                actualInputPath = tempDav.absolutePath
                tempFileToDelete = tempDav
            }

            val finalOutputPath = customOutputPath?.let {
                if (it.startsWith("file://")) it.substring(7) else it
            } ?: File(context.cacheDir, "dav_converted_${System.currentTimeMillis()}.mp4").absolutePath

            try {
                val remuxer = DavToMp4Remuxer()
                val result = remuxer.convert(actualInputPath, finalOutputPath, targetFps, expectedDurationSec)

                // 2. Automatically prune old converted videos (LRU: Max 15 files / Max 150MB / TTL 48h)
                pruneDiskCache()

                return@AsyncFunction mapOf(
                    "success" to result.success,
                    "outputPath" to "file://" + result.outputPath,
                    "width" to result.width,
                    "height" to result.height,
                    "duration" to result.durationMs,
                    "error" to result.error
                )
            } finally {
                // 1. Immediately delete intermediate downloaded .dav file to save 50% disk space
                tempFileToDelete?.let {
                    try {
                        if (it.exists()) it.delete()
                    } catch (_: Exception) {}
                }
            }
        }

        AsyncFunction("isDavFile") { filePath: String ->
            var path = filePath
            if (path.startsWith("file://")) {
                path = path.substring(7)
            }
            val file = File(path)
            if (!file.exists() || file.length() < 4) {
                return@AsyncFunction false
            }
            try {
                FileInputStream(file).use { fis ->
                    val magic = ByteArray(4)
                    val read = fis.read(magic)
                    if (read >= 4) {
                        val header = String(magic)
                        if (header == "DHAV" || header == "DAHU") {
                            return@AsyncFunction true
                        }
                    }
                }
            } catch (_: Exception) {}
            return@AsyncFunction file.name.lowercase().endsWith(".dav")
        }

        AsyncFunction("clearCache") {
            val cacheDir = context.cacheDir ?: return@AsyncFunction true
            val files = cacheDir.listFiles { file ->
                val name = file.name
                name.startsWith("dav_converted_") || name.startsWith("temp_download_") || name.startsWith("temp_asset_")
            } ?: return@AsyncFunction true

            for (file in files) {
                try {
                    file.delete()
                } catch (_: Exception) {}
            }
            return@AsyncFunction true
        }

        AsyncFunction("getCacheSize") {
            val cacheDir = context.cacheDir ?: return@AsyncFunction 0L
            val files = cacheDir.listFiles { file ->
                val name = file.name
                name.startsWith("dav_converted_") || name.startsWith("temp_download_") || name.startsWith("temp_asset_")
            } ?: return@AsyncFunction 0L

            var total = 0L
            for (file in files) {
                total += file.length()
            }
            return@AsyncFunction total
        }
    }

    private fun pruneDiskCache(maxFiles: Int = 15, maxTotalBytes: Long = 150 * 1024 * 1024L) {
        val cacheDir = context.cacheDir ?: return
        val files = cacheDir.listFiles { file ->
            val name = file.name
            name.startsWith("dav_converted_") || name.startsWith("temp_download_") || name.startsWith("temp_asset_")
        } ?: return

        val now = System.currentTimeMillis()
        val maxAgeMs = 48 * 3600 * 1000L // 48 hours

        val validFiles = mutableListOf<File>()

        for (file in files) {
            if (now - file.lastModified() > maxAgeMs || file.name.startsWith("temp_download_")) {
                try { file.delete() } catch (_: Exception) {}
            } else {
                validFiles.add(file)
            }
        }

        // Sort newest first
        validFiles.sortByDescending { it.lastModified() }

        var totalBytes = 0L
        for ((index, file) in validFiles.withIndex()) {
            totalBytes += file.length()
            if (index >= maxFiles || totalBytes > maxTotalBytes) {
                try { file.delete() } catch (_: Exception) {}
            }
        }
    }
}
