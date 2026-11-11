import Foundation
import UIKit
import CoreImage

public class CustomQRCodeGenerator {

    public static func generateQRCode(
        value: String,
        size: CGFloat = 200,
        colorHex: String = "#000000",
        backgroundColorHex: String = "#FFFFFF",
        ecl: String = "H",
        logoUri: String? = nil,
        logoSize: CGFloat = 42,
        logoBackgroundColorHex: String = "#FFFFFF",
        logoBorderRadius: CGFloat = 8,
        logoMargin: CGFloat = 2
    ) -> UIImage? {
        guard !value.isEmpty, let data = value.data(using: .utf8) else { return nil }

        guard let filter = CIFilter(name: "CIQRCodeGenerator") else { return nil }
        filter.setValue(data, forKey: "inputMessage")
        filter.setValue(ecl, forKey: "inputCorrectionLevel")

        guard let outputCIImage = filter.outputImage else { return nil }

        // Color filter (CIFalseColor)
        let fgColor = CIColor(color: UIColor(hex: colorHex) ?? .black)
        let bgColor = CIColor(color: UIColor(hex: backgroundColorHex) ?? .white)

        let colorFilter = CIFilter(name: "CIFalseColor")
        colorFilter?.setValue(outputCIImage, forKey: "inputImage")
        colorFilter?.setValue(fgColor, forKey: "inputColor0")
        colorFilter?.setValue(bgColor, forKey: "inputColor1")

        guard let coloredCIImage = colorFilter?.outputImage else { return nil }

        let extent = coloredCIImage.extent
        let scaleX = size / extent.size.width
        let scaleY = size / extent.size.height
        let transformedImage = coloredCIImage.transformed(by: CGAffineTransform(scaleX: scaleX, y: scaleY))

        let context = CIContext()
        guard let cgImage = context.createCGImage(transformedImage, from: CGRect(x: 0, y: 0, width: size, height: size)) else {
            return nil
        }

        var qrImage = UIImage(cgImage: cgImage)

        // Draw logo in center if present
        if let logoUri = logoUri, let logoImage = loadLogoImage(uri: logoUri) {
            let renderer = UIGraphicsImageRenderer(size: CGSize(width: size, height: size))
            qrImage = renderer.image { ctx in
                qrImage.draw(in: CGRect(x: 0, y: 0, width: size, height: size))

                let totalLogoSize = logoSize + (logoMargin * 2)
                let logoOriginX = (size - totalLogoSize) / 2
                let logoOriginY = (size - totalLogoSize) / 2
                let bgRect = CGRect(x: logoOriginX, y: logoOriginY, width: totalLogoSize, height: totalLogoSize)

                // Background container for logo
                let logoBgColor = UIColor(hex: logoBackgroundColorHex) ?? .white
                let bgPath = UIBezierPath(roundedRect: bgRect, cornerRadius: logoBorderRadius)
                logoBgColor.setFill()
                bgPath.fill()

                // Draw logo with corner radius
                let logoRect = CGRect(
                    x: logoOriginX + logoMargin,
                    y: logoOriginY + logoMargin,
                    width: logoSize,
                    height: logoSize
                )
                let clipPath = UIBezierPath(roundedRect: logoRect, cornerRadius: logoBorderRadius)
                ctx.cgContext.saveGState()
                clipPath.addClip()
                logoImage.draw(in: logoRect)
                ctx.cgContext.restoreGState()
            }
        }

        return qrImage
    }

    private static func loadLogoImage(uri: String) -> UIImage? {
        if uri.starts(with: "data:image") {
            guard let base64String = uri.components(separatedBy: "base64,").last,
                  let data = Data(base64Encoded: base64String) else {
                return nil
            }
            return UIImage(data: data)
        } else if uri.starts(with: "file://") {
            guard let url = URL(string: uri), let data = try? Data(contentsOf: url) else { return nil }
            return UIImage(data: data)
        } else if uri.starts(with: "http://") || uri.starts(with: "https://") {
            guard let url = URL(string: uri), let data = try? Data(contentsOf: url) else { return nil }
            return UIImage(data: data)
        } else {
            return UIImage(named: uri) ?? UIImage(contentsOfFile: uri)
        }
    }
}

extension UIColor {
    convenience init?(hex: String) {
        var cString = hex.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        if cString.hasPrefix("#") {
            cString.remove(at: cString.startIndex)
        }
        guard cString.count == 6 || cString.count == 8 else { return nil }

        var rgbValue: UInt64 = 0
        Scanner(string: cString).scanHexInt64(&rgbValue)

        if cString.count == 6 {
            self.init(
                red: CGFloat((rgbValue & 0xFF0000) >> 16) / 255.0,
                green: CGFloat((rgbValue & 0x00FF00) >> 8) / 255.0,
                blue: CGFloat(rgbValue & 0x0000FF) / 255.0,
                alpha: 1.0
            )
        } else {
            self.init(
                red: CGFloat((rgbValue & 0xFF000000) >> 24) / 255.0,
                green: CGFloat((rgbValue & 0x00FF0000) >> 16) / 255.0,
                blue: CGFloat((rgbValue & 0x0000FF00) >> 8) / 255.0,
                alpha: CGFloat(rgbValue & 0x000000FF) / 255.0
            )
        }
    }
}
