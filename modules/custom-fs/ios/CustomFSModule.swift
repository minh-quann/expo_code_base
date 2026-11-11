import ExpoModulesCore
import Foundation

public class CustomFSModule: Module {
    private var activeDownloadHandlers: [Int: DownloadTaskHandler] = [:]
    private let handlersLock = NSLock()

    private func normalizePath(_ path: String) -> String {
        let trimmed = path.trimmingCharacters(in: .whitespacesAndNewlines)
        if let url = URL(string: trimmed), url.scheme == "file" {
            return url.path
        }
        var clean = trimmed
        if clean.hasPrefix("file://") {
            clean = String(clean.dropFirst(7))
        } else if clean.hasPrefix("file:") {
            clean = String(clean.dropFirst(5))
        }
        return clean.removingPercentEncoding ?? clean
    }

    public func definition() -> ModuleDefinition {
        Name("CustomFS")

        Events("onDownloadProgress")

        Constants([
            "DocumentDirectoryPath": FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first?.path ?? "",
            "CachesDirectoryPath": FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first?.path ?? "",
            "DownloadDirectoryPath": FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first?.path ?? "",
            "TemporaryDirectoryPath": NSTemporaryDirectory()
        ])

        AsyncFunction("exists") { (path: String) -> Bool in
            let cleanPath = self.normalizePath(path)
            return FileManager.default.fileExists(atPath: cleanPath)
        }

        AsyncFunction("stat") { (path: String, promise: Promise) in
            let cleanPath = self.normalizePath(path)
            let fileManager = FileManager.default
            var isDir: ObjCBool = false
            guard fileManager.fileExists(atPath: cleanPath, isDirectory: &isDir) else {
                promise.reject("ERR_NOT_FOUND", "File does not exist at path: \(cleanPath)")
                return
            }
            do {
                let attrs = try fileManager.attributesOfItem(atPath: cleanPath)
                let size = (attrs[.size] as? NSNumber)?.int64Value ?? 0
                let mtime = (attrs[.modificationDate] as? Date)?.timeIntervalSince1970 ?? 0
                let ctime = (attrs[.creationDate] as? Date)?.timeIntervalSince1970 ?? 0
                promise.resolve([
                    "path": cleanPath,
                    "size": size,
                    "mtime": Int64(mtime * 1000),
                    "ctime": Int64(ctime * 1000),
                    "isFile": !isDir.boolValue,
                    "isDirectory": isDir.boolValue
                ])
            } catch {
                promise.reject("ERR_STAT_FAILED", error.localizedDescription)
            }
        }

        AsyncFunction("readFile") { (path: String, encoding: String, promise: Promise) in
            let cleanPath = self.normalizePath(path)
            let fileManager = FileManager.default
            var isDir: ObjCBool = false
            guard fileManager.fileExists(atPath: cleanPath, isDirectory: &isDir), !isDir.boolValue else {
                promise.reject("ERR_READ_FAILED", "File does not exist or is a directory: \(cleanPath)")
                return
            }
            let fileUrl = URL(fileURLWithPath: cleanPath)
            do {
                let data = try Data(contentsOf: fileUrl)
                if encoding.lowercased() == "base64" {
                    promise.resolve(data.base64EncodedString())
                } else {
                    if let text = String(data: data, encoding: .utf8) {
                        promise.resolve(text)
                    } else if let text = String(data: data, encoding: .ascii) {
                        promise.resolve(text)
                    } else {
                        promise.resolve(data.base64EncodedString())
                    }
                }
            } catch {
                promise.reject("ERR_READ_FAILED", "Cannot read file at path: \(cleanPath) (\(error.localizedDescription))")
            }
        }

        AsyncFunction("writeFile") { (path: String, content: String, encoding: String, promise: Promise) in
            let cleanPath = self.normalizePath(path)
            let url = URL(fileURLWithPath: cleanPath)
            let parentDir = url.deletingLastPathComponent()

            do {
                try FileManager.default.createDirectory(at: parentDir, withIntermediateDirectories: true, attributes: nil)
                let data: Data?
                if encoding.lowercased() == "base64" {
                    data = Data(base64Encoded: content, options: .ignoreUnknownCharacters)
                } else {
                    data = content.data(using: .utf8)
                }
                guard let validData = data else {
                    promise.reject("ERR_INVALID_DATA", "Failed to encode data for writing")
                    return
                }
                try validData.write(to: url, options: .atomic)
                promise.resolve(nil)
            } catch {
                promise.reject("ERR_WRITE_FAILED", error.localizedDescription)
            }
        }

        AsyncFunction("copyFile") { (fromPath: String, toPath: String, promise: Promise) in
            let src = self.normalizePath(fromPath)
            let dst = self.normalizePath(toPath)
            let fileManager = FileManager.default
            guard fileManager.fileExists(atPath: src) else {
                promise.reject("ERR_NOT_FOUND", "Source file does not exist at path: \(src)")
                return
            }
            do {
                let dstUrl = URL(fileURLWithPath: dst)
                try fileManager.createDirectory(at: dstUrl.deletingLastPathComponent(), withIntermediateDirectories: true, attributes: nil)
                if fileManager.fileExists(atPath: dst) {
                    try fileManager.removeItem(atPath: dst)
                }
                try fileManager.copyItem(atPath: src, toPath: dst)
                promise.resolve(nil)
            } catch {
                promise.reject("ERR_COPY_FAILED", error.localizedDescription)
            }
        }

        AsyncFunction("moveFile") { (fromPath: String, toPath: String, promise: Promise) in
            let src = self.normalizePath(fromPath)
            let dst = self.normalizePath(toPath)
            let fileManager = FileManager.default
            guard fileManager.fileExists(atPath: src) else {
                promise.reject("ERR_NOT_FOUND", "Source file does not exist at path: \(src)")
                return
            }
            do {
                let dstUrl = URL(fileURLWithPath: dst)
                try fileManager.createDirectory(at: dstUrl.deletingLastPathComponent(), withIntermediateDirectories: true, attributes: nil)
                if fileManager.fileExists(atPath: dst) {
                    try fileManager.removeItem(atPath: dst)
                }
                try fileManager.moveItem(atPath: src, toPath: dst)
                promise.resolve(nil)
            } catch {
                promise.reject("ERR_MOVE_FAILED", error.localizedDescription)
            }
        }

        AsyncFunction("unlink") { (path: String, promise: Promise) in
            let cleanPath = self.normalizePath(path)
            let fileManager = FileManager.default
            guard fileManager.fileExists(atPath: cleanPath) else {
                promise.resolve(nil)
                return
            }
            do {
                try fileManager.removeItem(atPath: cleanPath)
                promise.resolve(nil)
            } catch {
                promise.reject("ERR_UNLINK_FAILED", error.localizedDescription)
            }
        }

        AsyncFunction("mkdir") { (path: String, promise: Promise) in
            let cleanPath = self.normalizePath(path)
            do {
                try FileManager.default.createDirectory(atPath: cleanPath, withIntermediateDirectories: true, attributes: nil)
                promise.resolve(nil)
            } catch {
                promise.reject("ERR_MKDIR_FAILED", error.localizedDescription)
            }
        }

        AsyncFunction("readDir") { (path: String, promise: Promise) in
            let cleanPath = self.normalizePath(path)
            let fileManager = FileManager.default
            var isDir: ObjCBool = false
            guard fileManager.fileExists(atPath: cleanPath, isDirectory: &isDir), isDir.boolValue else {
                promise.reject("ERR_READDIR_FAILED", "Directory does not exist at path: \(cleanPath)")
                return
            }
            do {
                let items = try fileManager.contentsOfDirectory(atPath: cleanPath)
                let results = items.compactMap { name -> [String: Any]? in
                    let itemPath = (cleanPath as NSString).appendingPathComponent(name)
                    var itemIsDir: ObjCBool = false
                    guard fileManager.fileExists(atPath: itemPath, isDirectory: &itemIsDir) else { return nil }
                    let attrs = try? fileManager.attributesOfItem(atPath: itemPath)
                    let size = (attrs?[.size] as? NSNumber)?.int64Value ?? 0
                    let mtime = (attrs?[.modificationDate] as? Date)?.timeIntervalSince1970 ?? 0
                    return [
                        "name": name,
                        "path": itemPath,
                        "size": size,
                        "mtime": Int64(mtime * 1000),
                        "isFile": !itemIsDir.boolValue,
                        "isDirectory": itemIsDir.boolValue
                    ]
                }
                promise.resolve(results)
            } catch {
                promise.reject("ERR_READDIR_FAILED", error.localizedDescription)
            }
        }

        AsyncFunction("scanFile") { (path: String) -> String in
            return self.normalizePath(path)
        }

        AsyncFunction("downloadFile") { (options: [String: Any], promise: Promise) in
            guard let jobId = (options["jobId"] as? NSNumber)?.intValue ?? (options["jobId"] as? Int),
                  let fromUrlString = options["fromUrl"] as? String,
                  let toFileString = options["toFile"] as? String else {
                promise.reject("ERR_INVALID_PARAMS", "Invalid parameters for downloadFile")
                return
            }

            let parsedUrl: URL?
            if let directUrl = URL(string: fromUrlString) {
                parsedUrl = directUrl
            } else if let encoded = fromUrlString.addingPercentEncoding(withAllowedCharacters: .urlFragmentAllowed),
                      let encodedUrl = URL(string: encoded) {
                parsedUrl = encodedUrl
            } else {
                parsedUrl = nil
            }

            guard let url = parsedUrl else {
                promise.reject("ERR_INVALID_PARAMS", "Invalid URL: \(fromUrlString)")
                return
            }

            let destinationPath = self.normalizePath(toFileString)
            let destinationUrl = URL(fileURLWithPath: destinationPath)

            let parentDir = destinationUrl.deletingLastPathComponent()
            try? FileManager.default.createDirectory(at: parentDir, withIntermediateDirectories: true, attributes: nil)

            var request = URLRequest(url: url)
            request.timeoutInterval = 60
            if let headers = options["headers"] as? [String: Any] {
                for (key, value) in headers {
                    request.setValue("\(value)", forHTTPHeaderField: key)
                }
            }

            let handler = DownloadTaskHandler(
                jobId: jobId,
                destinationURL: destinationUrl,
                onProgress: { [weak self] bytesWritten, totalBytesExpected in
                    self?.sendEvent("onDownloadProgress", [
                        "jobId": jobId,
                        "bytesWritten": bytesWritten,
                        "contentLength": totalBytesExpected
                    ])
                },
                onCompletion: { [weak self] statusCode, bytesWritten, error in
                    self?.handlersLock.lock()
                    self?.activeDownloadHandlers.removeValue(forKey: jobId)
                    self?.handlersLock.unlock()

                    if let error = error {
                        let nsError = error as NSError
                        if nsError.domain == "HTTPError" {
                            promise.reject("ERR_HTTP_STATUS", error.localizedDescription)
                        } else {
                            promise.reject("ERR_DOWNLOAD_FAILED", error.localizedDescription)
                        }
                    } else {
                        promise.resolve([
                            "jobId": jobId,
                            "statusCode": statusCode,
                            "bytesWritten": bytesWritten
                        ])
                    }
                }
            )

            self.handlersLock.lock()
            self.activeDownloadHandlers[jobId] = handler
            self.handlersLock.unlock()

            handler.start(with: request)
        }

        Function("stopDownload") { (jobId: Int) in
            self.handlersLock.lock()
            let handler = self.activeDownloadHandlers.removeValue(forKey: jobId)
            self.handlersLock.unlock()
            handler?.cancel()
        }
    }
}

private class DownloadTaskHandler: NSObject, URLSessionDownloadDelegate {
    let jobId: Int
    let destinationURL: URL
    let onProgress: (Int64, Int64) -> Void
    let onCompletion: (Int, Int64, Error?) -> Void

    private var session: URLSession?
    private var downloadTask: URLSessionDownloadTask?
    private var totalBytesWritten: Int64 = 0
    private var lastProgressEmitTime: Double = 0
    private var isCompleted = false
    private let completionLock = NSLock()

    init(jobId: Int, destinationURL: URL, onProgress: @escaping (Int64, Int64) -> Void, onCompletion: @escaping (Int, Int64, Error?) -> Void) {
        self.jobId = jobId
        self.destinationURL = destinationURL
        self.onProgress = onProgress
        self.onCompletion = onCompletion
        super.init()
    }

    func start(with request: URLRequest) {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 60
        config.timeoutIntervalForResource = 3600
        let session = URLSession(configuration: config, delegate: self, delegateQueue: OperationQueue())
        self.session = session
        let task = session.downloadTask(with: request)
        self.downloadTask = task
        task.resume()
    }

    func cancel() {
        downloadTask?.cancel()
        session?.invalidateAndCancel()
        try? FileManager.default.removeItem(at: destinationURL)
        finish(statusCode: 0, bytesWritten: 0, error: NSError(domain: NSURLErrorDomain, code: NSURLErrorCancelled, userInfo: [NSLocalizedDescriptionKey: "Download cancelled"]))
    }

    private func finish(statusCode: Int, bytesWritten: Int64, error: Error?) {
        completionLock.lock()
        defer { completionLock.unlock() }
        guard !isCompleted else { return }
        isCompleted = true
        if error != nil {
            try? FileManager.default.removeItem(at: destinationURL)
        }
        session?.finishTasksAndInvalidate()
        onCompletion(statusCode, bytesWritten, error)
    }

    func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask, didWriteData bytesWritten: Int64, totalBytesWritten: Int64, totalBytesExpectedToWrite: Int64) {
        self.totalBytesWritten = totalBytesWritten

        let now = Date().timeIntervalSince1970
        // Throttle progress events to ~100ms interval to avoid flooding React Native bridge
        if now - lastProgressEmitTime >= 0.1 || totalBytesWritten == totalBytesExpectedToWrite {
            lastProgressEmitTime = now
            onProgress(totalBytesWritten, totalBytesExpectedToWrite)
        }
    }

    func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask, didFinishDownloadingTo location: URL) {
        let fileManager = FileManager.default
        let statusCode = (downloadTask.response as? HTTPURLResponse)?.statusCode ?? 200

        // If HTTP status is an error (4xx or 5xx), do not save invalid error body as file
        if statusCode >= 400 {
            finish(
                statusCode: statusCode,
                bytesWritten: 0,
                error: NSError(domain: "HTTPError", code: statusCode, userInfo: [NSLocalizedDescriptionKey: "HTTP error code: \(statusCode)"])
            )
            return
        }

        do {
            let parentDir = destinationURL.deletingLastPathComponent()
            try fileManager.createDirectory(at: parentDir, withIntermediateDirectories: true, attributes: nil)

            if fileManager.fileExists(atPath: destinationURL.path) {
                try fileManager.removeItem(at: destinationURL)
            }
            try fileManager.moveItem(at: location, to: destinationURL)

            let finalSize = (try? fileManager.attributesOfItem(atPath: destinationURL.path)[.size] as? NSNumber)?.int64Value ?? totalBytesWritten
            finish(statusCode: statusCode, bytesWritten: finalSize, error: nil)
        } catch {
            finish(statusCode: statusCode, bytesWritten: 0, error: error)
        }
    }

    func urlSession(_ session: URLSession, task: URLSessionTask, didCompleteWithError error: Error?) {
        if let error = error {
            if (error as NSError).code == NSURLErrorCancelled {
                return
            }
            finish(statusCode: 0, bytesWritten: 0, error: error)
        }
    }
}
