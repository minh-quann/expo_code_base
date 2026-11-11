package com.minhquan.expobase.qrcode

import android.graphics.Bitmap
import android.os.Environment
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import expo.modules.kotlin.records.Field
import expo.modules.kotlin.records.Record
import java.io.File
import java.io.FileOutputStream

class QRCodeOptions : Record {
    @Field var size: Int = 200
    @Field var color: String = "#000000"
    @Field var backgroundColor: String = "#FFFFFF"
    @Field var ecl: String = "H"
    @Field var logoUri: String? = null
    @Field var logoSize: Int = 42
    @Field var logoBackgroundColor: String = "#FFFFFF"
    @Field var logoBorderRadius: Float = 8f
    @Field var logoMargin: Float = 2f
}

class CustomQRCodeModule : Module() {
    override fun definition() = ModuleDefinition {
        Name("CustomQRCodeModule")

        View(CustomQRCodeView::class) {
            Prop("value") { view: CustomQRCodeView, prop: String ->
                view.value = prop
            }
            Prop("size") { view: CustomQRCodeView, prop: Int ->
                view.qrSize = prop
            }
            Prop("color") { view: CustomQRCodeView, prop: String ->
                view.color = prop
            }
            Prop("backgroundColor") { view: CustomQRCodeView, prop: String ->
                view.qrBackgroundColor = prop
            }
            Prop("ecl") { view: CustomQRCodeView, prop: String ->
                view.ecl = prop
            }
            Prop("logoUri") { view: CustomQRCodeView, prop: String? ->
                view.logoUri = prop
            }
            Prop("logoSize") { view: CustomQRCodeView, prop: Int ->
                view.logoSize = prop
            }
            Prop("logoBackgroundColor") { view: CustomQRCodeView, prop: String ->
                view.logoBackgroundColor = prop
            }
            Prop("logoBorderRadius") { view: CustomQRCodeView, prop: Float ->
                view.logoBorderRadius = prop
            }
            Prop("logoMargin") { view: CustomQRCodeView, prop: Float ->
                view.logoMargin = prop
            }
        }

        AsyncFunction("generateBase64") { value: String, options: QRCodeOptions ->
            val context = appContext.reactContext ?: throw Exception("React context not available")
            val bitmap = QRCodeGenerator.generateQRCodeBitmap(
                context = context,
                value = value,
                size = options.size,
                colorHex = options.color,
                backgroundColorHex = options.backgroundColor,
                eclString = options.ecl,
                logoUri = options.logoUri,
                logoSize = options.logoSize,
                logoBackgroundColorHex = options.logoBackgroundColor,
                logoBorderRadius = options.logoBorderRadius,
                logoMargin = options.logoMargin
            )
            QRCodeGenerator.bitmapToBase64(bitmap)
        }

        AsyncFunction("saveToFile") { value: String, fileName: String, options: QRCodeOptions ->
            val context = appContext.reactContext ?: throw Exception("React context not available")
            val bitmap = QRCodeGenerator.generateQRCodeBitmap(
                context = context,
                value = value,
                size = options.size,
                colorHex = options.color,
                backgroundColorHex = options.backgroundColor,
                eclString = options.ecl,
                logoUri = options.logoUri,
                logoSize = options.logoSize,
                logoBackgroundColorHex = options.logoBackgroundColor,
                logoBorderRadius = options.logoBorderRadius,
                logoMargin = options.logoMargin
            )

            val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val file = File(downloadDir, fileName)
            val outputStream = FileOutputStream(file)
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            outputStream.flush()
            outputStream.close()
            file.absolutePath
        }
    }
}
