import ExpoModulesCore
import UIKit

public class CustomQRCodeView: ExpoView {
    private let imageView = UIImageView()

    var value: String = "" {
        didSet { renderQRCode() }
    }
    var qrSize: CGFloat = 200 {
        didSet { renderQRCode() }
    }
    var color: String = "#000000" {
        didSet { renderQRCode() }
    }
    var qrBackgroundColor: String = "#FFFFFF" {
        didSet { renderQRCode() }
    }
    var ecl: String = "H" {
        didSet { renderQRCode() }
    }
    var logoUri: String? = nil {
        didSet { renderQRCode() }
    }
    var logoSize: CGFloat = 42 {
        didSet { renderQRCode() }
    }
    var logoBackgroundColor: String = "#FFFFFF" {
        didSet { renderQRCode() }
    }
    var logoBorderRadius: CGFloat = 8 {
        didSet { renderQRCode() }
    }
    var logoMargin: CGFloat = 2 {
        didSet { renderQRCode() }
    }

    private var currentImage: UIImage?

    public required init(appContext: AppContext? = nil) {
        super.init(appContext: appContext)
        imageView.contentMode = .scaleAspectFit
        imageView.translatesAutoresizingMaskIntoConstraints = false
        addSubview(imageView)

        NSLayoutConstraint.activate([
            imageView.topAnchor.constraint(equalTo: topAnchor),
            imageView.bottomAnchor.constraint(equalTo: bottomAnchor),
            imageView.leadingAnchor.constraint(equalTo: leadingAnchor),
            imageView.trailingAnchor.constraint(equalTo: trailingAnchor),
        ])
    }

    public func renderQRCode() {
        guard !value.isEmpty else {
            imageView.image = nil
            currentImage = nil
            return
        }

        let image = CustomQRCodeGenerator.generateQRCode(
            value: value,
            size: qrSize,
            colorHex: color,
            backgroundColorHex: qrBackgroundColor,
            ecl: ecl,
            logoUri: logoUri,
            logoSize: logoSize,
            logoBackgroundColorHex: logoBackgroundColor,
            logoBorderRadius: logoBorderRadius,
            logoMargin: logoMargin
        )
        currentImage = image
        imageView.image = image
    }

    public func getBase64() -> String {
        guard let data = currentImage?.pngData() else { return "" }
        return data.base64EncodedString()
    }
}
