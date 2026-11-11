import ExpoModulesCore
import Foundation

public class CustomSseClientModule: Module {
    private var handlers = [String: SseConnectionHandler]()
    private let lock = NSLock()

    func removeHandler(id: String) {
        lock.lock()
        handlers.removeValue(forKey: id)
        lock.unlock()
    }

    public func definition() -> ModuleDefinition {
        Name("CustomSseClient")

        Events(
            "onSseOpen",
            "onSseEvent",
            "onSseError",
            "onSseClose"
        )

        Function("connect") { (id: String, urlString: String, options: [String: Any]?) in
            guard let url = URL(string: urlString) else {
                self.sendEvent("onSseError", [
                    "id": id,
                    "message": "Invalid URL: \(urlString)",
                    "xhrState": 4,
                    "xhrStatus": 0
                ])
                self.sendEvent("onSseClose", ["id": id])
                return
            }

            self.lock.lock()
            self.handlers[id]?.close()
            let handler = SseConnectionHandler(id: id, urlString: urlString, module: self)
            self.handlers[id] = handler
            self.lock.unlock()

            handler.start(url: url, options: options)
        }

        Function("close") { (id: String) in
            self.lock.lock()
            let handler = self.handlers.removeValue(forKey: id)
            self.lock.unlock()
            handler?.close()
        }

        Function("closeAll") {
            self.lock.lock()
            let currentHandlers = Array(self.handlers.values)
            self.handlers.removeAll()
            self.lock.unlock()

            for handler in currentHandlers {
                handler.close()
            }
        }

        OnDestroy {
            self.lock.lock()
            let currentHandlers = Array(self.handlers.values)
            self.handlers.removeAll()
            self.lock.unlock()

            for handler in currentHandlers {
                handler.close()
            }
        }
    }
}

private class SseConnectionHandler: NSObject, URLSessionDataDelegate {
    let id: String
    let urlString: String
    weak var module: CustomSseClientModule?
    private var session: URLSession?
    private var task: URLSessionDataTask?

    // Byte-level raw buffer ensures multi-byte UTF-8 sequences (Vietnamese, emojis)
    // are never corrupted or dropped when split across TCP packets
    private var rawBuffer = Data()
    private var eventType = "message"
    private var dataBuffer = ""
    private var lastEventId: String? = nil
    private var isClosed = false

    init(id: String, urlString: String, module: CustomSseClientModule) {
        self.id = id
        self.urlString = urlString
        self.module = module
        super.init()
    }

    func start(url: URL, options: [String: Any]?) {
        var request = URLRequest(url: url)
        let method = (options?["method"] as? String)?.uppercased() ?? "GET"
        request.httpMethod = method

        // Standard SSE headers
        request.setValue("text/event-stream", forHTTPHeaderField: "Accept")
        request.setValue("no-cache", forHTTPHeaderField: "Cache-Control")

        if let headers = options?["headers"] as? [String: Any] {
            for (key, val) in headers {
                request.setValue("\(val)", forHTTPHeaderField: key)
            }
        }

        if method == "POST" || method == "PUT" || method == "PATCH" {
            if let bodyStr = options?["body"] as? String {
                request.httpBody = bodyStr.data(using: .utf8)
            }
            if request.value(forHTTPHeaderField: "Content-Type") == nil {
                request.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
            }
        }

        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = TimeInterval(INT_MAX)
        config.timeoutIntervalForResource = TimeInterval(INT_MAX)
        config.requestCachePolicy = .reloadIgnoringLocalCacheData

        // Serial queue ensures packets are processed strictly in arrival order
        let queue = OperationQueue()
        queue.maxConcurrentOperationCount = 1

        let session = URLSession(configuration: config, delegate: self, delegateQueue: queue)
        self.session = session

        let task = session.dataTask(with: request)
        self.task = task
        task.resume()
    }

    func close() {
        guard !isClosed else { return }
        isClosed = true
        task?.cancel()
        session?.invalidateAndCancel()
    }

    // MARK: - URLSessionDataDelegate

    func urlSession(
        _ session: URLSession,
        dataTask: URLSessionDataTask,
        didReceive response: URLResponse,
        completionHandler: @escaping (URLSession.ResponseDisposition) -> Void
    ) {
        guard let httpResponse = response as? HTTPURLResponse else {
            completionHandler(.cancel)
            return
        }

        if httpResponse.statusCode >= 200 && httpResponse.statusCode < 300 {
            module?.sendEvent("onSseOpen", [
                "id": id,
                "url": urlString,
                "statusCode": httpResponse.statusCode
            ])
            completionHandler(.allow)
        } else {
            module?.sendEvent("onSseError", [
                "id": id,
                "message": "HTTP \(httpResponse.statusCode)",
                "xhrState": 4,
                "xhrStatus": httpResponse.statusCode
            ])
            completionHandler(.cancel)
        }
    }

    func urlSession(_ session: URLSession, dataTask: URLSessionDataTask, didReceive data: Data) {
        guard !isClosed else { return }
        rawBuffer.append(data)

        let newlineByte: UInt8 = 0x0A // ASCII '\n'

        while let newlineIndex = rawBuffer.firstIndex(of: newlineByte) {
            let lineData = rawBuffer.subdata(in: 0..<newlineIndex)
            rawBuffer.removeSubrange(0...newlineIndex)

            guard let rawLine = String(data: lineData, encoding: .utf8) else {
                continue
            }

            let line = rawLine.trimmingCharacters(in: CharacterSet(charactersIn: "\r"))

            if line.isEmpty {
                if !dataBuffer.isEmpty && !isClosed {
                    module?.sendEvent("onSseEvent", [
                        "id": id,
                        "event": eventType,
                        "data": dataBuffer,
                        "lastEventId": lastEventId ?? "",
                        "url": urlString
                    ])
                    dataBuffer = ""
                    eventType = "message"
                }
            } else if line.hasPrefix(":") {
                // Heartbeat ping comment - ignore
                continue
            } else {
                let parts = line.split(separator: ":", maxSplits: 1, omittingEmptySubsequences: false)
                let field = parts[0].trimmingCharacters(in: .whitespaces)
                var value = parts.count > 1 ? String(parts[1]) : ""
                if value.hasPrefix(" ") {
                    value.removeFirst()
                }

                switch field {
                case "event":
                    eventType = value
                case "data":
                    if !dataBuffer.isEmpty {
                        dataBuffer.append("\n")
                    }
                    dataBuffer.append(value)
                case "id":
                    lastEventId = value
                default:
                    break
                }
            }
        }
    }

    func urlSession(_ session: URLSession, task: URLSessionTask, didCompleteWithError error: Error?) {
        guard !isClosed else { return }
        isClosed = true

        if let error = error as NSError?, error.code != NSURLErrorCancelled {
            module?.sendEvent("onSseError", [
                "id": id,
                "message": error.localizedDescription,
                "xhrState": 4,
                "xhrStatus": 0
            ])
        } else {
            // Process any remaining bytes in rawBuffer
            if !rawBuffer.isEmpty, let rawLine = String(data: rawBuffer, encoding: .utf8) {
                let line = rawLine.trimmingCharacters(in: CharacterSet(charactersIn: "\r"))
                if line.hasPrefix("data:") {
                    var value = String(line.dropFirst(5))
                    if value.hasPrefix(" ") { value.removeFirst() }
                    if !dataBuffer.isEmpty { dataBuffer.append("\n") }
                    dataBuffer.append(value)
                }
            }

            // Flush remaining data if closed gracefully
            if !dataBuffer.isEmpty {
                module?.sendEvent("onSseEvent", [
                    "id": id,
                    "event": eventType,
                    "data": dataBuffer,
                    "lastEventId": lastEventId ?? "",
                    "url": urlString
                ])
                dataBuffer = ""
            }
        }

        module?.sendEvent("onSseClose", ["id": id])
        module?.removeHandler(id: id)
    }
}
