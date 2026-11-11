package com.minhquan.expobase.customfs

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.util.Base64
import expo.modules.kotlin.Promise
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class CustomFSModule : Module() {
    private val context: Context
        get() = requireNotNull(appContext.reactContext) { "ReactContext is null" }

    private val activeDownloadJobs = ConcurrentHashMap<Int, AtomicBoolean>()

    private fun normalizePath(path: String): String {
        var clean = path.trim()
        if (clean.startsWith("file://")) {
            clean = clean.substring(7)
        }
        return try {
            URLDecoder.decode(clean, "UTF-8")
        } catch (e: Exception) {
            clean
        }
    }

    override fun definition() = ModuleDefinition {
        Name("CustomFS")

        Events("onDownloadProgress")

        Constants {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)?.absolutePath
                ?: context.filesDir.absolutePath

            mapOf(
                "DocumentDirectoryPath" to context.filesDir.absolutePath,
                "CachesDirectoryPath" to context.cacheDir.absolutePath,
                "DownloadDirectoryPath" to downloadsDir,
                "TemporaryDirectoryPath" to context.cacheDir.absolutePath
            )
        }

        AsyncFunction("exists") { path: String ->
            File(normalizePath(path)).exists()
        }

        AsyncFunction("stat") { path: String, promise: Promise ->
            val cleanPath = normalizePath(path)
            val file = File(cleanPath)
            if (!file.exists()) {
                promise.reject("ERR_NOT_FOUND", "File does not exist at path: $cleanPath", null)
                return@AsyncFunction
            }
            try {
                promise.resolve(mapOf(
                    "path" to cleanPath,
                    "size" to file.length(),
                    "mtime" to file.lastModified(),
                    "ctime" to file.lastModified(),
                    "isFile" to file.isFile,
                    "isDirectory" to file.isDirectory
                ))
            } catch (e: Exception) {
                promise.reject("ERR_STAT_FAILED", e.message, e)
            }
        }

        AsyncFunction("readFile") { path: String, encoding: String, promise: Promise ->
            val cleanPath = normalizePath(path)
            val file = File(cleanPath)
            if (!file.exists() || !file.isFile) {
                promise.reject("ERR_READ_FAILED", "File does not exist or is not a file: $cleanPath", null)
                return@AsyncFunction
            }
            try {
                val bytes = file.readBytes()
                if (encoding.equals("base64", ignoreCase = true)) {
                    promise.resolve(Base64.encodeToString(bytes, Base64.NO_WRAP))
                } else {
                    promise.resolve(String(bytes, Charsets.UTF_8))
                }
            } catch (e: Exception) {
                promise.reject("ERR_READ_FAILED", e.message, e)
            }
        }

        AsyncFunction("writeFile") { path: String, content: String, encoding: String, promise: Promise ->
            val cleanPath = normalizePath(path)
            val file = File(cleanPath)
            try {
                file.parentFile?.mkdirs()
                if (encoding.equals("base64", ignoreCase = true)) {
                    val bytes = Base64.decode(content, Base64.DEFAULT)
                    file.writeBytes(bytes)
                } else {
                    file.writeText(content, Charsets.UTF_8)
                }
                promise.resolve(null)
            } catch (e: Exception) {
                promise.reject("ERR_WRITE_FAILED", e.message, e)
            }
        }

        AsyncFunction("copyFile") { fromPath: String, toPath: String, promise: Promise ->
            val src = File(normalizePath(fromPath))
            val dst = File(normalizePath(toPath))
            try {
                if (!src.exists()) {
                    promise.reject("ERR_NOT_FOUND", "Source file does not exist: ${src.absolutePath}", null)
                    return@AsyncFunction
                }
                dst.parentFile?.mkdirs()
                if (dst.exists()) {
                    dst.delete()
                }
                src.copyTo(dst, overwrite = true)
                promise.resolve(null)
            } catch (e: Exception) {
                promise.reject("ERR_COPY_FAILED", e.message, e)
            }
        }

        AsyncFunction("moveFile") { fromPath: String, toPath: String, promise: Promise ->
            val src = File(normalizePath(fromPath))
            val dst = File(normalizePath(toPath))
            try {
                if (!src.exists()) {
                    promise.reject("ERR_NOT_FOUND", "Source file does not exist: ${src.absolutePath}", null)
                    return@AsyncFunction
                }
                dst.parentFile?.mkdirs()
                if (dst.exists()) {
                    dst.delete()
                }
                val renamed = src.renameTo(dst)
                if (!renamed) {
                    src.copyTo(dst, overwrite = true)
                    src.delete()
                }
                promise.resolve(null)
            } catch (e: Exception) {
                promise.reject("ERR_MOVE_FAILED", e.message, e)
            }
        }

        AsyncFunction("unlink") { path: String, promise: Promise ->
            val file = File(normalizePath(path))
            if (!file.exists()) {
                promise.resolve(null)
                return@AsyncFunction
            }
            try {
                val deleted = if (file.isDirectory) file.deleteRecursively() else file.delete()
                if (deleted) {
                    promise.resolve(null)
                } else {
                    promise.reject("ERR_UNLINK_FAILED", "Failed to delete file at: ${file.absolutePath}", null)
                }
            } catch (e: Exception) {
                promise.reject("ERR_UNLINK_FAILED", e.message, e)
            }
        }

        AsyncFunction("mkdir") { path: String, promise: Promise ->
            val file = File(normalizePath(path))
            try {
                file.mkdirs()
                promise.resolve(null)
            } catch (e: Exception) {
                promise.reject("ERR_MKDIR_FAILED", e.message, e)
            }
        }

        AsyncFunction("readDir") { path: String, promise: Promise ->
            val dir = File(normalizePath(path))
            if (!dir.exists() || !dir.isDirectory) {
                promise.reject("ERR_READDIR_FAILED", "Directory does not exist: ${dir.absolutePath}", null)
                return@AsyncFunction
            }
            try {
                val files = dir.listFiles() ?: emptyArray()
                val list = files.map { file ->
                    mapOf(
                        "name" to file.name,
                        "path" to file.absolutePath,
                        "size" to file.length(),
                        "mtime" to file.lastModified(),
                        "isFile" to file.isFile,
                        "isDirectory" to file.isDirectory
                    )
                }
                promise.resolve(list)
            } catch (e: Exception) {
                promise.reject("ERR_READDIR_FAILED", e.message, e)
            }
        }

        AsyncFunction("scanFile") { path: String, promise: Promise ->
            val cleanPath = normalizePath(path)
            val file = File(cleanPath)
            if (!file.exists()) {
                promise.resolve(cleanPath)
                return@AsyncFunction
            }
            MediaScannerConnection.scanFile(
                context,
                arrayOf(cleanPath),
                null
            ) { scannedPath, _ ->
                promise.resolve(scannedPath ?: cleanPath)
            }
        }

        AsyncFunction("downloadFile") { options: Map<String, Any?>, promise: Promise ->
            val jobId = (options["jobId"] as? Number)?.toInt()
            val fromUrl = options["fromUrl"] as? String
            val toFile = options["toFile"] as? String

            if (jobId == null || fromUrl.isNullOrEmpty() || toFile.isNullOrEmpty()) {
                promise.reject("ERR_INVALID_PARAMS", "Invalid downloadFile parameters", null)
                return@AsyncFunction
            }

            val isCancelled = AtomicBoolean(false)
            activeDownloadJobs[jobId] = isCancelled

            CoroutineScope(Dispatchers.IO).launch {
                var connection: HttpURLConnection? = null
                var outputStream: FileOutputStream? = null
                val destFile = File(normalizePath(toFile))

                try {
                    destFile.parentFile?.mkdirs()
                    val url = URL(fromUrl)
                    connection = (url.openConnection() as HttpURLConnection).apply {
                        connectTimeout = 30000
                        readTimeout = 60000
                        instanceFollowRedirects = true
                        requestMethod = "GET"
                    }

                    @Suppress("UNCHECKED_CAST")
                    val headers = options["headers"] as? Map<String, String>
                    headers?.forEach { (key, value) ->
                        connection.setRequestProperty(key, value)
                    }

                    connection.connect()
                    val statusCode = connection.responseCode
                    if (statusCode in 400..599) {
                        activeDownloadJobs.remove(jobId)
                        promise.reject("ERR_HTTP_STATUS", "HTTP error code: $statusCode", null)
                        return@launch
                    }

                    val contentLength = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        connection.contentLengthLong
                    } else {
                        connection.contentLength.toLong()
                    }

                    val inputStream = connection.inputStream
                    outputStream = FileOutputStream(destFile)
                    val buffer = ByteArray(8192)
                    var bytesWritten = 0L
                    var read: Int
                    var lastEmitTime = 0L

                    while (inputStream.read(buffer).also { read = it } != -1) {
                        if (isCancelled.get()) {
                            outputStream.close()
                            destFile.delete()
                            activeDownloadJobs.remove(jobId)
                            return@launch
                        }
                        outputStream.write(buffer, 0, read)
                        bytesWritten += read

                        val now = System.currentTimeMillis()
                        if (now - lastEmitTime >= 100) {
                            lastEmitTime = now
                            this@CustomFSModule.sendEvent("onDownloadProgress", mapOf(
                                "jobId" to jobId,
                                "bytesWritten" to bytesWritten,
                                "contentLength" to contentLength
                            ))
                        }
                    }

                    outputStream.flush()
                    activeDownloadJobs.remove(jobId)

                    promise.resolve(mapOf(
                        "jobId" to jobId,
                        "statusCode" to statusCode,
                        "bytesWritten" to bytesWritten
                    ))
                } catch (e: Exception) {
                    activeDownloadJobs.remove(jobId)
                    if (destFile.exists()) {
                        destFile.delete()
                    }
                    promise.reject("ERR_DOWNLOAD_FAILED", e.message, e)
                } finally {
                    try {
                        outputStream?.close()
                        connection?.disconnect()
                    } catch (_: Exception) {}
                }
            }
        }

        Function("stopDownload") { jobId: Int ->
            activeDownloadJobs[jobId]?.set(true)
            activeDownloadJobs.remove(jobId)
        }
    }
}
