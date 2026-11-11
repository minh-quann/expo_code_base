import ExpoModulesCore
import UIKit
import Vision
import CoreImage

public class CustomBackgroundRemoverModule: Module {
    private static let ciContext = CIContext(options: [.useSoftwareRenderer: false])

    public func definition() -> ModuleDefinition {
        Name("CustomBackgroundRemover")

        AsyncFunction("isSupported") { () -> Bool in
            #if targetEnvironment(simulator)
            return false 
            #else
            if #available(iOS 17.0, *) {
                return true
            }
            return false
            #endif
        }

        AsyncFunction("removeBackground") { (imageUri: String, options: [String: Any]?, promise: Promise) in
            #if targetEnvironment(simulator)
            promise.reject(
                "ERR_SIMULATOR_UNSUPPORTED",
                "Tính năng tách nền Apple Vision không hỗ trợ trên iOS Simulator. Vui lòng test trên máy thật (iOS 17+)."
            )
            return
            #else
            DispatchQueue.global(qos: .userInitiated).async {
                guard let image = self.loadImage(from: imageUri) else {
                    promise.reject("ERR_LOAD_IMAGE", "Không thể tải ảnh từ đường dẫn: \(imageUri)")
                    return
                }

                if #available(iOS 17.0, *) {
                    // Chuẩn hóa UIImage để fix orientation và luôn có CGImage hợp lệ
                    guard let cgImage = self.normalizeCGImage(from: image) else {
                        promise.reject("ERR_INVALID_IMAGE", "Không thể lấy CGImage từ ảnh nguồn")
                        return
                    }

                    let request = VNGenerateForegroundInstanceMaskRequest()
                    let handler = VNImageRequestHandler(cgImage: cgImage, options: [:])

                    do {
                        try handler.perform([request])
                        guard let result = request.results?.first, !result.allInstances.isEmpty else {
                            promise.reject("ERR_NO_FOREGROUND", "Không nhận diện được chủ thể trong ảnh")
                            return
                        }

                        let trimPadding = options?["trimPadding"] as? Bool ?? true
                        let maskedPixelBuffer = try result.generateMaskedImage(
                            ofInstances: result.allInstances,
                            from: handler,
                            croppedToInstancesExtent: trimPadding
                        )

                        let ciImage = CIImage(cvPixelBuffer: maskedPixelBuffer)
                        guard let finalCgImage = Self.ciContext.createCGImage(ciImage, from: ciImage.extent) else {
                            promise.reject("ERR_CONVERT", "Không thể tạo CGImage từ kết quả tách nền")
                            return
                        }

                        let outputImage = UIImage(cgImage: finalCgImage)
                        guard let pngData = outputImage.pngData() else {
                            promise.reject("ERR_PNG_ENCODE", "Không thể mã hóa ảnh sang định dạng PNG")
                            return
                        }

                        let fileName = "bg_removed_\(UUID().uuidString).png"
                        let fileURL = FileManager.default.temporaryDirectory.appendingPathComponent(fileName)

                        try pngData.write(to: fileURL)
                        promise.resolve(fileURL.absoluteString)
                    } catch {
                        promise.reject("ERR_VISION_FAILED", error.localizedDescription)
                    }
                } else {
                    promise.reject("ERR_UNSUPPORTED_OS", "Tính năng tách nền yêu cầu iOS 17 trở lên")
                }
            }
            #endif
        }
    }

    private func normalizeCGImage(from image: UIImage) -> CGImage? {
        if image.size.width <= 0 || image.size.height <= 0 {
            return nil
        }
        if image.imageOrientation == .up, let cgImage = image.cgImage {
            return cgImage
        }
        let format = UIGraphicsImageRendererFormat.default()
        format.scale = 1.0
        let renderer = UIGraphicsImageRenderer(size: image.size, format: format)
        let normalizedImage = renderer.image { _ in
            image.draw(in: CGRect(origin: .zero, size: image.size))
        }
        return normalizedImage.cgImage
    }

    private func loadImage(from uriString: String) -> UIImage? {
        // 1. Kiểm tra URL scheme
        if let url = URL(string: uriString), let scheme = url.scheme?.lowercased() {
            if scheme == "file" {
                if let img = UIImage(contentsOfFile: url.path) {
                    return img
                }
            } else if scheme == "http" || scheme == "https" {
                if let data = try? Data(contentsOf: url) {
                    return UIImage(data: data)
                }
            }
        }

        var cleanPath = uriString
        if cleanPath.hasPrefix("file://") {
            cleanPath = String(cleanPath.dropFirst(7))
        }
        cleanPath = cleanPath.removingPercentEncoding ?? cleanPath

        if FileManager.default.fileExists(atPath: cleanPath) {
            return UIImage(contentsOfFile: cleanPath)
        }

        return UIImage(contentsOfFile: uriString)
    }
}
