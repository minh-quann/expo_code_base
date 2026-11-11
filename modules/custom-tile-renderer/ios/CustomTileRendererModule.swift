import ExpoModulesCore
import UIKit
import Foundation
import Darwin

// MARK: - Geometry & Spatial Index Models

struct BoundingBox {
    let minLat: Double
    let maxLat: Double
    let minLng: Double
    let maxLng: Double

    func intersects(_ other: BoundingBox) -> Bool {
        return self.maxLat >= other.minLat &&
               self.minLat <= other.maxLat &&
               self.maxLng >= other.minLng &&
               self.minLng <= other.maxLng
    }

    func contains(lat: Double, lng: Double) -> Bool {
        return lat >= minLat && lat <= maxLat && lng >= minLng && lng <= maxLng
    }
}

enum TileUtils {
    static let tileSize: Double = 256.0

    /// Compute geographical bounding box (lat/lng) for a Slippy map tile (x, y, zoom).
    static func tileToBounds(x: Int, y: Int, zoom: Int) -> BoundingBox {
        let n = pow(2.0, Double(zoom))
        let minLng = Double(x) / n * 360.0 - 180.0
        let maxLng = Double(x + 1) / n * 360.0 - 180.0

        let maxLatRad = atan(sinh(.pi * (1.0 - 2.0 * Double(y) / n)))
        let maxLat = maxLatRad * 180.0 / .pi

        let minLatRad = atan(sinh(.pi * (1.0 - 2.0 * Double(y + 1) / n)))
        let minLat = minLatRad * 180.0 / .pi

        return BoundingBox(
            minLat: min(minLat, maxLat),
            maxLat: max(minLat, maxLat),
            minLng: min(minLng, maxLng),
            maxLng: max(minLng, maxLng)
        )
    }

    /// Convert geographical coordinate (latitude, longitude) to local pixel coordinates
    /// inside the tile (x, y) at the specified zoom level.
    static func latLngToTilePixel(lat: Double, lng: Double, tileX: Int, tileY: Int, zoom: Int) -> CGPoint {
        let n = pow(2.0, Double(zoom))
        let xWorld = (lng + 180.0) / 360.0 * n

        let clampedLat = max(-85.05112878, min(85.05112878, lat))
        let latRad = clampedLat * .pi / 180.0
        let yRad = log(tan(.pi / 4.0 + latRad / 2.0))
        let yWorld = (1.0 - yRad / .pi) / 2.0 * n

        let px = (xWorld - Double(tileX)) * tileSize
        let py = (yWorld - Double(tileY)) * tileSize

        return CGPoint(x: px, y: py)
    }

    /// Standard Ray-Casting algorithm to test if a point is inside a polygon ring.
    static func isPointInRing(lat: Double, lng: Double, ring: [[Double]]) -> Bool {
        var inside = false
        let n = ring.count
        if n < 3 { return false }

        var j = n - 1
        for i in 0..<n {
            let xi = ring[i][1] // longitude
            let yi = ring[i][0] // latitude
            let xj = ring[j][1]
            let yj = ring[j][0]

            let intersect = ((yi > lat) != (yj > lat)) &&
                (lng < (xj - xi) * (lat - yi) / (yj - yi) + xi)
            if intersect {
                inside.toggle()
            }
            j = i
        }
        return inside
    }
}

// MARK: - Render Polygon Model

struct RenderPolygon {
    let id: String
    let coordinates: [[Double]] // [lat, lng]
    let holes: [[[Double]]]?
    let fillColor: UIColor
    let strokeColor: UIColor
    let strokeWidth: CGFloat
    let bbox: BoundingBox
    let properties: [String: Any]
}

// MARK: - Tile Renderer (CoreGraphics + LRU Cache)

final class TileRenderer {
    private var layerPolygons: [String: [RenderPolygon]] = [:]
    private let lock = NSLock()
    private let tileCache = NSCache<NSString, NSData>()
    private let emptyTilePng: Data

    init() {
        tileCache.totalCostLimit = 40 * 1024 * 1024 // 40MB
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1.0
        format.opaque = false
        let renderer = UIGraphicsImageRenderer(size: CGSize(width: 256, height: 256), format: format)
        let emptyImage = renderer.image { _ in }
        emptyTilePng = emptyImage.pngData() ?? Data()
    }

    func setLayerPolygons(layerId: String, polygons: [RenderPolygon]) {
        lock.lock()
        layerPolygons[layerId] = polygons
        lock.unlock()
        clearCacheForLayer(layerId)
    }

    func clearLayer(layerId: String) {
        lock.lock()
        layerPolygons.removeValue(forKey: layerId)
        lock.unlock()
        clearCacheForLayer(layerId)
    }

    private func clearCacheForLayer(_ layerId: String) {
        tileCache.removeAllObjects()
    }

    func renderTile(layerId: String, x: Int, y: Int, zoom: Int) -> Data {
        let cacheKey = "\(layerId):\(zoom):\(x):\(y)" as NSString
        if let cached = tileCache.object(forKey: cacheKey) {
            return cached as Data
        }

        lock.lock()
        let polygons = layerPolygons[layerId]
        lock.unlock()

        guard let polygons = polygons, !polygons.isEmpty else {
            return emptyTilePng
        }

        let tileBounds = TileUtils.tileToBounds(x: x, y: y, zoom: zoom)
        let candidates = polygons.filter { $0.bbox.intersects(tileBounds) }

        if candidates.isEmpty {
            tileCache.setObject(emptyTilePng as NSData, forKey: cacheKey, cost: emptyTilePng.count)
            return emptyTilePng
        }

        let format = UIGraphicsImageRendererFormat()
        format.scale = 1.0
        format.opaque = false
        let imgRenderer = UIGraphicsImageRenderer(size: CGSize(width: 256, height: 256), format: format)

        let image = imgRenderer.image { ctx in
            let cgContext = ctx.cgContext

            for poly in candidates {
                let outer = poly.coordinates
                if outer.count < 3 { continue }

                let path = CGMutablePath()

                let firstPt = TileUtils.latLngToTilePixel(lat: outer[0][0], lng: outer[0][1], tileX: x, tileY: y, zoom: zoom)
                path.move(to: firstPt)
                for i in 1..<outer.count {
                    let pt = TileUtils.latLngToTilePixel(lat: outer[i][0], lng: outer[i][1], tileX: x, tileY: y, zoom: zoom)
                    path.addLine(to: pt)
                }
                path.closeSubpath()

                if let holes = poly.holes {
                    for hole in holes where hole.count >= 3 {
                        let hFirst = TileUtils.latLngToTilePixel(lat: hole[0][0], lng: hole[0][1], tileX: x, tileY: y, zoom: zoom)
                        path.move(to: hFirst)
                        for j in 1..<hole.count {
                            let pt = TileUtils.latLngToTilePixel(lat: hole[j][0], lng: hole[j][1], tileX: x, tileY: y, zoom: zoom)
                            path.addLine(to: pt)
                        }
                        path.closeSubpath()
                    }
                }

                // Fill pass
                cgContext.saveGState()
                cgContext.addPath(path)
                cgContext.setFillColor(poly.fillColor.cgColor)
                cgContext.drawPath(using: .eoFill)
                cgContext.restoreGState()

                // Stroke pass
                if poly.strokeWidth > 0 {
                    cgContext.saveGState()
                    cgContext.addPath(path)
                    cgContext.setStrokeColor(poly.strokeColor.cgColor)
                    cgContext.setLineWidth(poly.strokeWidth)
                    cgContext.setLineCap(.round)
                    cgContext.setLineJoin(.round)
                    cgContext.drawPath(using: .stroke)
                    cgContext.restoreGState()
                }
            }
        }

        let data = image.pngData() ?? emptyTilePng
        tileCache.setObject(data as NSData, forKey: cacheKey, cost: data.count)
        return data
    }

    func findFeatureAt(layerId: String, lat: Double, lng: Double) -> RenderPolygon? {
        lock.lock()
        let polygons = layerPolygons[layerId]
        lock.unlock()

        guard let polygons = polygons else { return nil }

        for poly in polygons {
            if !poly.bbox.contains(lat: lat, lng: lng) { continue }

            if TileUtils.isPointInRing(lat: lat, lng: lng, ring: poly.coordinates) {
                var inHole = false
                if let holes = poly.holes {
                    for hole in holes {
                        if TileUtils.isPointInRing(lat: lat, lng: lng, ring: hole) {
                            inHole = true
                            break
                        }
                    }
                }
                if !inHole {
                    return poly
                }
            }
        }
        return nil
    }
}

// MARK: - Local BSD Sockets Tile HTTP Server

final class LocalTileServer {
    private let renderer: TileRenderer
    private var serverFd: Int32 = -1
    private var isRunning = false
    private let queue = DispatchQueue(label: "com.minhquan.expobase.TileServer.accept", qos: .userInitiated)
    private let workQueue = DispatchQueue(label: "com.minhquan.expobase.TileServer.work", qos: .userInitiated, attributes: .concurrent)
    private let lock = NSLock()
    private(set) var port: Int = 0

    init(renderer: TileRenderer) {
        self.renderer = renderer
    }

    func start() throws -> Int {
        lock.lock()
        defer { lock.unlock() }

        if isRunning && port > 0 {
            return port
        }

        let fd = socket(AF_INET, SOCK_STREAM, 0)
        guard fd >= 0 else {
            throw NSError(domain: "LocalTileServer", code: 1, userInfo: [NSLocalizedDescriptionKey: "Failed to create socket"])
        }

        var opt: Int32 = 1
        setsockopt(fd, SOL_SOCKET, SO_REUSEADDR, &opt, socklen_t(MemoryLayout<Int32>.size))
        setsockopt(fd, SOL_SOCKET, SO_NOSIGPIPE, &opt, socklen_t(MemoryLayout<Int32>.size))

        var addr = sockaddr_in()
        addr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
        addr.sin_family = sa_family_t(AF_INET)
        addr.sin_port = 0
        inet_pton(AF_INET, "127.0.0.1", &addr.sin_addr)

        let bindRes = withUnsafePointer(to: &addr) { ptr in
            ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sockPtr in
                Darwin.bind(fd, sockPtr, socklen_t(MemoryLayout<sockaddr_in>.size))
            }
        }

        guard bindRes == 0 else {
            Darwin.close(fd)
            throw NSError(domain: "LocalTileServer", code: 2, userInfo: [NSLocalizedDescriptionKey: "Failed to bind socket"])
        }

        var boundAddr = sockaddr_in()
        var len = socklen_t(MemoryLayout<sockaddr_in>.size)
        _ = withUnsafeMutablePointer(to: &boundAddr) { ptr in
            ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sockPtr in
                getsockname(fd, sockPtr, &len)
            }
        }
        let allocatedPort = Int(UInt16(bigEndian: boundAddr.sin_port))

        guard Darwin.listen(fd, 50) == 0 else {
            Darwin.close(fd)
            throw NSError(domain: "LocalTileServer", code: 3, userInfo: [NSLocalizedDescriptionKey: "Failed to listen on socket"])
        }

        self.serverFd = fd
        self.port = allocatedPort
        self.isRunning = true

        queue.async { [weak self] in
            while let self = self {
                self.lock.lock()
                let running = self.isRunning
                let sFd = self.serverFd
                self.lock.unlock()

                guard running, sFd >= 0 else { break }

                var clientAddr = sockaddr_in()
                var clientLen = socklen_t(MemoryLayout<sockaddr_in>.size)
                let clientFd = withUnsafeMutablePointer(to: &clientAddr) { ptr in
                    ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sockPtr in
                        Darwin.accept(sFd, sockPtr, &clientLen)
                    }
                }

                guard clientFd >= 0 else {
                    if !running { break }
                    continue
                }

                self.workQueue.async {
                    self.handleClient(clientFd)
                }
            }
        }

        return allocatedPort
    }

    private func handleClient(_ clientFd: Int32) {
        defer { Darwin.close(clientFd) }

        var nosig: Int32 = 1
        setsockopt(clientFd, SOL_SOCKET, SO_NOSIGPIPE, &nosig, socklen_t(MemoryLayout<Int32>.size))

        var timeout = timeval(tv_sec: 3, tv_usec: 0)
        setsockopt(clientFd, SOL_SOCKET, SO_RCVTIMEO, &timeout, socklen_t(MemoryLayout<timeval>.size))

        var buffer = [UInt8](repeating: 0, count: 2048)
        let bytesRead = Darwin.read(clientFd, &buffer, buffer.count)
        guard bytesRead > 0 else { return }

        guard let requestStr = String(bytes: buffer[0..<bytesRead], encoding: .utf8) else { return }

        guard let firstLine = requestStr.components(separatedBy: "\r\n").first,
              firstLine.starts(with: "GET ") else {
            sendResponse(fd: clientFd, status: 400, message: "Bad Request", body: nil)
            return
        }

        let parts = firstLine.split(separator: " ")
        guard parts.count >= 2 else { return }
        let path = String(parts[1])

        guard let match = parseTilePath(path) else {
            sendResponse(fd: clientFd, status: 404, message: "Not Found", body: nil)
            return
        }

        let tileData = renderer.renderTile(layerId: match.layerId, x: match.x, y: match.y, zoom: match.zoom)
        sendPngResponse(fd: clientFd, data: tileData)
    }

    private struct TilePathParams {
        let layerId: String
        let zoom: Int
        let x: Int
        let y: Int
    }

    private func parseTilePath(_ path: String) -> TilePathParams? {
        guard path.hasPrefix("/tiles/") else { return nil }
        let raw = path.dropFirst("/tiles/".count)
        let comps = raw.split(separator: "/")
        guard comps.count == 4 else { return nil }
        let layerId = String(comps[0])
        guard let zoom = Int(comps[1]),
              let x = Int(comps[2]) else { return nil }
        let yPart = comps[3]
        guard let dotIdx = yPart.firstIndex(of: "."),
              let y = Int(yPart[..<dotIdx]) else { return nil }

        return TilePathParams(layerId: layerId, zoom: zoom, x: x, y: y)
    }

    private func sendPngResponse(fd: Int32, data: Data) {
        let headers = "HTTP/1.1 200 OK\r\n" +
                      "Content-Type: image/png\r\n" +
                      "Content-Length: \(data.count)\r\n" +
                      "Cache-Control: public, max-age=86400\r\n" +
                      "Connection: close\r\n\r\n"
        if let headerData = headers.data(using: .ascii) {
            headerData.withUnsafeBytes { ptr in
                _ = Darwin.write(fd, ptr.baseAddress, headerData.count)
            }
        }
        data.withUnsafeBytes { ptr in
            _ = Darwin.write(fd, ptr.baseAddress, data.count)
        }
    }

    private func sendResponse(fd: Int32, status: Int, message: String, body: String?) {
        let bodyData = body?.data(using: .utf8) ?? Data()
        let headers = "HTTP/1.1 \(status) \(message)\r\n" +
                      "Content-Type: text/plain\r\n" +
                      "Content-Length: \(bodyData.count)\r\n" +
                      "Connection: close\r\n\r\n"
        if let headerData = headers.data(using: .ascii) {
            headerData.withUnsafeBytes { ptr in
                _ = Darwin.write(fd, ptr.baseAddress, headerData.count)
            }
        }
        if !bodyData.isEmpty {
            bodyData.withUnsafeBytes { ptr in
                _ = Darwin.write(fd, ptr.baseAddress, bodyData.count)
            }
        }
    }

    func stop() {
        lock.lock()
        isRunning = false
        if serverFd >= 0 {
            Darwin.close(serverFd)
            serverFd = -1
        }
        lock.unlock()
    }

    func getTileUrlTemplate(layerId: String) -> String {
        if port == 0 {
            _ = try? start()
        }
        return "http://127.0.0.1:\(port)/tiles/\(layerId)/{z}/{x}/{y}.png"
    }
}

// MARK: - Expo Module Implementation

public class CustomTileRendererModule: Module {
    private let renderer = TileRenderer()
    private lazy var server = LocalTileServer(renderer: renderer)

    public func definition() -> ModuleDefinition {
        Name("CustomTileRenderer")

        OnCreate {
            _ = try? self.server.start()
        }

        OnDestroy {
            self.server.stop()
        }

        Function("startServer") { () -> [String: Any] in
            let port = (try? self.server.start()) ?? self.server.port
            return [
                "port": port,
                "baseUrl": "http://127.0.0.1:\(port)"
            ]
        }

        Function("stopServer") { () -> Bool in
            self.server.stop()
            return true
        }

        Function("getTileUrlTemplate") { (layerId: String) -> String in
            return self.server.getTileUrlTemplate(layerId: layerId)
        }

        AsyncFunction("setLayerPolygons") { (layerId: String, rawPolygons: [[String: Any]], promise: Promise) in
            do {
                var list: [RenderPolygon] = []
                list.reserveCapacity(rawPolygons.count)

                for item in rawPolygons {
                    guard let id = item["id"] as? String,
                          let coordsRaw = item["coordinates"] as? [[String: Any]] else {
                        continue
                    }

                    var coords: [[Double]] = []
                    coords.reserveCapacity(coordsRaw.count)
                    var minLat = 90.0
                    var maxLat = -90.0
                    var minLng = 180.0
                    var maxLng = -180.0

                    for ptMap in coordsRaw {
                        guard let latNum = ptMap["latitude"] as? NSNumber,
                              let lngNum = ptMap["longitude"] as? NSNumber else {
                            continue
                        }
                        let lat = latNum.doubleValue
                        let lng = lngNum.doubleValue
                        coords.append([lat, lng])
                        if lat < minLat { minLat = lat }
                        if lat > maxLat { maxLat = lat }
                        if lng < minLng { minLng = lng }
                        if lng > maxLng { maxLng = lng }
                    }

                    if coords.count < 3 { continue }

                    var holes: [[[Double]]]? = nil
                    if let holesRaw = item["holes"] as? [[[String: Any]]], !holesRaw.isEmpty {
                        var parsedHoles: [[[Double]]] = []
                        for hCoordsRaw in holesRaw {
                            var hCoords: [[Double]] = []
                            for hMap in hCoordsRaw {
                                guard let hLatNum = hMap["latitude"] as? NSNumber,
                                      let hLngNum = hMap["longitude"] as? NSNumber else {
                                    continue
                                }
                                hCoords.append([hLatNum.doubleValue, hLngNum.doubleValue])
                            }
                            if hCoords.count >= 3 {
                                parsedHoles.append(hCoords)
                            }
                        }
                        if !parsedHoles.isEmpty {
                            holes = parsedHoles
                        }
                    }

                    let fillStr = (item["fillColor"] as? String) ?? "rgba(234, 179, 8, 0.32)"
                    let strokeStr = (item["strokeColor"] as? String) ?? "#eab308"
                    let strokeWidth = CGFloat((item["strokeWidth"] as? NSNumber)?.floatValue ?? 1.2)
                    let properties = (item["properties"] as? [String: Any]) ?? [:]

                    list.append(
                        RenderPolygon(
                            id: id,
                            coordinates: coords,
                            holes: holes,
                            fillColor: self.parseColor(fillStr),
                            strokeColor: self.parseColor(strokeStr),
                            strokeWidth: strokeWidth,
                            bbox: BoundingBox(minLat: minLat, maxLat: maxLat, minLng: minLng, maxLng: maxLng),
                            properties: properties
                        )
                    )
                }

                self.renderer.setLayerPolygons(layerId: layerId, polygons: list)
                _ = try self.server.start()
                let template = self.server.getTileUrlTemplate(layerId: layerId)
                promise.resolve([
                    "layerId": layerId,
                    "count": list.count,
                    "urlTemplate": template
                ])
            } catch {
                promise.reject("SET_LAYER_ERROR", error.localizedDescription)
            }
        }

        Function("findFeatureAt") { (layerId: String, lat: Double, lng: Double) -> [String: Any]? in
            guard let found = self.renderer.findFeatureAt(layerId: layerId, lat: lat, lng: lng) else {
                return nil
            }
            let coordsList = found.coordinates.map { ["latitude": $0[0], "longitude": $0[1]] }
            let holesList = found.holes?.map { hole in
                hole.map { ["latitude": $0[0], "longitude": $0[1]] }
            }
            var res: [String: Any] = [
                "id": found.id,
                "properties": found.properties,
                "coordinates": coordsList
            ]
            if let holes = holesList {
                res["holes"] = holes
            }
            return res
        }

        Function("clearLayer") { (layerId: String) -> Bool in
            self.renderer.clearLayer(layerId: layerId)
            return true
        }
    }

    private func parseColor(_ colorStr: String) -> UIColor {
        let trimmed = colorStr.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.hasPrefix("#") {
            var hex = String(trimmed.dropFirst())
            if hex.count == 6 {
                hex += "FF"
            }
            if hex.count == 8, let val = UInt64(hex, radix: 16) {
                let r = CGFloat((val & 0xFF000000) >> 24) / 255.0
                let g = CGFloat((val & 0x00FF0000) >> 16) / 255.0
                let b = CGFloat((val & 0x0000FF00) >> 8) / 255.0
                let a = CGFloat(val & 0x000000FF) / 255.0
                return UIColor(red: r, green: g, blue: b, alpha: a)
            }
        } else if trimmed.hasPrefix("rgba(") || trimmed.hasPrefix("rgb(") {
            let clean = trimmed
                .replacingOccurrences(of: "rgba(", with: "")
                .replacingOccurrences(of: "rgb(", with: "")
                .replacingOccurrences(of: ")", with: "")
            let parts = clean.split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }
            if parts.count >= 3 {
                let r = (Double(parts[0]) ?? 0) / 255.0
                let g = (Double(parts[1]) ?? 0) / 255.0
                let b = (Double(parts[2]) ?? 0) / 255.0
                let a = parts.count >= 4 ? (Double(parts[3]) ?? 1.0) : 1.0
                return UIColor(red: CGFloat(r), green: CGFloat(g), blue: CGFloat(b), alpha: CGFloat(a))
            }
        }
        return UIColor.systemYellow
    }
}
