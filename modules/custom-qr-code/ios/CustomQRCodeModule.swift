import ExpoModulesCore
import UIKit

struct QRCodeOptionsRecord: Record {
    @Field var size: Double = 200
    @Field var color: String = "#000000"
    @Field var backgroundColor: String = "#FFFFFF"
    @Field var ecl: String = "H"
    @Field var logoUri: String? = nil
    @Field var logoSize: Double = 42
    @Field var logoBackgroundColor: String = "#FFFFFF"
    @Field var logoBorderRadius: Double = 8
    @Field var logoMargin: Double = 2
}

public class CustomQRCodeModule: Module {
    public func definition() -> ModuleDefinition {
        Name("CustomQRCodeModule")

        View(CustomQRCodeView.self) {
            Prop("value") { (view: CustomQRCodeView, prop: String) in
                view.value = prop
            }
            Prop("size") { (view: CustomQRCodeView, prop: Double) in
                view.qrSize = CGFloat(prop)
            }
            Prop("color") { (view: CustomQRCodeView, prop: String) in
                view.color = prop
            }
            Prop("backgroundColor") { (view: CustomQRCodeView, prop: String) in
                view.qrBackgroundColor = prop
            }
            Prop("ecl") { (view: CustomQRCodeView, prop: String) in
                view.ecl = prop
            }
            Prop("logoUri") { (view: CustomQRCodeView, prop: String?) in
                view.logoUri = prop
            }
            Prop("logoSize") { (view: CustomQRCodeView, prop: Double) in
                view.logoSize = CGFloat(prop)
            }
            Prop("logoBackgroundColor") { (view: CustomQRCodeView, prop: String) in
                view.logoBackgroundColor = prop
            }
            Prop("logoBorderRadius") { (view: CustomQRCodeView, prop: Double) in
                view.logoBorderRadius = CGFloat(prop)
            }
            Prop("logoMargin") { (view: CustomQRCodeView, prop: Double) in
                view.logoMargin = CGFloat(prop)
            }
        }

        AsyncFunction("generateBase64") { (value: String, options: QRCodeOptionsRecord) -> String in
            guard let image = CustomQRCodeGenerator.generateQRCode(
                value: value,
                size: CGFloat(options.size),
                colorHex: options.color,
                backgroundColorHex: options.backgroundColor,
                ecl: options.ecl,
                logoUri: options.logoUri,
                logoSize: CGFloat(options.logoSize),
                logoBackgroundColorHex: options.logoBackgroundColor,
                logoBorderRadius: CGFloat(options.logoBorderRadius),
                logoMargin: CGFloat(options.logoMargin)
            ), let data = image.pngData() else {
                return ""
            }
            return data.base64EncodedString()
        }

        AsyncFunction("saveToFile") { (value: String, fileName: String, options: QRCodeOptionsRecord) -> String in
            guard let image = CustomQRCodeGenerator.generateQRCode(
                value: value,
                size: CGFloat(options.size),
                colorHex: options.color,
                backgroundColorHex: options.backgroundColor,
                ecl: options.ecl,
                logoUri: options.logoUri,
                logoSize: CGFloat(options.logoSize),
                logoBackgroundColorHex: options.logoBackgroundColor,
                logoBorderRadius: CGFloat(options.logoBorderRadius),
                logoMargin: CGFloat(options.logoMargin)
            ), let data = image.pngData() else {
                throw NSError(domain: "CustomQRCode", code: 500, userInfo: [NSLocalizedDescriptionKey: "Failed to generate QR image"])
            }

            let documentsDirectory = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
            let fileURL = documentsDirectory.appendingPathComponent(fileName)
            try data.write(to: fileURL)
            return fileURL.path
        }
    }
}
