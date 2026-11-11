import ExpoModulesCore
import Foundation
import UIKit
import UniformTypeIdentifiers

public class CustomDocumentPickerModule: Module {
    private lazy var pickerDelegate = DocumentPickerDelegate(module: self)
    private var pendingPromise: Promise?
    private var pendingCopyToCache: Bool = true
    private var pendingRequestedTypes: [UTType] = []

    public func definition() -> ModuleDefinition {
        Name("CustomDocumentPicker")

        OnDestroy { [weak self] in
            DispatchQueue.main.async {
                guard let self = self else { return }
                self.pendingPromise?.reject("ERR_DESTROYED", "Document picker was destroyed before completing")
                self.pendingPromise = nil
                self.pendingRequestedTypes = []
            }
        }

        AsyncFunction("pick") { (options: [String: Any]?, promise: Promise) in
            DispatchQueue.main.async { [weak self] in
                guard let self = self else {
                    promise.reject("ERR_DEALLOCATED", "Document picker module was deallocated")
                    return
                }

                if self.pendingPromise != nil {
                    promise.reject("ASYNC_OP_IN_PROGRESS", "Another document picker operation is already in progress")
                    return
                }

                guard let currentViewController = self.appContext?.utilities?.currentViewController() else {
                    promise.reject("ERR_NO_VIEW_CONTROLLER", "Current view controller is not available")
                    return
                }

                let typesList = (options?["type"] as? [String]) ?? []
                let allowMultiSelection = (options?["allowMultiSelection"] as? Bool) ?? false
                let copyToCache = (options?["copyToCache"] as? Bool) ?? true

                self.pendingPromise = promise
                self.pendingCopyToCache = copyToCache

                let contentTypes = self.resolveUTTypes(from: typesList)
                self.pendingRequestedTypes = contentTypes

                let picker = UIDocumentPickerViewController(forOpeningContentTypes: contentTypes, asCopy: copyToCache)
                picker.allowsMultipleSelection = allowMultiSelection
                picker.delegate = self.pickerDelegate
                picker.presentationController?.delegate = self.pickerDelegate

                // Apply presentation and transition styles if specified
                if let presentationStyleStr = options?["presentationStyle"] as? String {
                    switch presentationStyleStr {
                    case "fullScreen":
                        picker.modalPresentationStyle = .fullScreen
                    case "pageSheet":
                        picker.modalPresentationStyle = .pageSheet
                    case "formSheet":
                        picker.modalPresentationStyle = .formSheet
                    case "overFullScreen":
                        picker.modalPresentationStyle = .overFullScreen
                    default:
                        break
                    }
                }

                if let transitionStyleStr = options?["transitionStyle"] as? String {
                    switch transitionStyleStr {
                    case "coverVertical":
                        picker.modalTransitionStyle = .coverVertical
                    case "flipHorizontal":
                        picker.modalTransitionStyle = .flipHorizontal
                    case "crossDissolve":
                        picker.modalTransitionStyle = .crossDissolve
                    case "partialCurl":
                        picker.modalTransitionStyle = .partialCurl
                    default:
                        break
                    }
                }

                currentViewController.present(picker, animated: true, completion: nil)
            }
        }
    }

    deinit {
        pendingPromise?.reject("ERR_DESTROYED", "Document picker module deallocated")
        pendingPromise = nil
        pendingRequestedTypes = []
    }

    // MARK: - UIDocumentPickerDelegate

    public func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
        guard let promise = pendingPromise else { return }
        pendingPromise = nil
        let copyToCache = pendingCopyToCache
        let requestedTypes = pendingRequestedTypes
        pendingRequestedTypes = []

        Task.detached(priority: .userInitiated) { [weak self] in
            guard let self = self else {
                promise.reject("ERR_DEALLOCATED", "Document picker module was deallocated")
                return
            }

            do {
                var results: [[String: Any]] = []

                for url in urls {
                    let isSecurityScoped = url.startAccessingSecurityScopedResource()
                    defer {
                        if isSecurityScoped {
                            url.stopAccessingSecurityScopedResource()
                        }
                    }

                    // Extract original metadata prior to copying to avoid UUID prefix in displayName
                    let originalValues = try? url.resourceValues(forKeys: [.nameKey, .fileSizeKey, .totalFileSizeKey, .contentTypeKey])
                    let originalName = originalValues?.name ?? url.lastPathComponent
                    var fileSize: Int64? = originalValues?.totalFileSize.map(Int64.init) ?? originalValues?.fileSize.map(Int64.init)

                    var targetUrl = url
                    var fileCopyUri: String? = nil

                    if copyToCache {
                        if let cached = self.copyUrlToCache(url, originalName: originalName) {
                            targetUrl = cached
                            fileCopyUri = cached.absoluteString
                        }
                    }

                    // Fallback size extraction via FileManager attributes
                    if fileSize == nil || fileSize == 0 {
                        if let attrs = try? FileManager.default.attributesOfItem(atPath: targetUrl.path),
                           let sizeNum = attrs[.size] as? NSNumber {
                            fileSize = sizeNum.int64Value
                        }
                    }

                    let uti = originalValues?.contentType?.identifier ?? "public.item"
                    let mimeType = originalValues?.contentType?.preferredMIMEType ?? self.mimeTypeForExtension(targetUrl.pathExtension)
                    let hasRequestedType = self.matchesRequestedTypes(contentType: originalValues?.contentType, requestedTypes: requestedTypes)

                    results.append([
                        "uri": targetUrl.absoluteString,
                        "fileCopyUri": (fileCopyUri as Any),
                        "name": originalName,
                        "size": fileSize ?? 0,
                        "type": mimeType,
                        "nativeType": uti,
                        "hasRequestedType": hasRequestedType
                    ])
                }

                promise.resolve(results)
            } catch {
                promise.reject("ERR_PROCESS_FILE", "Failed to process picked document: \(error.localizedDescription)")
            }
        }
    }

    public func documentPickerWasCancelled(_ controller: UIDocumentPickerViewController) {
        guard let promise = pendingPromise else { return }
        pendingPromise = nil
        pendingRequestedTypes = []
        promise.reject("OPERATION_CANCELED", "User canceled document picker")
    }

    // MARK: - UIAdaptivePresentationControllerDelegate

    public func presentationControllerDidDismiss(_ presentationController: UIPresentationController) {
        guard let promise = pendingPromise else { return }
        pendingPromise = nil
        pendingRequestedTypes = []
        promise.reject("OPERATION_CANCELED", "User dismissed document picker")
    }

    // MARK: - Helpers

    private func resolveUTTypes(from typeIdentifiers: [String]) -> [UTType] {
        if typeIdentifiers.isEmpty || typeIdentifiers.contains("*/*") || typeIdentifiers.contains("public.item") {
            return [.item]
        }

        var resolved: [UTType] = []
        for id in typeIdentifiers {
            if let utType = UTType(id) {
                resolved.append(utType)
            } else if let utTypeFromMime = UTType(mimeType: id) {
                resolved.append(utTypeFromMime)
            } else if let utTypeFromExt = UTType(filenameExtension: id.trimmingCharacters(in: CharacterSet(charactersIn: "."))) {
                resolved.append(utTypeFromExt)
            }
        }

        return resolved.isEmpty ? [.item] : resolved
    }

    private func copyUrlToCache(_ sourceUrl: URL, originalName: String) -> URL? {
        let fileManager = FileManager.default
        let cacheDirectory = fileManager.temporaryDirectory.appendingPathComponent("custom_document_picker", isDirectory: true)

        do {
            try fileManager.createDirectory(at: cacheDirectory, withIntermediateDirectories: true, attributes: nil)

            let safeName = sanitizeFileName(originalName)
            let destinationUrl = cacheDirectory.appendingPathComponent("\(UUID().uuidString)_\(safeName)")

            // Guard against directory traversal attacks
            let canonicalCache = cacheDirectory.standardizedFileURL.path
            let canonicalDest = destinationUrl.standardizedFileURL.path
            if !canonicalDest.hasPrefix(canonicalCache) {
                return nil
            }

            if fileManager.fileExists(atPath: destinationUrl.path) {
                try fileManager.removeItem(at: destinationUrl)
            }

            var didCopy = false

            // Safely coordinate reading from iCloud / security-scoped / system provider storage
            let coordinator = NSFileCoordinator()
            var coordinatorError: NSError?
            coordinator.coordinate(readingItemAt: sourceUrl, options: .withoutChanges, error: &coordinatorError) { coordinatedUrl in
                do {
                    if coordinatedUrl.path.contains("-Inbox") {
                        // Move file to reclaim disk space from system temporary inbox
                        do {
                            try fileManager.moveItem(at: coordinatedUrl, to: destinationUrl)
                            didCopy = true
                        } catch {
                            try fileManager.copyItem(at: coordinatedUrl, to: destinationUrl)
                            didCopy = true
                        }
                    } else {
                        try fileManager.copyItem(at: coordinatedUrl, to: destinationUrl)
                        didCopy = true
                    }
                } catch {
                    didCopy = false
                }
            }

            if didCopy {
                return destinationUrl
            }

            // Fallback direct copy if NSFileCoordinator was not invoked
            if !fileManager.fileExists(atPath: destinationUrl.path) {
                try fileManager.copyItem(at: sourceUrl, to: destinationUrl)
            }
            return destinationUrl
        } catch {
            return nil
        }
    }

    private func sanitizeFileName(_ rawName: String) -> String {
        let baseName = (rawName as NSString).lastPathComponent.trimmingCharacters(in: .whitespacesAndNewlines)
        let sanitized = baseName
            .replacingOccurrences(of: "[^a-zA-Z0-9._-]", with: "_", options: .regularExpression)
            .replacingOccurrences(of: "^\\.+", with: "", options: .regularExpression)

        if sanitized.isEmpty || sanitized.allSatisfy({ $0 == "." || $0 == "_" }) {
            return "document_\(Int(Date().timeIntervalSince1970 * 1000))"
        }
        return sanitized
    }

    private func matchesRequestedTypes(contentType: UTType?, requestedTypes: [UTType]) -> Bool {
        if requestedTypes.isEmpty || requestedTypes.contains(.item) {
            return true
        }
        guard let contentType = contentType else {
            return false
        }
        return requestedTypes.contains { reqType in
            contentType.conforms(to: reqType)
        }
    }

    private func mimeTypeForExtension(_ ext: String) -> String {
        if let utType = UTType(filenameExtension: ext), let mime = utType.preferredMIMEType {
            return mime
        }
        return "application/octet-stream"
    }
}

private final class DocumentPickerDelegate: NSObject, UIDocumentPickerDelegate, UIAdaptivePresentationControllerDelegate {
    private weak var module: CustomDocumentPickerModule?

    init(module: CustomDocumentPickerModule) {
        self.module = module
        super.init()
    }

    func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
        module?.documentPicker(controller, didPickDocumentsAt: urls)
    }

    func documentPickerWasCancelled(_ controller: UIDocumentPickerViewController) {
        module?.documentPickerWasCancelled(controller)
    }

    func presentationControllerDidDismiss(_ presentationController: UIPresentationController) {
        module?.presentationControllerDidDismiss(presentationController)
    }
}
