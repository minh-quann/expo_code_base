package com.minhquan.expobase.qrcode

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.util.Base64
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URL

object QRCodeGenerator {

    fun generateQRCodeBitmap(
        context: Context,
        value: String,
        size: Int = 200,
        colorHex: String = "#000000",
        backgroundColorHex: String = "#FFFFFF",
        eclString: String = "H",
        logoUri: String? = null,
        logoSize: Int = 42,
        logoBackgroundColorHex: String = "#FFFFFF",
        logoBorderRadius: Float = 8f,
        logoMargin: Float = 2f
    ): Bitmap {
        val ecl = when (eclString.uppercase()) {
            "L" -> ErrorCorrectionLevel.L
            "M" -> ErrorCorrectionLevel.M
            "Q" -> ErrorCorrectionLevel.Q
            else -> ErrorCorrectionLevel.H
        }

        val hints = HashMap<EncodeHintType, Any>().apply {
            put(EncodeHintType.ERROR_CORRECTION, ecl)
            put(EncodeHintType.CHARACTER_SET, "UTF-8")
            put(EncodeHintType.MARGIN, 0)
        }

        val writer = QRCodeWriter()
        val bitMatrix = writer.encode(value, BarcodeFormat.QR_CODE, size, size, hints)

        val qrWidth = bitMatrix.width
        val qrHeight = bitMatrix.height
        val pixels = IntArray(qrWidth * qrHeight)

        val dotColor = parseColor(colorHex, Color.BLACK)
        val bgColor = parseColor(backgroundColorHex, Color.WHITE)

        for (y in 0 until qrHeight) {
            val offset = y * qrWidth
            for (x in 0 until qrWidth) {
                pixels[offset + x] = if (bitMatrix.get(x, y)) dotColor else bgColor
            }
        }

        val bitmap = Bitmap.createBitmap(qrWidth, qrHeight, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, qrWidth, 0, 0, qrWidth, qrHeight)

        // Embed Logo in the center if provided
        if (!logoUri.isNullOrEmpty()) {
            val logoBitmap = loadBitmap(context, logoUri)
            if (logoBitmap != null) {
                val canvas = Canvas(bitmap)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)

                val logoBgColor = parseColor(logoBackgroundColorHex, Color.WHITE)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = logoBgColor
                    style = Paint.Style.FILL
                }

                val totalLogoWidth = logoSize + (logoMargin * 2)
                val left = (qrWidth - totalLogoWidth) / 2f
                val top = (qrHeight - totalLogoWidth) / 2f
                val right = left + totalLogoWidth
                val bottom = top + totalLogoWidth

                // Draw background round rect for logo
                val bgRect = RectF(left, top, right, bottom)
                canvas.drawRoundRect(bgRect, logoBorderRadius, logoBorderRadius, bgPaint)

                // Scale and round the logo
                val innerLeft = left + logoMargin
                val innerTop = top + logoMargin
                val innerRight = innerLeft + logoSize
                val innerBottom = innerTop + logoSize
                val innerRect = RectF(innerLeft, innerTop, innerRight, innerBottom)

                val scaledLogo = Bitmap.createScaledBitmap(logoBitmap, logoSize, logoSize, true)
                val roundedLogo = getRoundedCornerBitmap(scaledLogo, logoBorderRadius)
                canvas.drawBitmap(roundedLogo, innerLeft, innerTop, paint)
            }
        }

        return bitmap
    }

    fun bitmapToBase64(bitmap: Bitmap): String {
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    }

    private fun parseColor(hex: String, defaultColor: Int): Int {
        return try {
            Color.parseColor(hex)
        } catch (e: Exception) {
            defaultColor
        }
    }

    private fun loadBitmap(context: Context, uriString: String): Bitmap? {
        return try {
            when {
                uriString.startsWith("data:image") -> {
                    val base64Data = uriString.substringAfter("base64,")
                    val decoded = Base64.decode(base64Data, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(decoded, 0, decoded.size)
                }
                uriString.startsWith("http://") || uriString.startsWith("https://") -> {
                    val url = URL(uriString)
                    val connection = url.openConnection()
                    connection.connectTimeout = 3000
                    connection.readTimeout = 3000
                    val input: InputStream = connection.getInputStream()
                    BitmapFactory.decodeStream(input)
                }
                uriString.startsWith("file://") || uriString.startsWith("content://") -> {
                    val uri = Uri.parse(uriString)
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                uriString.startsWith("asset:/") -> {
                    val assetPath = uriString.removePrefix("asset:/").removePrefix("/")
                    context.assets.open(assetPath).use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                else -> {
                    // Try resource by name
                    val resId = context.resources.getIdentifier(
                        uriString.substringBeforeLast("."),
                        "drawable",
                        context.packageName
                    )
                    if (resId != 0) {
                        BitmapFactory.decodeResource(context.resources, resId)
                    } else {
                        // File path fallback
                        BitmapFactory.decodeFile(uriString)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun getRoundedCornerBitmap(bitmap: Bitmap, cornerRadius: Float): Bitmap {
        val output = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = Rect(0, 0, bitmap.width, bitmap.height)
        val rectF = RectF(rect)

        canvas.drawARGB(0, 0, 0, 0)
        canvas.drawRoundRect(rectF, cornerRadius, cornerRadius, paint)

        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(bitmap, rect, rect, paint)

        return output
    }
}
