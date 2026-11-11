package com.minhquan.expobase.custominlinepdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.view.ViewGroup
import expo.modules.kotlin.AppContext
import expo.modules.kotlin.viewevent.EventDispatcher
import expo.modules.kotlin.views.ExpoView
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min

class CustomInlinePdfView(context: Context, appContext: AppContext) : ExpoView(context, appContext) {
    val onLoadProgress by EventDispatcher()
    val onLoadComplete by EventDispatcher()
    val onError by EventDispatcher()
    val onPageSingleTap by EventDispatcher()

    private val touchImageView = TouchImageView(context)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var pdfRenderer: PdfRenderer? = null
    private var fileDescriptor: ParcelFileDescriptor? = null
    private var renderedBitmap: Bitmap? = null

    private var sourceUrl: String = ""
    private var maxScaleFactor: Float = 5.0f

    init {
        touchImageView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        touchImageView.onSingleTap = {
            onPageSingleTap(mapOf<String, Any>())
        }
        addView(touchImageView)
    }

    fun setSource(source: String) {
        if (source == sourceUrl) return
        sourceUrl = source
        loadPdf()
    }

    fun setMaxScale(scale: Float) {
        maxScaleFactor = max(1.0f, scale)
        touchImageView.maxScaleFactor = maxScaleFactor
    }

    private fun loadPdf() {
        val trimmed = sourceUrl.trim()
        if (trimmed.isEmpty()) return

        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            loadRemotePdf(trimmed)
        } else {
            loadLocalPdf(trimmed)
        }
    }

    private fun loadRemotePdf(urlStr: String) {
        thread {
            try {
                val hash = md5(urlStr)
                val cacheFile = File(context.cacheDir, "pdf_$hash.pdf")

                if (cacheFile.exists() && cacheFile.length() > 0) {
                    mainHandler.post {
                        onLoadProgress(mapOf("percent" to 100))
                    }
                    renderLocalFile(cacheFile)
                    return@thread
                }

                val url = URL(urlStr)
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 15000
                    requestMethod = "GET"
                }

                val totalLength = connection.contentLength
                val inputStream = connection.inputStream
                val outputStream = FileOutputStream(cacheFile)

                val buffer = ByteArray(8192)
                var bytesRead: Int
                var totalDownloaded = 0L

                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    outputStream.write(buffer, 0, bytesRead)
                    totalDownloaded += bytesRead
                    if (totalLength > 0) {
                        val progress = ((totalDownloaded.toDouble() / totalLength.toDouble()) * 100).toInt()
                        mainHandler.post {
                            onLoadProgress(mapOf("percent" to progress))
                        }
                    }
                }

                outputStream.flush()
                outputStream.close()
                inputStream.close()

                renderLocalFile(cacheFile)
            } catch (e: Exception) {
                mainHandler.post {
                    onError(mapOf("message" to (e.message ?: "Failed to download PDF")))
                }
            }
        }
    }

    private fun loadLocalPdf(path: String) {
        thread {
            try {
                var cleanPath = path
                if (cleanPath.startsWith("file://")) {
                    cleanPath = cleanPath.substring(7)
                }

                val decodedPath = try {
                    java.net.URLDecoder.decode(cleanPath, "UTF-8")
                } catch (_: Exception) {
                    cleanPath
                }

                val file = when {
                    File(cleanPath).exists() -> File(cleanPath)
                    File(decodedPath).exists() -> File(decodedPath)
                    cleanPath.startsWith("content://") -> null
                    else -> null
                }

                if (file != null) {
                    renderLocalFile(file)
                } else if (path.startsWith("content://")) {
                    val pfd = context.contentResolver.openFileDescriptor(Uri.parse(path), "r")
                    if (pfd != null) {
                        renderFileDescriptor(pfd, path)
                    } else {
                        mainHandler.post {
                            onError(mapOf("message" to "Cannot open content URI: $path"))
                        }
                    }
                } else {
                    mainHandler.post {
                        onError(mapOf("message" to "File not found: $path"))
                    }
                }
            } catch (e: Exception) {
                mainHandler.post {
                    onError(mapOf("message" to (e.message ?: "Failed to load PDF")))
                }
            }
        }
    }

    private fun renderLocalFile(file: File) {
        try {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderFileDescriptor(pfd, file.absolutePath)
        } catch (e: Exception) {
            onError(mapOf("message" to (e.message ?: "Cannot open local PDF file")))
        }
    }

    private fun renderFileDescriptor(pfd: ParcelFileDescriptor, path: String) {
        try {
            closeRenderer()
            fileDescriptor = pfd
            val renderer = PdfRenderer(pfd)
            pdfRenderer = renderer

            val pageCount = renderer.pageCount
            if (pageCount > 0) {
                val page = renderer.openPage(0)
                val displayMetrics = resources.displayMetrics
                val maxScreenDim = max(displayMetrics.widthPixels, displayMetrics.heightPixels)
                // Cap max dimension to 2560px for crystal-clear sharp vector graphics without exceeding Android texture buffer limits
                val maxDim = min(2560, max(1920, (maxScreenDim * 1.5f).toInt()))

                val pageWidth = max(1, page.width)
                val pageHeight = max(1, page.height)
                val aspect = pageWidth.toFloat() / pageHeight.toFloat()

                var targetWidth: Int
                var targetHeight: Int

                if (pageWidth >= pageHeight) {
                    targetWidth = min(maxDim, max(pageWidth, displayMetrics.widthPixels))
                    targetHeight = max(1, (targetWidth / aspect).toInt())
                    if (targetHeight > maxDim) {
                        targetHeight = maxDim
                        targetWidth = max(1, (targetHeight * aspect).toInt())
                    }
                } else {
                    targetHeight = min(maxDim, max(pageHeight, displayMetrics.heightPixels))
                    targetWidth = max(1, (targetHeight * aspect).toInt())
                    if (targetWidth > maxDim) {
                        targetWidth = maxDim
                        targetHeight = max(1, (targetWidth / aspect).toInt())
                    }
                }

                val finalWidth = min(maxDim, max(1, targetWidth))
                val finalHeight = min(maxDim, max(1, targetHeight))

                val bitmap = Bitmap.createBitmap(finalWidth, finalHeight, Bitmap.Config.ARGB_8888)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()

                renderedBitmap = bitmap

                mainHandler.post {
                    touchImageView.setImageBitmap(bitmap)
                    touchImageView.resetZoom()
                    onLoadComplete(mapOf("numberOfPages" to pageCount, "path" to path))
                }
            }
        } catch (e: Exception) {
            mainHandler.post {
                onError(mapOf("message" to (e.message ?: "Failed to render PDF page")))
            }
        }
    }

    private fun closeRenderer() {
        renderedBitmap?.recycle()
        renderedBitmap = null
        try {
            pdfRenderer?.close()
            pdfRenderer = null
            fileDescriptor?.close()
            fileDescriptor = null
        } catch (_: Exception) {}
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        closeRenderer()
    }

    private fun md5(str: String): String {
        val digest = MessageDigest.getInstance("MD5")
        val bytes = digest.digest(str.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
