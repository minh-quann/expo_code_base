import ExpoModulesCore
import UIKit
import PDFKit
import CryptoKit

class CustomInlinePdfView: ExpoView, URLSessionDownloadDelegate {
    let pdfView = PDFView()
    let onLoadProgress = EventDispatcher()
    let onLoadComplete = EventDispatcher()
    let onError = EventDispatcher()
    let onPageSingleTap = EventDispatcher()

    private var downloadTask: URLSessionDownloadTask?
    private var downloadSession: URLSession?

    var sourceUrl: String = "" {
        didSet {
            loadPdf()
        }
    }

    var maxScale: Double = 5.0 {
        didSet {
            pdfView.maxScaleFactor = CGFloat(maxScale)
        }
    }

    required init(appContext: AppContext? = nil) {
        super.init(appContext: appContext)
        setupPdfView()
    }

    private func setupPdfView() {
        pdfView.translatesAutoresizingMaskIntoConstraints = false
        pdfView.autoScales = true
        pdfView.displayMode = .singlePageContinuous
        pdfView.displayDirection = .vertical
        pdfView.backgroundColor = .clear
        pdfView.maxScaleFactor = 5.0
        pdfView.minScaleFactor = 1.0

        addSubview(pdfView)

        NSLayoutConstraint.activate([
            pdfView.topAnchor.constraint(equalTo: topAnchor),
            pdfView.bottomAnchor.constraint(equalTo: bottomAnchor),
            pdfView.leadingAnchor.constraint(equalTo: leadingAnchor),
            pdfView.trailingAnchor.constraint(equalTo: trailingAnchor)
        ])

        let tapGesture = UITapGestureRecognizer(target: self, action: #selector(handleSingleTap))
        tapGesture.numberOfTapsRequired = 1
        pdfView.addGestureRecognizer(tapGesture)
    }

    @objc private func handleSingleTap() {
        onPageSingleTap([:])
    }

    private func loadPdf() {
        let trimmed = sourceUrl.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }

        downloadTask?.cancel()

        if trimmed.hasPrefix("http://") || trimmed.hasPrefix("https://") {
            loadRemotePdf(urlString: trimmed)
        } else {
            loadLocalPdf(pathString: trimmed)
        }
    }

    private func loadLocalPdf(pathString: String) {
        var cleanPath = pathString
        if cleanPath.hasPrefix("file://") {
            cleanPath = String(cleanPath.dropFirst(7))
        }

        let decodedPath = cleanPath.removingPercentEncoding ?? cleanPath
        let resolvedPath = FileManager.default.fileExists(atPath: cleanPath) ? cleanPath : decodedPath

        guard FileManager.default.fileExists(atPath: resolvedPath) else {
            onError(["message": "File not found at path: \(pathString)"])
            return
        }

        let fileUrl = URL(fileURLWithPath: resolvedPath)
        displayDocument(from: fileUrl, path: resolvedPath)
    }

    private func loadRemotePdf(urlString: String) {
        guard let url = URL(string: urlString) else {
            onError(["message": "Invalid URL: \(urlString)"])
            return
        }

        // Cache filename by hash
        let hash = Insecure.MD5.hash(data: Data(urlString.utf8))
            .map { String(format: "%02hhx", $0) }
            .joined()
        let cacheDir = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0]
        let cachedFileUrl = cacheDir.appendingPathComponent("pdf_\(hash).pdf")

        if FileManager.default.fileExists(atPath: cachedFileUrl.path) {
            onLoadProgress(["percent": 100.0])
            displayDocument(from: cachedFileUrl, path: cachedFileUrl.path)
            return
        }

        // Download with progress
        let config = URLSessionConfiguration.default
        downloadSession = URLSession(configuration: config, delegate: self, delegateQueue: OperationQueue.main)
        downloadTask = downloadSession?.downloadTask(with: url)
        downloadTask?.resume()
    }

    private func displayDocument(from url: URL, path: String) {
        DispatchQueue.main.async { [weak self] in
            guard let self = self else { return }
            guard let document = PDFDocument(url: url) else {
                self.onError(["message": "Failed to parse PDF document"])
                return
            }

            self.pdfView.document = document
            self.pdfView.autoScales = true
            self.onLoadComplete([
                "numberOfPages": document.pageCount,
                "path": path
            ])
        }
    }

    // MARK: - URLSessionDownloadDelegate

    func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask, didWriteData bytesWritten: Int64, totalBytesWritten: Int64, totalBytesExpectedToWrite: Int64) {
        guard totalBytesExpectedToWrite > 0 else { return }
        let progress = (Double(totalBytesWritten) / Double(totalBytesExpectedToWrite)) * 100.0
        onLoadProgress(["percent": progress])
    }

    func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask, didFinishDownloadingTo location: URL) {
        guard let originalUrl = downloadTask.originalRequest?.url?.absoluteString else { return }
        let hash = Insecure.MD5.hash(data: Data(originalUrl.utf8))
            .map { String(format: "%02hhx", $0) }
            .joined()
        let cacheDir = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0]
        let targetUrl = cacheDir.appendingPathComponent("pdf_\(hash).pdf")

        try? FileManager.default.removeItem(at: targetUrl)
        do {
            try FileManager.default.copyItem(at: location, to: targetUrl)
            displayDocument(from: targetUrl, path: targetUrl.path)
        } catch {
            onError(["message": "Failed to save downloaded PDF: \(error.localizedDescription)"])
        }
    }

    func urlSession(_ session: URLSession, task: URLSessionTask, didCompleteWithError error: Error?) {
        if let error = error {
            onError(["message": error.localizedDescription])
        }
    }
}
