import ExpoModulesCore
import AVFoundation
import VideoToolbox
import CoreMedia

public class CustomDavConverterModule: Module {
  public func definition() -> ModuleDefinition {
    Name("CustomDavConverter")

    AsyncFunction("convertDavToMp4") { (inputPath: String, options: [String: Any?]?) -> [String: Any?] in
      return try await withCheckedThrowingContinuation { continuation in
        DispatchQueue.global(qos: .userInitiated).async {
          var actualInput = inputPath
          if actualInput.hasPrefix("file://") {
            actualInput = String(actualInput.dropFirst(7))
            if let decoded = actualInput.removingPercentEncoding {
              actualInput = decoded
            }
          }

          let customOutputPath = options?["outputPath"] as? String
          let targetFps = options?["targetFps"] as? Int ?? 25
          let expectedDurationSec = options?["expectedDurationSec"] as? Double

          var tempDavFileToDelete: URL? = nil

          // Handle remote download if needed via URLSession
          if actualInput.hasPrefix("http://") || actualInput.hasPrefix("https://") {
            guard let url = URL(string: actualInput) else {
              continuation.resume(returning: [
                "success": false,
                "outputPath": "",
                "error": "Invalid URL string: \(actualInput)"
              ])
              return
            }

            var request = URLRequest(url: url)
            request.timeoutInterval = 60
            let semaphore = DispatchSemaphore(value: 0)
            var downloadedData: Data?
            var downloadError: Error?

            let task = URLSession.shared.dataTask(with: request) { data, response, error in
              downloadedData = data
              downloadError = error
              semaphore.signal()
            }
            task.resume()
            semaphore.wait()

            guard let fileData = downloadedData, !fileData.isEmpty, downloadError == nil else {
              continuation.resume(returning: [
                "success": false,
                "outputPath": "",
                "error": "Failed to download remote file: \(downloadError?.localizedDescription ?? "Empty response")"
              ])
              return
            }

            let tempDavUrl = FileManager.default.temporaryDirectory.appendingPathComponent("temp_download_\(UUID().uuidString).dav")
            do {
              try fileData.write(to: tempDavUrl)
              actualInput = tempDavUrl.path
              tempDavFileToDelete = tempDavUrl
            } catch {
              continuation.resume(returning: [
                "success": false,
                "outputPath": "",
                "error": "Failed to save temp file: \(error.localizedDescription)"
              ])
              return
            }
          }

          let fileUrl = URL(fileURLWithPath: actualInput)
          guard let fileData = try? Data(contentsOf: fileUrl), !fileData.isEmpty else {
            if let tempToDelete = tempDavFileToDelete {
              try? FileManager.default.removeItem(at: tempToDelete)
            }
            continuation.resume(returning: [
              "success": false,
              "outputPath": "",
              "error": "Input file does not exist or is empty at \(actualInput)"
            ])
            return
          }

          let outputUrl: URL
          if let custom = customOutputPath {
            var clean = custom.hasPrefix("file://") ? String(custom.dropFirst(7)) : custom
            if let decoded = clean.removingPercentEncoding {
              clean = decoded
            }
            outputUrl = URL(fileURLWithPath: clean)
          } else {
            outputUrl = FileManager.default.temporaryDirectory.appendingPathComponent("dav_converted_\(Int64(Date().timeIntervalSince1970 * 1000)).mp4")
          }

          try? FileManager.default.removeItem(at: outputUrl)

          let fps = targetFps
          let result = self.remuxDavToMp4(data: fileData, outputUrl: outputUrl, fps: fps, expectedDurationSec: expectedDurationSec)

          // 1. Immediately delete intermediate downloaded .dav file to save 50% disk space
          if let tempToDelete = tempDavFileToDelete {
            try? FileManager.default.removeItem(at: tempToDelete)
          }

          // 2. Automatically prune old converted videos (LRU: Max 15 files / Max 150MB / TTL 48h)
          self.pruneDiskCache()

          continuation.resume(returning: result)
        }
      }
    }

    AsyncFunction("isDavFile") { (filePath: String) -> Bool in
      var path = filePath
      if path.hasPrefix("file://") {
        path = String(path.dropFirst(7))
      }
      if let decoded = path.removingPercentEncoding {
        path = decoded
      }
      let url = URL(fileURLWithPath: path)
      guard let handle = try? FileHandle(forReadingFrom: url) else {
        return path.lowercased().hasSuffix(".dav")
      }
      defer { try? handle.close() }
      let headerData = handle.readData(ofLength: 4)
      if headerData.count >= 4, let header = String(data: headerData, encoding: .ascii) {
        if header == "DHAV" || header == "DAHU" {
          return true
        }
      }
      return path.lowercased().hasSuffix(".dav")
    }

    AsyncFunction("clearCache") { () -> Bool in
      let fileManager = FileManager.default
      let tempDir = fileManager.temporaryDirectory
      guard let fileUrls = try? fileManager.contentsOfDirectory(at: tempDir, includingPropertiesForKeys: nil) else {
        return true
      }
      for url in fileUrls {
        let name = url.lastPathComponent
        if name.hasPrefix("dav_converted_") || name.hasPrefix("temp_download_") || name.hasPrefix("temp_asset_") {
          try? fileManager.removeItem(at: url)
        }
      }
      return true
    }

    AsyncFunction("getCacheSize") { () -> Int64 in
      let fileManager = FileManager.default
      let tempDir = fileManager.temporaryDirectory
      guard let fileUrls = try? fileManager.contentsOfDirectory(at: tempDir, includingPropertiesForKeys: [.fileSizeKey]) else {
        return 0
      }
      var totalBytes: Int64 = 0
      for url in fileUrls {
        let name = url.lastPathComponent
        if name.hasPrefix("dav_converted_") || name.hasPrefix("temp_download_") || name.hasPrefix("temp_asset_") {
          if let attrs = try? fileManager.attributesOfItem(atPath: url.path),
             let size = (attrs[.size] as? NSNumber)?.int64Value {
            totalBytes += size
          }
        }
      }
      return totalBytes
    }
  }

  // MARK: - Disk Cache Management (LRU Eviction)
  private func pruneDiskCache(maxFiles: Int = 15, maxTotalBytes: Int64 = 150 * 1024 * 1024) {
    let fileManager = FileManager.default
    let tempDir = fileManager.temporaryDirectory

    guard let fileUrls = try? fileManager.contentsOfDirectory(
      at: tempDir,
      includingPropertiesForKeys: [.contentModificationDateKey, .fileSizeKey],
      options: [.skipsHiddenFiles]
    ) else { return }

    var videoFiles = [(url: URL, date: Date, size: Int64)]()
    let now = Date()
    let maxAge: TimeInterval = 48 * 3600 // 48 hours

    for url in fileUrls {
      let name = url.lastPathComponent
      if name.hasPrefix("dav_converted_") || name.hasPrefix("temp_download_") || name.hasPrefix("temp_asset_") {
        if let attrs = try? fileManager.attributesOfItem(atPath: url.path),
           let modDate = attrs[.modificationDate] as? Date,
           let size = (attrs[.size] as? NSNumber)?.int64Value {
          // Immediately purge old temp downloads or files older than 48h
          if now.timeIntervalSince(modDate) > maxAge || name.hasPrefix("temp_download_") {
            try? fileManager.removeItem(at: url)
          } else {
            videoFiles.append((url: url, date: modDate, size: size))
          }
        }
      }
    }

    // Sort newest to oldest
    videoFiles.sort { $0.date > $1.date }

    var totalBytes: Int64 = 0
    for (index, file) in videoFiles.enumerated() {
      totalBytes += file.size
      if index >= maxFiles || totalBytes > maxTotalBytes {
        try? fileManager.removeItem(at: file.url)
      }
    }
  }

  // MARK: - Remuxing Engine
  private func remuxDavToMp4(data: Data, outputUrl: URL, fps: Int, expectedDurationSec: Double? = nil) -> [String: Any?] {
    // 1. Extract Frames (Access Units) from DHAV or raw stream
    let frames = extractFrames(from: data)
    guard !frames.isEmpty else {
      return [
        "success": false,
        "outputPath": "",
        "error": "No valid video frames found in .dav file"
      ]
    }

    // 2. Scan for SPS, PPS, VPS with precise codec verification
    var avcSps: Data?
    var avcPps: Data?
    var hevcVps: Data?
    var hevcSps: Data?
    var hevcPps: Data?

    for frame in frames {
      for nal in frame.nals {
        guard nal.count > 4 else { continue }
        let startOffset = (nal[2] == 1) ? 3 : 4
        guard nal.count > startOffset + 2 else { continue }

        let b0 = nal[startOffset]
        let b1 = nal[startOffset + 1]

        // Check H.264 (AVC) SPS (7) / PPS (8)
        let avcType = Int(b0 & 0x1F)
        if avcType == 7 && avcSps == nil {
          // H.264 SPS: b1 is profile_idc (66=Baseline, 77=Main, 100=High, 110, 122, 244)
          if [66, 77, 88, 100, 110, 122, 244].contains(Int(b1)) {
            avcSps = nal.subdata(in: startOffset..<nal.count)
          }
        } else if avcType == 8 && avcPps == nil {
          avcPps = nal.subdata(in: startOffset..<nal.count)
        }

        // Check H.265 (HEVC) VPS (32) / SPS (33) / PPS (34)
        let hevcType = Int((b0 >> 1) & 0x3F)
        if hevcType == 32 && hevcVps == nil {
          hevcVps = nal.subdata(in: startOffset..<nal.count)
        } else if hevcType == 33 && hevcSps == nil {
          hevcSps = nal.subdata(in: startOffset..<nal.count)
        } else if hevcType == 34 && hevcPps == nil {
          hevcPps = nal.subdata(in: startOffset..<nal.count)
        }
      }
    }

    let isHevc = (hevcVps != nil && hevcSps != nil && hevcPps != nil)

    // 3. Create Format Description
    var formatDescription: CMFormatDescription?

    if isHevc {
      guard let vpsData = hevcVps, let spsData = hevcSps, let ppsData = hevcPps else {
        return [
          "success": false,
          "outputPath": "",
          "error": "Missing VPS/SPS/PPS parameter sets for HEVC stream"
        ]
      }

      let vpsPtr = (vpsData as NSData).bytes.bindMemory(to: UInt8.self, capacity: vpsData.count)
      let spsPtr = (spsData as NSData).bytes.bindMemory(to: UInt8.self, capacity: spsData.count)
      let ppsPtr = (ppsData as NSData).bytes.bindMemory(to: UInt8.self, capacity: ppsData.count)

      let status = CMVideoFormatDescriptionCreateFromHEVCParameterSets(
        allocator: kCFAllocatorDefault,
        parameterSetCount: 3,
        parameterSetPointers: [vpsPtr, spsPtr, ppsPtr],
        parameterSetSizes: [vpsData.count, spsData.count, ppsData.count],
        nalUnitHeaderLength: 4,
        extensions: nil,
        formatDescriptionOut: &formatDescription
      )

      guard status == noErr, formatDescription != nil else {
        return [
          "success": false,
          "outputPath": "",
          "error": "Failed to create HEVC format description (status: \(status))"
        ]
      }
    } else {
      guard let spsData = avcSps, let ppsData = avcPps else {
        return [
          "success": false,
          "outputPath": "",
          "error": "Missing SPS/PPS parameter sets for H.264 stream"
        ]
      }

      let spsPtr = (spsData as NSData).bytes.bindMemory(to: UInt8.self, capacity: spsData.count)
      let ppsPtr = (ppsData as NSData).bytes.bindMemory(to: UInt8.self, capacity: ppsData.count)

      let status = CMVideoFormatDescriptionCreateFromH264ParameterSets(
        allocator: kCFAllocatorDefault,
        parameterSetCount: 2,
        parameterSetPointers: [spsPtr, ppsPtr],
        parameterSetSizes: [spsData.count, ppsData.count],
        nalUnitHeaderLength: 4,
        formatDescriptionOut: &formatDescription
      )

      guard status == noErr, formatDescription != nil else {
        return [
          "success": false,
          "outputPath": "",
          "error": "Failed to create H.264 format description (status: \(status))"
        ]
      }
    }

    guard let formatDesc = formatDescription else {
      return [
        "success": false,
        "outputPath": "",
        "error": "Format description is null"
      ]
    }

    // 4. Initialize AVAssetWriter
    do {
      let writer = try AVAssetWriter(outputURL: outputUrl, fileType: .mp4)
      let writerInput = AVAssetWriterInput(mediaType: .video, outputSettings: nil, sourceFormatHint: formatDesc)
      writerInput.expectsMediaDataInRealTime = false

      guard writer.canAdd(writerInput) else {
        return [
          "success": false,
          "outputPath": outputUrl.absoluteString,
          "error": "Cannot add video track input to AVAssetWriter"
        ]
      }

      writer.add(writerInput)
      writer.startWriting()
      writer.startSession(atSourceTime: .zero)

      var frameIndex: Int64 = 0
      let frameDuration: CMTime
      let totalDurationMs: Int64

      if let exp = expectedDurationSec, exp > 0, frames.count > 0 {
        frameDuration = CMTime(value: Int64(exp * 1000.0), timescale: Int32(frames.count * 1000))
        totalDurationMs = Int64(exp * 1000.0)
      } else {
        frameDuration = CMTime(value: 1, timescale: CMTimeScale(fps))
        totalDurationMs = Int64(Double(frames.count) / Double(fps) * 1000.0)
      }

      for frame in frames {
        // Collect all slice NALs for this frame into single AVCC/HVCC access unit
        var auData = Data()

        for nal in frame.nals {
          let startOffset = (nal[2] == 1) ? 3 : 4
          guard nal.count > startOffset else { continue }

          let nalTypeByte = nal[startOffset]
          let nalTypeAvc = Int(nalTypeByte & 0x1F)
          let nalTypeHevc = Int((nalTypeByte >> 1) & 0x3F)

          let isSlice: Bool
          if isHevc {
            isSlice = (nalTypeHevc >= 0 && nalTypeHevc <= 21)
          } else {
            isSlice = (nalTypeAvc >= 1 && nalTypeAvc <= 5)
          }

          guard isSlice else { continue }

          let bodyLength = nal.count - startOffset
          var lengthBigEndian = UInt32(bodyLength).bigEndian
          auData.append(Data(bytes: &lengthBigEndian, count: 4))
          auData.append(nal.subdata(in: startOffset..<nal.count))
        }

        guard !auData.isEmpty else { continue }

        let sampleSize = auData.count
        var blockBuffer: CMBlockBuffer?

        let memory = malloc(sampleSize)!
        auData.copyBytes(to: memory.bindMemory(to: UInt8.self, capacity: sampleSize), count: sampleSize)

        let bbStatus = CMBlockBufferCreateWithMemoryBlock(
          allocator: kCFAllocatorDefault,
          memoryBlock: memory,
          blockLength: sampleSize,
          blockAllocator: kCFAllocatorMalloc,
          customBlockSource: nil,
          offsetToData: 0,
          dataLength: sampleSize,
          flags: 0,
          blockBufferOut: &blockBuffer
        )

        guard bbStatus == kCMBlockBufferNoErr, let bBuffer = blockBuffer else {
          free(memory)
          continue
        }

        let pts = CMTimeMultiply(frameDuration, multiplier: Int32(frameIndex))
        var timing = CMSampleTimingInfo(duration: frameDuration, presentationTimeStamp: pts, decodeTimeStamp: pts)
        var sampleBuffer: CMSampleBuffer?
        var sampleSizes = [sampleSize]

        let sbStatus = CMSampleBufferCreate(
          allocator: kCFAllocatorDefault,
          dataBuffer: bBuffer,
          dataReady: true,
          makeDataReadyCallback: nil,
          refcon: nil,
          formatDescription: formatDesc,
          sampleCount: 1,
          sampleTimingEntryCount: 1,
          sampleTimingArray: &timing,
          sampleSizeEntryCount: 1,
          sampleSizeArray: &sampleSizes,
          sampleBufferOut: &sampleBuffer
        )

        if sbStatus == noErr, let sb = sampleBuffer {
          // Explicitly tag sync sample (Keyframe) attachments to build accurate MP4 `stss` index
          if let attachments = CMSampleBufferGetSampleAttachmentsArray(sb, createIfNecessary: true) {
            let dict = unsafeBitCast(CFArrayGetValueAtIndex(attachments, 0), to: CFMutableDictionary.self)
            let isKey = (frameIndex == 0) || frame.isKeyFrame
            if isKey {
              CFDictionarySetValue(
                dict,
                Unmanaged.passUnretained(kCMSampleAttachmentKey_DependsOnOthers).toOpaque(),
                Unmanaged.passUnretained(kCFBooleanFalse).toOpaque()
              )
            } else {
              CFDictionarySetValue(
                dict,
                Unmanaged.passUnretained(kCMSampleAttachmentKey_NotSync).toOpaque(),
                Unmanaged.passUnretained(kCFBooleanTrue).toOpaque()
              )
              CFDictionarySetValue(
                dict,
                Unmanaged.passUnretained(kCMSampleAttachmentKey_DependsOnOthers).toOpaque(),
                Unmanaged.passUnretained(kCFBooleanTrue).toOpaque()
              )
            }
          }

          while !writerInput.isReadyForMoreMediaData {
            if writer.status == .failed { break }
            Thread.sleep(forTimeInterval: 0.002)
          }

          if writer.status == .failed {
            break
          }

          writerInput.append(sb)
          frameIndex += 1
        }
      }

      writerInput.markAsFinished()
      let semaphore = DispatchSemaphore(value: 0)
      writer.finishWriting {
        semaphore.signal()
      }
      semaphore.wait()

      if writer.status == .failed {
        return [
          "success": false,
          "outputPath": outputUrl.absoluteString,
          "error": writer.error?.localizedDescription ?? "AVAssetWriter failed during finishWriting"
        ]
      }

      guard frameIndex > 0 else {
        return [
          "success": false,
          "outputPath": "",
          "error": "No video frames were written into MP4 container"
        ]
      }

      guard FileManager.default.fileExists(atPath: outputUrl.path),
            let attr = try? FileManager.default.attributesOfItem(atPath: outputUrl.path),
            let size = attr[.size] as? UInt64, size > 0 else {
        return [
          "success": false,
          "outputPath": "",
          "error": "Converted MP4 file is empty or missing"
        ]
      }

      let dimensions = CMVideoFormatDescriptionGetDimensions(formatDesc)
      let durationMs = (Double(frameIndex) / Double(fps)) * 1000.0

      return [
        "success": true,
        "outputPath": outputUrl.path,
        "width": Int(dimensions.width),
        "height": Int(dimensions.height),
        "duration": Int64(durationMs),
        "error": nil
      ]
    } catch {
      return [
        "success": false,
        "outputPath": "",
        "error": error.localizedDescription
      ]
    }
  }

  // MARK: - Frame Data Structure
  private struct VideoFrame {
    var isKeyFrame: Bool
    var nals: [Data]
  }

  private func extractFrames(from data: Data) -> [VideoFrame] {
    var frames = [VideoFrame]()
    let len = data.count
    guard len >= 16 else { return frames }

    data.withUnsafeBytes { rawBuffer in
      guard let ptr = rawBuffer.bindMemory(to: UInt8.self).baseAddress else { return }

      let isDhav = ptr[0] == 0x44 && ptr[1] == 0x48 && ptr[2] == 0x41 && ptr[3] == 0x56

      if isDhav {
        var offset = 0
        while offset < len - 16 {
          if ptr[offset] == 0x44 && ptr[offset+1] == 0x48 && ptr[offset+2] == 0x41 && ptr[offset+3] == 0x56 {
            let frameType = ptr[offset + 4]
            let frameLen = Int(UInt32(ptr[offset + 12]) | (UInt32(ptr[offset + 13]) << 8) | (UInt32(ptr[offset + 14]) << 16) | (UInt32(ptr[offset + 15]) << 24))

            if frameLen < 16 || offset + frameLen > len {
              offset += 4
              continue
            }

            // 0xfd = I-frame, 0xfc = P-frame
            if frameType == 0xfd || frameType == 0xfc {
              var nalStart = -1
              let searchLimit = min(frameLen, 128)
              for i in offset..<(offset + searchLimit - 3) {
                let is4 = (i + 3 < offset + frameLen) && ptr[i] == 0 && ptr[i+1] == 0 && ptr[i+2] == 0 && ptr[i+3] == 1
                let is3 = ptr[i] == 0 && ptr[i+1] == 0 && ptr[i+2] == 1
                if is4 || is3 {
                  nalStart = i
                  break
                }
              }

              if nalStart != -1 {
                var nalEnd = offset + frameLen
                if frameLen >= 8 &&
                   ptr[nalEnd - 8] == 0x64 && ptr[nalEnd - 7] == 0x68 &&
                   ptr[nalEnd - 6] == 0x61 && ptr[nalEnd - 5] == 0x76 {
                  nalEnd -= 8
                }

                if nalEnd > nalStart {
                  var frameNals = [Data]()
                  extractAnnexBNals(ptr: ptr, start: nalStart, end: nalEnd, data: data, outList: &frameNals)
                  if !frameNals.isEmpty {
                    var isKey = (frameType == 0xfd)
                    for nal in frameNals {
                      let startOffset = (nal[2] == 1) ? 3 : 4
                      if nal.count > startOffset {
                        let b0 = nal[startOffset]
                        let avcType = Int(b0 & 0x1F)
                        let hevcType = Int((b0 >> 1) & 0x3F)
                        if avcType == 5 || avcType == 7 || hevcType == 19 || hevcType == 20 || hevcType == 32 || hevcType == 33 {
                          isKey = true
                          break
                        }
                      }
                    }
                    frames.append(VideoFrame(isKeyFrame: isKey, nals: frameNals))
                  }
                }
              }
            }

            offset += frameLen
          } else {
            offset += 1
          }
        }
      }
    }

    if frames.isEmpty {
      // Fallback: extract raw Annex B stream into individual frames
      var allNals = [Data]()
      data.withUnsafeBytes { rawBuffer in
        if let ptr = rawBuffer.bindMemory(to: UInt8.self).baseAddress {
          extractAnnexBNals(ptr: ptr, start: 0, end: len, data: data, outList: &allNals)
        }
      }
      for nal in allNals {
        frames.append(VideoFrame(isKeyFrame: false, nals: [nal]))
      }
    }

    return frames
  }

  private func extractAnnexBNals(ptr: UnsafePointer<UInt8>, start: Int, end: Int, data: Data, outList: inout [Data]) {
    var i = start
    var lastStart = -1

    while i < end - 3 {
      let isStart4 = (i + 3 < end) && ptr[i] == 0 && ptr[i+1] == 0 && ptr[i+2] == 0 && ptr[i+3] == 1
      let isStart3 = ptr[i] == 0 && ptr[i+1] == 0 && ptr[i+2] == 1

      if isStart4 || isStart3 {
        if lastStart != -1 && i > lastStart {
          outList.append(data.subdata(in: lastStart..<i))
        }
        lastStart = i
        i += isStart4 ? 4 : 3
      } else {
        i += 1
      }
    }

    if lastStart != -1 && lastStart < end {
      outList.append(data.subdata(in: lastStart..<end))
    }
  }
}

