package com.minhquan.expobase.customfileviewer

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import expo.modules.kotlin.Promise
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

class CustomFileViewerModule : Module() {
    override fun definition() = ModuleDefinition {
        Name("CustomFileViewer")

        AsyncFunction("open") { filePath: String, options: Map<String, Any>?, promise: Promise ->
            try {
                val context = appContext.reactContext ?: run {
                    promise.reject("ERR_NO_CONTEXT", "React Context is not available", null)
                    return@AsyncFunction
                }

                val trimmedPath = filePath.trim()
                if (trimmedPath.isEmpty()) {
                    promise.reject("ERR_INVALID_PATH", "File path cannot be empty", null)
                    return@AsyncFunction
                }

                val resolved = resolveContentUri(context, trimmedPath, options)
                if (resolved == null) {
                    promise.reject("ERR_FILE_NOT_FOUND", "File not found at path: $filePath", null)
                    return@AsyncFunction
                }

                val (targetUri, mimeType) = resolved

                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(targetUri, mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }

                // Grant read URI permission to all resolving apps
                val resInfoList = context.packageManager.queryIntentActivities(viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
                for (resolveInfo in resInfoList) {
                    val packageName = resolveInfo.activityInfo.packageName
                    context.grantUriPermission(packageName, targetUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

                val showOpenWithDialog = (options?.get("showOpenWithDialog") as? Boolean) ?: false
                val displayName = options?.get("displayName") as? String ?: "Mở bằng"

                val finalIntent = if (showOpenWithDialog) {
                    Intent.createChooser(viewIntent, displayName).apply {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                } else {
                    viewIntent
                }

                val currentActivity = appContext.currentActivity
                if (currentActivity != null) {
                    currentActivity.startActivity(finalIntent)
                } else {
                    context.startActivity(finalIntent)
                }

                promise.resolve(null)
            } catch (e: ActivityNotFoundException) {
                promise.reject("ERR_NO_APP", "No app available to open this file", e)
            } catch (e: Exception) {
                promise.reject("ERR_FAILED_OPEN", "Failed to open file: ${e.message}", e)
            }
        }
    }

    private fun resolveContentUri(context: Context, filePath: String, options: Map<String, Any>?): Pair<Uri, String>? {
        // 1. If it is a content:// URI from Android Document/Media Provider
        if (filePath.startsWith("content://")) {
            val contentUri = Uri.parse(filePath)
            var mimeType: String? = null
            var fileName: String? = options?.get("displayName") as? String

            try {
                mimeType = context.contentResolver.getType(contentUri)
                if (fileName.isNullOrEmpty()) {
                    context.contentResolver.query(contentUri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIndex != -1) {
                                fileName = cursor.getString(nameIndex)
                            }
                        }
                    }
                }
            } catch (_: Exception) {}

            // Cache content:// stream to local file so 3rd-party apps (WPS, Word, etc.) can always access it
            val cachedResult = copyContentUriToCache(context, contentUri, fileName)
            if (cachedResult != null) {
                val effectiveMime = mimeType ?: getMimeType(fileName ?: cachedResult.second)
                return Pair(cachedResult.first, effectiveMime)
            }

            val finalMime = mimeType ?: getMimeType(fileName ?: filePath)
            return Pair(contentUri, finalMime)
        }

        // 2. If it is a file:// URI or local filesystem path
        var cleanPath = filePath
        if (cleanPath.startsWith("file://")) {
            cleanPath = cleanPath.substring(7)
            while (cleanPath.startsWith("//")) {
                cleanPath = cleanPath.substring(1)
            }
        }

        val decodedPath = try {
            java.net.URLDecoder.decode(cleanPath, "UTF-8")
        } catch (_: Exception) {
            cleanPath
        }

        val file = when {
            File(cleanPath).exists() -> File(cleanPath)
            File(decodedPath).exists() -> File(decodedPath)
            else -> null
        } ?: return null

        val authority = "${context.packageName}.provider"
        val targetUri = FileProvider.getUriForFile(context, authority, file)
        val mimeType = getMimeType(file.name)

        return Pair(targetUri, mimeType)
    }

    private fun copyContentUriToCache(context: Context, uri: Uri, originalName: String?): Pair<Uri, String>? {
        return try {
            val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
            if (inputStream == null) return null

            val name = originalName ?: "view_${System.currentTimeMillis()}"
            val safeName = name.replace(Regex("[/\\\\?%*:|\"<>]"), "_")
            val cacheFile = File(context.cacheDir, safeName)

            inputStream.use { input ->
                FileOutputStream(cacheFile).use { output ->
                    input.copyTo(output)
                }
            }

            val authority = "${context.packageName}.provider"
            val fileProviderUri = FileProvider.getUriForFile(context, authority, cacheFile)
            Pair(fileProviderUri, safeName)
        } catch (_: Exception) {
            null
        }
    }

    private fun getMimeType(fileNameOrPath: String): String {
        val extension = MimeTypeMap.getFileExtensionFromUrl(fileNameOrPath)?.lowercase()
            ?: File(fileNameOrPath).extension.lowercase()
        return if (extension.isNotEmpty()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "*/*"
        } else {
            "*/*"
        }
    }
}
