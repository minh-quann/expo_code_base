package com.minhquan.expobase.customdocumentpicker

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import expo.modules.kotlin.Promise
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

class CustomDocumentPickerModule : Module() {
    private val promiseLock = Any()
    private var pendingPromise: Promise? = null
    private var pendingCopyToCache: Boolean = true
    private var pendingTypes: List<String> = emptyList()
    private var processingJob: Job? = null

    companion object {
        private const val PICKER_REQUEST_CODE = 41258
        private const val BUFFER_SIZE = 64 * 1024
    }

    override fun definition() = ModuleDefinition {
        Name("CustomDocumentPicker")

        OnDestroy {
            synchronized(promiseLock) {
                processingJob?.cancel()
                processingJob = null
                pendingPromise?.reject("ERR_DESTROYED", "Document picker was destroyed before completing", null)
                pendingPromise = null
                pendingTypes = emptyList()
            }
        }

        OnActivityResult { _, payload ->
            if (payload.requestCode == PICKER_REQUEST_CODE) {
                val promise: Promise
                val copyToCache: Boolean
                val requestedTypes: List<String>

                synchronized(promiseLock) {
                    promise = pendingPromise ?: return@OnActivityResult
                    pendingPromise = null
                    copyToCache = pendingCopyToCache
                    requestedTypes = pendingTypes
                    pendingTypes = emptyList()
                }

                if (payload.resultCode == Activity.RESULT_CANCELED) {
                    promise.reject("OPERATION_CANCELED", "User canceled document picker", null)
                    return@OnActivityResult
                }

                if (payload.resultCode != Activity.RESULT_OK) {
                    promise.reject(
                        "ERR_FAILED_PICK",
                        "Document picker returned error result code: ${payload.resultCode}",
                        null
                    )
                    return@OnActivityResult
                }

                val dataIntent = payload.data
                val uris = LinkedHashSet<Uri>()

                // ClipData takes precedence for multiple files, avoiding duplicate items
                dataIntent?.clipData?.let { clipData ->
                    for (i in 0 until clipData.itemCount) {
                        clipData.getItemAt(i)?.uri?.let { uris.add(it) }
                    }
                }
                if (uris.isEmpty()) {
                    dataIntent?.data?.let { uris.add(it) }
                }

                if (uris.isEmpty()) {
                    promise.reject("OPERATION_CANCELED", "No documents selected", null)
                    return@OnActivityResult
                }

                val ctx = appContext.reactContext ?: run {
                    promise.reject("ERR_NO_CONTEXT", "React Context is null", null)
                    return@OnActivityResult
                }

                // Use managed backgroundCoroutineScope tied to AppContext lifecycle
                processingJob?.cancel()
                processingJob = appContext.backgroundCoroutineScope.launch {
                    try {
                        val results = uris.map { uri ->
                            processPickedUri(ctx, uri, copyToCache, requestedTypes)
                        }
                        promise.resolve(results)
                    } catch (e: Exception) {
                        promise.reject("ERR_PROCESS_FILE", "Failed to process picked document: ${e.message}", e)
                    } finally {
                        synchronized(promiseLock) {
                            processingJob = null
                        }
                    }
                }
            }
        }

        AsyncFunction("pick") { options: Map<String, Any?>?, promise: Promise ->
            synchronized(promiseLock) {
                if (pendingPromise != null) {
                    promise.reject(
                        "ASYNC_OP_IN_PROGRESS",
                        "Another document picker operation is already in progress",
                        null
                    )
                    return@AsyncFunction
                }

                val currentActivity = appContext.currentActivity ?: run {
                    promise.reject("ERR_NO_ACTIVITY", "Current activity is not available", null)
                    return@AsyncFunction
                }

                @Suppress("UNCHECKED_CAST")
                val rawTypes = (options?.get("type") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                val normalizedTypes = normalizeMimeTypes(rawTypes)
                val allowMultiSelection = (options?.get("allowMultiSelection") as? Boolean) ?: false
                val copyToCache = (options?.get("copyToCache") as? Boolean) ?: true

                pendingPromise = promise
                pendingCopyToCache = copyToCache
                pendingTypes = normalizedTypes

                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiSelection)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)

                    if (normalizedTypes.isEmpty() || normalizedTypes.contains("*/*")) {
                        type = "*/*"
                    } else if (normalizedTypes.size == 1) {
                        type = normalizedTypes[0]
                        putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(normalizedTypes[0]))
                    } else {
                        type = "*/*"
                        putExtra(Intent.EXTRA_MIME_TYPES, normalizedTypes.toTypedArray())
                    }
                }

                try {
                    currentActivity.startActivityForResult(intent, PICKER_REQUEST_CODE)
                } catch (_: Exception) {
                    // Fallback to ACTION_GET_CONTENT on devices/ROMs with stripped DocumentsUI
                    try {
                        val fallbackIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiSelection)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            if (normalizedTypes.isEmpty() || normalizedTypes.contains("*/*")) {
                                type = "*/*"
                            } else if (normalizedTypes.size == 1) {
                                type = normalizedTypes[0]
                                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(normalizedTypes[0]))
                            } else {
                                type = "*/*"
                                putExtra(Intent.EXTRA_MIME_TYPES, normalizedTypes.toTypedArray())
                            }
                        }
                        val chooserIntent = Intent.createChooser(fallbackIntent, null)
                        currentActivity.startActivityForResult(chooserIntent, PICKER_REQUEST_CODE)
                    } catch (e: Exception) {
                        synchronized(promiseLock) {
                            pendingPromise = null
                            pendingTypes = emptyList()
                        }
                        promise.reject("ERR_FAILED_PICK", "Failed to start document picker intent: ${e.message}", e)
                    }
                }
            }
        }
    }

    private fun processPickedUri(
        context: Context,
        uri: Uri,
        copyToCache: Boolean,
        requestedTypes: List<String>
    ): Map<String, Any?> {
        val contentResolver = context.contentResolver
        var displayName: String? = null
        var size: Long? = null

        // Attempt taking persistable permission for content URIs
        if (ContentResolver.SCHEME_CONTENT.equals(uri.scheme, ignoreCase = true)) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                // Not all providers support persistable permissions; safe to ignore
            }
        }

        // Query metadata (file scheme vs content scheme)
        if (ContentResolver.SCHEME_FILE.equals(uri.scheme, ignoreCase = true) || uri.scheme == null) {
            try {
                val file = File(uri.path ?: "")
                if (file.exists()) {
                    displayName = file.name
                    size = file.length()
                }
            } catch (_: Exception) {}
        } else if (ContentResolver.SCHEME_CONTENT.equals(uri.scheme, ignoreCase = true)) {
            try {
                contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx != -1 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx)
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx != -1 && !cursor.isNull(sizeIdx)) {
                            size = cursor.getLong(sizeIdx)
                        }
                    }
                }
            } catch (_: Exception) {}

            // Fallback for file size via openFileDescriptor if cursor returned null or 0
            if (size == null || size == 0L) {
                try {
                    contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        val statSize = pfd.statSize
                        if (statSize > 0) {
                            size = statSize
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        val fallbackName = displayName
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "document_${System.currentTimeMillis()}"

        val mimeType = try {
            contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        } ?: getMimeTypeFromFileName(fallbackName)

        var finalUri = uri.toString()
        var fileCopyUri: String? = null

        if (copyToCache) {
            var targetFile: File? = null
            try {
                val cacheDir = File(context.cacheDir, "custom_document_picker").apply { mkdirs() }
                val safeName = sanitizeFileName(fallbackName)
                val ext = getExtensionFromMime(mimeType)
                val fileWithExt = if (safeName.contains('.') || ext.isNullOrEmpty()) {
                    safeName
                } else {
                    "$safeName.$ext"
                }

                val candidate = File(cacheDir, "${UUID.randomUUID()}_$fileWithExt")

                // Guard against path traversal attacks
                if (!candidate.canonicalPath.startsWith(cacheDir.canonicalPath)) {
                    throw SecurityException("Path traversal attempt detected in filename: $fallbackName")
                }
                targetFile = candidate

                val inputStream = contentResolver.openInputStream(uri)
                    ?: throw IOException("Unable to open input stream for URI: $uri")

                inputStream.use { input ->
                    FileOutputStream(candidate).use { output ->
                        input.copyTo(output, bufferSize = BUFFER_SIZE)
                    }
                }

                if (size == null || size == 0L) {
                    size = candidate.length()
                }

                val cachedFileUri = Uri.fromFile(candidate).toString()
                fileCopyUri = cachedFileUri
                finalUri = cachedFileUri
            } catch (_: Exception) {
                // Clean up partial or failed copy to prevent memory/disk bloat
                targetFile?.let {
                    if (it.exists()) {
                        it.delete()
                    }
                }
                fileCopyUri = null
            }
        }

        val hasRequestedType = isTypeMatched(mimeType, requestedTypes)

        return mapOf(
            "uri" to finalUri,
            "fileCopyUri" to fileCopyUri,
            "name" to (displayName ?: fallbackName),
            "size" to (size ?: 0L),
            "type" to mimeType,
            "nativeType" to mimeType,
            "hasRequestedType" to hasRequestedType
        )
    }

    private fun sanitizeFileName(rawName: String?): String {
        if (rawName.isNullOrBlank()) {
            return "document_${System.currentTimeMillis()}"
        }
        val baseName = File(rawName).name.trim()
        val sanitized = baseName
            .replace(Regex("[/\\\\?%*:|\"<>\\p{Cntrl}]"), "_")
            .replace(Regex("^\\.+"), "")

        return if (sanitized.isBlank() || sanitized.all { it == '.' || it == '_' }) {
            "document_${System.currentTimeMillis()}"
        } else {
            sanitized
        }
    }

    private fun getMimeTypeFromFileName(fileName: String): String {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        if (extension.isNotEmpty()) {
            val fromMap = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            if (fromMap != null) return fromMap
        }
        return "application/octet-stream"
    }

    private fun getExtensionFromMime(mimeType: String): String? {
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
    }

    private fun normalizeMimeTypes(types: List<String>): List<String> {
        if (types.isEmpty() || types.contains("*/*")) {
            return listOf("*/*")
        }
        return types.map { raw ->
            val trimmed = raw.trim()
            if (trimmed.contains("/")) {
                trimmed
            } else {
                val cleanExt = trimmed.removePrefix(".").lowercase()
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(cleanExt)
                    ?: mapUTTypeToMime(cleanExt)
                    ?: trimmed
            }
        }
    }

    private fun mapUTTypeToMime(utiOrExt: String): String? {
        return when (utiOrExt) {
            "public.item" -> "*/*"
            "public.image" -> "image/*"
            "public.audio" -> "audio/*"
            "public.movie", "public.video" -> "video/*"
            "public.plain-text" -> "text/plain"
            "public.json" -> "application/json"
            "public.comma-separated-values-text" -> "text/csv"
            "com.adobe.pdf" -> "application/pdf"
            "com.microsoft.word.doc" -> "application/msword"
            "org.openxmlformats.wordprocessingml.document" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "com.microsoft.excel.xls" -> "application/vnd.ms-excel"
            "org.openxmlformats.spreadsheetml.sheet" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "com.microsoft.powerpoint.ppt" -> "application/vnd.ms-powerpoint"
            "org.openxmlformats.presentationml.presentation" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "public.zip-archive" -> "application/zip"
            else -> null
        }
    }

    private fun isTypeMatched(mimeType: String, requestedTypes: List<String>): Boolean {
        if (requestedTypes.isEmpty() || requestedTypes.contains("*/*")) {
            return true
        }
        for (req in requestedTypes) {
            if (req == "*/*" || req.equals(mimeType, ignoreCase = true)) {
                return true
            }
            if (req.endsWith("/*")) {
                val prefix = req.substringBefore('/')
                if (mimeType.startsWith("$prefix/", ignoreCase = true)) {
                    return true
                }
            }
        }
        return false
    }
}
