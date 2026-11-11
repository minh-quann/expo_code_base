package com.minhquan.expobase.qrcode

import android.content.Context
import android.graphics.Bitmap
import android.widget.ImageView
import expo.modules.kotlin.AppContext
import expo.modules.kotlin.views.ExpoView

class CustomQRCodeView(context: Context, appContext: AppContext) : ExpoView(context, appContext) {

    val imageView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.FIT_CENTER
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    }

    var value: String = ""
        set(newVal) {
            field = newVal
            renderQRCode()
        }

    var qrSize: Int = 200
        set(newVal) {
            field = newVal
            renderQRCode()
        }

    var color: String = "#000000"
        set(newVal) {
            field = newVal
            renderQRCode()
        }

    var qrBackgroundColor: String = "#FFFFFF"
        set(newVal) {
            field = newVal
            renderQRCode()
        }

    var ecl: String = "H"
        set(newVal) {
            field = newVal
            renderQRCode()
        }

    var logoUri: String? = null
        set(newVal) {
            field = newVal
            renderQRCode()
        }

    var logoSize: Int = 42
        set(newVal) {
            field = newVal
            renderQRCode()
        }

    var logoBackgroundColor: String = "#FFFFFF"
        set(newVal) {
            field = newVal
            renderQRCode()
        }

    var logoBorderRadius: Float = 8f
        set(newVal) {
            field = newVal
            renderQRCode()
        }

    var logoMargin: Float = 2f
        set(newVal) {
            field = newVal
            renderQRCode()
        }

    private var currentBitmap: Bitmap? = null

    init {
        addView(imageView)
    }

    fun renderQRCode() {
        if (value.isEmpty()) {
            imageView.setImageDrawable(null)
            currentBitmap = null
            return
        }

        val currentValue = value
        val currentQrSize = qrSize
        val currentColor = color
        val currentBgColor = qrBackgroundColor
        val currentEcl = ecl
        val currentLogoUri = logoUri
        val currentLogoSize = logoSize
        val currentLogoBgColor = logoBackgroundColor
        val currentLogoBorderRadius = logoBorderRadius
        val currentLogoMargin = logoMargin

        Thread {
            try {
                val bitmap = QRCodeGenerator.generateQRCodeBitmap(
                    context = context,
                    value = currentValue,
                    size = currentQrSize,
                    colorHex = currentColor,
                    backgroundColorHex = currentBgColor,
                    eclString = currentEcl,
                    logoUri = currentLogoUri,
                    logoSize = currentLogoSize,
                    logoBackgroundColorHex = currentLogoBgColor,
                    logoBorderRadius = currentLogoBorderRadius,
                    logoMargin = currentLogoMargin
                )
                imageView.post {
                    if (value == currentValue) {
                        currentBitmap = bitmap
                        imageView.setImageBitmap(bitmap)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    fun getBase64(): String {
        return currentBitmap?.let { QRCodeGenerator.bitmapToBase64(it) } ?: ""
    }
}
