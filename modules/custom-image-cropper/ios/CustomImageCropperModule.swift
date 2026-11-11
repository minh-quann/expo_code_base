import ExpoModulesCore
import UIKit

public class CustomImageCropperModule: Module {
    public func definition() -> ModuleDefinition {
        Name("CustomImageCropper")

        AsyncFunction("cropImage") { (imageUri: String, cropData: [String: Any], promise: Promise) in
            DispatchQueue.global(qos: .userInitiated).async {
                guard let image = self.loadImage(from: imageUri) else {
                    promise.reject("ERR_LOAD_IMAGE", "Could not load image from: \(imageUri)")
                    return
                }

                // Normalize orientation so crop coordinates correspond directly to 1:1 image pixels
                guard let normalizedImage = self.normalizeOrientation(image) else {
                    promise.reject("ERR_NORMALIZE", "Could not normalize image orientation")
                    return
                }

                let rotation = (cropData["rotation"] as? NSNumber)?.intValue ?? 0
                let sourceImage: UIImage
                if rotation != 0 {
                    sourceImage = self.rotateImage(normalizedImage, degrees: CGFloat(rotation)) ?? normalizedImage
                } else {
                    sourceImage = normalizedImage
                }

                guard let cgImage = sourceImage.cgImage else {
                    promise.reject("ERR_NORMALIZE", "Could not get CGImage from source image")
                    return
                }

                let offset = cropData["offset"] as? [String: Any] ?? [:]
                let size = cropData["size"] as? [String: Any] ?? [:]
                let displaySize = cropData["displaySize"] as? [String: Any]

                let imgW = CGFloat(cgImage.width)
                let imgH = CGFloat(cgImage.height)

                let rawX = (offset["x"] as? NSNumber)?.doubleValue ?? 0
                let rawY = (offset["y"] as? NSNumber)?.doubleValue ?? 0
                let rawW = (size["width"] as? NSNumber)?.doubleValue ?? Double(imgW)
                let rawH = (size["height"] as? NSNumber)?.doubleValue ?? Double(imgH)

                // Clamp bounds to avoid out-of-bounds crop
                let cropX = max(0, min(CGFloat(rawX), imgW - 1))
                let cropY = max(0, min(CGFloat(rawY), imgH - 1))
                let cropW = max(1, min(CGFloat(rawW), imgW - cropX))
                let cropH = max(1, min(CGFloat(rawH), imgH - cropY))

                let cropRect = CGRect(x: cropX, y: cropY, width: cropW, height: cropH)
                guard let croppedCGImage = cgImage.cropping(to: cropRect) else {
                    promise.reject("ERR_CROP", "Failed to crop CGImage")
                    return
                }

                var finalImage = UIImage(cgImage: croppedCGImage)

                // Optional scaling
                if let displaySize = displaySize,
                   let targetW = (displaySize["width"] as? NSNumber)?.doubleValue,
                   let targetH = (displaySize["height"] as? NSNumber)?.doubleValue,
                   targetW > 0, targetH > 0 {
                    if CGFloat(targetW) != cropW || CGFloat(targetH) != cropH {
                        let targetSize = CGSize(width: targetW, height: targetH)
                        let format = UIGraphicsImageRendererFormat()
                        format.scale = 1.0
                        format.opaque = false
                        let renderer = UIGraphicsImageRenderer(size: targetSize, format: format)
                        finalImage = renderer.image { _ in
                            finalImage.draw(in: CGRect(origin: .zero, size: targetSize))
                        }
                    }
                }

                let formatStr = (cropData["format"] as? String)?.lowercased() ?? "jpeg"
                let rawQuality = (cropData["quality"] as? NSNumber)?.doubleValue ?? 0.9
                let quality = CGFloat(rawQuality > 1.0 ? rawQuality / 100.0 : rawQuality)

                let fileData: Data?
                let extensionStr: String
                if formatStr == "png" {
                    fileData = finalImage.pngData()
                    extensionStr = "png"
                } else {
                    fileData = finalImage.jpegData(compressionQuality: quality)
                    extensionStr = "jpg"
                }

                guard let data = fileData else {
                    promise.reject("ERR_ENCODE", "Failed to encode cropped image")
                    return
                }

                let filename = "cropped_\(UUID().uuidString).\(extensionStr)"
                let tempUrl = FileManager.default.temporaryDirectory.appendingPathComponent(filename)

                do {
                    try data.write(to: tempUrl)
                    promise.resolve(tempUrl.absoluteString)
                } catch {
                    promise.reject("ERR_WRITE", "Failed to save cropped image: \(error.localizedDescription)")
                }
            }
        }
    }

    private func loadImage(from uriString: String) -> UIImage? {
        if uriString.hasPrefix("data:") {
            guard let commaIndex = uriString.firstIndex(of: ",") else { return nil }
            let base64String = String(uriString[uriString.index(after: commaIndex)...])
            guard let data = Data(base64Encoded: base64String, options: .ignoreUnknownCharacters) else { return nil }
            return UIImage(data: data)
        }

        if let url = URL(string: uriString) {
            if url.isFileURL {
                if let image = UIImage(contentsOfFile: url.path) {
                    return image
                }
            }
            if let data = try? Data(contentsOf: url), let image = UIImage(data: data) {
                return image
            }
        }

        let cleanPath = uriString.replacingOccurrences(of: "file://", with: "")
        let unescapedPath = cleanPath.removingPercentEncoding ?? cleanPath
        if FileManager.default.fileExists(atPath: unescapedPath) {
            return UIImage(contentsOfFile: unescapedPath)
        }

        return nil
    }

    private func normalizeOrientation(_ image: UIImage) -> UIImage? {
        if image.imageOrientation == .up && image.cgImage != nil {
            return image
        }

        let pixelSize = CGSize(
            width: image.size.width * image.scale,
            height: image.size.height * image.scale
        )

        let format = UIGraphicsImageRendererFormat()
        format.scale = 1.0
        format.opaque = false

        let renderer = UIGraphicsImageRenderer(size: pixelSize, format: format)
        return renderer.image { _ in
            image.draw(in: CGRect(origin: .zero, size: pixelSize))
        }
    }

    private func rotateImage(_ image: UIImage, degrees: CGFloat) -> UIImage? {
        let radians = degrees * .pi / 180.0
        var newSize = CGRect(origin: .zero, size: image.size)
            .applying(CGAffineTransform(rotationAngle: radians)).size
        newSize.width = floor(abs(newSize.width))
        newSize.height = floor(abs(newSize.height))

        let format = UIGraphicsImageRendererFormat()
        format.scale = image.scale
        format.opaque = false

        let renderer = UIGraphicsImageRenderer(size: newSize, format: format)
        return renderer.image { context in
            let cgContext = context.cgContext
            cgContext.translateBy(x: newSize.width / 2, y: newSize.height / 2)
            cgContext.rotate(by: radians)
            image.draw(in: CGRect(
                x: -image.size.width / 2,
                y: -image.size.height / 2,
                width: image.size.width,
                height: image.size.height
            ))
        }
    }
}
