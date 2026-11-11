import ExpoModulesCore
import UIKit
import QuickLook

public class CustomFileViewerModule: Module {
    private var documentInteractionController: UIDocumentInteractionController?
    private var documentDelegate: DocumentInteractionDelegate?

    public func definition() -> ModuleDefinition {
        Name("CustomFileViewer")

        AsyncFunction("open") { (filePath: String, options: [String: Any]?, promise: Promise) in
            DispatchQueue.main.async { [weak self] in
                guard let self = self else { return }

                guard let fileUrl = self.resolveFileURL(from: filePath) else {
                    promise.reject("ERR_FILE_NOT_FOUND", "File not found at path: \(filePath)")
                    return
                }

                guard let currentViewController = self.appContext?.utilities?.currentViewController() else {
                    promise.reject("ERR_NO_VIEW_CONTROLLER", "Cannot find current view controller")
                    return
                }

                let delegate = DocumentInteractionDelegate(appContext: self.appContext)
                self.documentDelegate = delegate

                let docController = UIDocumentInteractionController(url: fileUrl)
                docController.delegate = delegate
                self.documentInteractionController = docController

                if let displayName = options?["displayName"] as? String {
                    docController.name = displayName
                }

                let showOpenWithDialog = (options?["showOpenWithDialog"] as? Bool) ?? false
                let targetView = currentViewController.view ?? UIView()
                let targetRect = CGRect(x: targetView.bounds.midX, y: targetView.bounds.midY, width: 0, height: 0)

                if showOpenWithDialog {
                    let presented = docController.presentOptionsMenu(
                        from: targetRect,
                        in: targetView,
                        animated: true
                    )

                    if presented {
                        promise.resolve(nil)
                    } else {
                        // Fallback to preview if options menu is not available
                        let previewPresented = docController.presentPreview(animated: true)
                        if previewPresented {
                            promise.resolve(nil)
                        } else {
                            promise.reject("ERR_CANNOT_OPEN", "No app available to open or preview this file")
                        }
                    }
                } else {
                    let presented = docController.presentPreview(animated: true)
                    if presented {
                        promise.resolve(nil)
                    } else {
                        // Fallback to options menu if preview is not supported for this file type
                        let menuPresented = docController.presentOptionsMenu(
                            from: targetRect,
                            in: targetView,
                            animated: true
                        )

                        if menuPresented {
                            promise.resolve(nil)
                        } else {
                            promise.reject("ERR_CANNOT_OPEN", "Cannot open or preview this file")
                        }
                    }
                }
            }
        }
    }

    private func resolveFileURL(from input: String) -> URL? {
        let trimmed = input.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return nil }

        // 1. If it has a file:// scheme
        if trimmed.hasPrefix("file://") {
            if let url = URL(string: trimmed), FileManager.default.fileExists(atPath: url.path) {
                return url
            }

            if let url = URL(string: trimmed) {
                let decodedPath = url.path.removingPercentEncoding ?? url.path
                if FileManager.default.fileExists(atPath: decodedPath) {
                    return URL(fileURLWithPath: decodedPath)
                }
            }

            if let encoded = trimmed.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed),
               let url = URL(string: encoded),
               FileManager.default.fileExists(atPath: url.path) {
                return url
            }

            var path = String(trimmed.dropFirst(7))
            while path.hasPrefix("//") {
                path = String(path.dropFirst())
            }
            return resolvePathString(path)
        }

        // 2. Direct filesystem path
        return resolvePathString(trimmed)
    }

    private func resolvePathString(_ path: String) -> URL? {
        if FileManager.default.fileExists(atPath: path) {
            return URL(fileURLWithPath: path)
        }

        if let decoded = path.removingPercentEncoding, FileManager.default.fileExists(atPath: decoded) {
            return URL(fileURLWithPath: decoded)
        }

        if !path.hasPrefix("/private") {
            let privatePath = "/private" + (path.hasPrefix("/") ? path : "/" + path)
            if FileManager.default.fileExists(atPath: privatePath) {
                return URL(fileURLWithPath: privatePath)
            }
            if let decodedPrivate = privatePath.removingPercentEncoding, FileManager.default.fileExists(atPath: decodedPrivate) {
                return URL(fileURLWithPath: decodedPrivate)
            }
        } else {
            let strippedPath = String(path.dropFirst(8))
            if FileManager.default.fileExists(atPath: strippedPath) {
                return URL(fileURLWithPath: strippedPath)
            }
            if let decodedStripped = strippedPath.removingPercentEncoding, FileManager.default.fileExists(atPath: decodedStripped) {
                return URL(fileURLWithPath: decodedStripped)
            }
        }

        return nil
    }
}

private class DocumentInteractionDelegate: NSObject, UIDocumentInteractionControllerDelegate {
    weak var appContext: AppContext?

    init(appContext: AppContext?) {
        self.appContext = appContext
    }

    func documentInteractionControllerViewControllerForPreview(_ controller: UIDocumentInteractionController) -> UIViewController {
        return appContext?.utilities?.currentViewController() ?? UIViewController()
    }
}
