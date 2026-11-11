package com.minhquan.expobase.customdavconverter

import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.ArrayList

class DavToMp4Remuxer {

    data class ConvertResult(
        val success: Boolean,
        val outputPath: String,
        val width: Int = 1920,
        val height: Int = 1080,
        val durationMs: Long = 0,
        val error: String? = null
    )

    data class DhavFrame(
        val nalData: ByteArray,
        val isKeyFrame: Boolean,
        val timeSec: Long? = null
    )

    private fun parseDhavTimeInSeconds(rawTime: Int): Long {
        val sec = rawTime and 0x3F
        val min = (rawTime shr 6) and 0x3F
        val hour = (rawTime shr 12) and 0x1F
        val day = (rawTime shr 17) and 0x1F
        val month = (rawTime shr 22) and 0x0F
        val year = ((rawTime ushr 26) and 0x3F) + 2000L
        return sec + min * 60L + hour * 3600L + day * 86400L
    }

    fun convert(
        inputPath: String,
        outputPath: String,
        targetFps: Int = 25,
        expectedDurationSec: Double? = null
    ): ConvertResult {
        val inputFile = File(inputPath)
        if (!inputFile.exists() || inputFile.length() == 0L) {
            return ConvertResult(false, outputPath, error = "Input file does not exist or is empty")
        }

        val outputFile = File(outputPath)
        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) {
            outputFile.delete()
        }

        var muxer: MediaMuxer? = null
        var fis: FileInputStream? = null

        try {
            fis = FileInputStream(inputFile)
            val fileSize = inputFile.length().toInt()
            val fileBytes = ByteArray(fileSize)
            var totalRead = 0
            while (totalRead < fileSize) {
                val read = fis.read(fileBytes, totalRead, fileSize - totalRead)
                if (read == -1) break
                totalRead += read
            }

            val frames = extractDhavFrames(fileBytes)
            if (frames.isEmpty()) {
                return ConvertResult(false, outputPath, error = "No video frames found in .dav file")
            }

            var sps: ByteArray? = null
            var pps: ByteArray? = null
            var isHevc = false
            var vps: ByteArray? = null

            // Find parameter sets
            for (frame in frames) {
                val nals = extractAnnexBNals(frame.nalData)
                for (nal in nals) {
                    if (nal.size < 5) continue
                    val startCodeOffset = if (nal.size > 3 && nal[2].toInt() == 1) 3 else 4
                    if (nal.size <= startCodeOffset) continue

                    val nalTypeByte = nal[startCodeOffset].toInt()
                    val nalTypeAvc = nalTypeByte and 0x1F
                    val nalTypeHevc = (nalTypeByte shr 1) and 0x3F

                    if (nalTypeAvc == 7 && sps == null) {
                        sps = nal
                    } else if (nalTypeAvc == 8 && pps == null) {
                        pps = nal
                    }

                    if (nalTypeHevc == 32 && vps == null) {
                        vps = nal
                        isHevc = true
                    } else if (nalTypeHevc == 33 && sps == null) {
                        sps = nal
                        isHevc = true
                    } else if (nalTypeHevc == 34 && pps == null) {
                        pps = nal
                        isHevc = true
                    }
                }
                if (sps != null && pps != null && (!isHevc || vps != null)) {
                    break
                }
            }

            // Calculate precise total duration from DHAV timestamps or expected duration
            val firstTime = frames.firstOrNull { it.timeSec != null }?.timeSec
            val lastTime = frames.lastOrNull { it.timeSec != null }?.timeSec
            val dhavDurationSec = if (firstTime != null && lastTime != null && lastTime > firstTime) {
                (lastTime - firstTime).toDouble()
            } else null

            val finalDurationSec = expectedDurationSec?.takeIf { it > 1.0 }
                ?: dhavDurationSec?.takeIf { it > 1.0 }
                ?: (frames.size.toDouble() / targetFps)

            val frameDurationUs = ((finalDurationSec * 1_000_000.0) / frames.size).toLong()
            val totalDurationMs = (finalDurationSec * 1000.0).toLong()
            val effectiveFps = maxOf(5, minOf(60, Math.round(frames.size / finalDurationSec).toInt()))

            var width = 2560
            var height = 1440

            val mime = if (isHevc) MediaFormat.MIMETYPE_VIDEO_HEVC else MediaFormat.MIMETYPE_VIDEO_AVC
            val format = MediaFormat.createVideoFormat(mime, width, height)
            format.setInteger(MediaFormat.KEY_FRAME_RATE, effectiveFps)

            if (sps != null) {
                format.setByteBuffer("csd-0", ByteBuffer.wrap(sps))
            }
            if (pps != null) {
                format.setByteBuffer("csd-1", ByteBuffer.wrap(pps))
            }
            if (vps != null) {
                format.setByteBuffer("csd-2", ByteBuffer.wrap(vps))
            }

            muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val trackIndex = muxer.addTrack(format)
            muxer.start()

            var ptsUs = 0L
            val bufferInfo = MediaCodec.BufferInfo()
            val maxBufferSize = maxOf(1024 * 1024, frames.maxOfOrNull { it.nalData.size } ?: 1024)
            val byteBuffer = ByteBuffer.allocateDirect(maxBufferSize)

            for (frame in frames) {
                byteBuffer.clear()
                byteBuffer.put(frame.nalData)
                byteBuffer.flip()

                bufferInfo.offset = 0
                bufferInfo.size = frame.nalData.size
                bufferInfo.presentationTimeUs = ptsUs
                bufferInfo.flags = if (frame.isKeyFrame) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0

                muxer.writeSampleData(trackIndex, byteBuffer, bufferInfo)
                ptsUs += frameDurationUs
            }

            muxer.stop()
            muxer.release()
            muxer = null

            return ConvertResult(
                success = true,
                outputPath = outputPath,
                width = width,
                height = height,
                durationMs = totalDurationMs
            )
        } catch (e: Exception) {
            try {
                muxer?.stop()
            } catch (_: Exception) {}
            try {
                muxer?.release()
            } catch (_: Exception) {}
            return ConvertResult(false, outputPath, error = e.message ?: "Failed to remux .dav file")
        } finally {
            try {
                fis?.close()
            } catch (_: Exception) {}
        }
    }

    private fun extractDhavFrames(data: ByteArray): List<DhavFrame> {
        val list = ArrayList<DhavFrame>()
        val len = data.size
        var offset = 0

        val isDhav = len >= 4 && data[0] == 'D'.code.toByte() && data[1] == 'H'.code.toByte() &&
                data[2] == 'A'.code.toByte() && data[3] == 'V'.code.toByte()

        if (isDhav) {
            val bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
            while (offset < len - 16) {
                if (data[offset] == 'D'.code.toByte() && data[offset + 1] == 'H'.code.toByte() &&
                    data[offset + 2] == 'A'.code.toByte() && data[offset + 3] == 'V'.code.toByte()
                ) {
                    val frameType = data[offset + 4].toInt() and 0xFF
                    val rawTime = bb.getInt(offset + 8)
                    val frameLen = bb.getInt(offset + 12)

                    if (frameLen < 16 || offset + frameLen > len) {
                        break
                    }

                    // 0xfd = I-frame, 0xfc = P-frame
                    if (frameType == 0xfd || frameType == 0xfc) {
                        var nalStart = -1
                        for (i in offset until (offset + minOf(frameLen, 128) - 4)) {
                            if (data[i] == 0.toByte() && data[i + 1] == 0.toByte() &&
                                data[i + 2] == 0.toByte() && data[i + 3] == 1.toByte()
                            ) {
                                nalStart = i
                                break
                            }
                        }

                        if (nalStart != -1) {
                            var nalEnd = offset + frameLen
                            // Check for 'dhav' trailer (8 bytes: 'dhav' + length)
                            if (frameLen >= 8 &&
                                data[nalEnd - 8] == 'd'.code.toByte() && data[nalEnd - 7] == 'h'.code.toByte() &&
                                data[nalEnd - 6] == 'a'.code.toByte() && data[nalEnd - 5] == 'v'.code.toByte()
                            ) {
                                nalEnd -= 8
                            }

                            if (nalEnd > nalStart) {
                                val frameBytes = data.copyOfRange(nalStart, nalEnd)
                                val parsedTime = try { parseDhavTimeInSeconds(rawTime) } catch (_: Exception) { null }
                                list.add(DhavFrame(frameBytes, isKeyFrame = (frameType == 0xfd), timeSec = parsedTime))
                            }
                        }
                    }

                    offset += frameLen
                } else {
                    offset++
                }
            }
        }

        if (list.isEmpty()) {
            // Fallback raw Annex B extraction
            val rawNals = extractAnnexBNals(data)
            for (nal in rawNals) {
                list.add(DhavFrame(nal, isKeyFrame = false))
            }
        }

        return list
    }

    private fun extractAnnexBNals(data: ByteArray): List<ByteArray> {
        val outList = ArrayList<ByteArray>()
        var i = 0
        var lastStart = -1
        val end = data.size

        while (i < end - 4) {
            val isStart4 = data[i] == 0.toByte() && data[i + 1] == 0.toByte() && data[i + 2] == 0.toByte() && data[i + 3] == 1.toByte()
            val isStart3 = data[i] == 0.toByte() && data[i + 1] == 0.toByte() && data[i + 2] == 1.toByte()

            if (isStart4 || isStart3) {
                if (lastStart != -1 && i > lastStart) {
                    outList.add(data.copyOfRange(lastStart, i))
                }
                lastStart = i
                i += if (isStart4) 4 else 3
            } else {
                i++
            }
        }

        if (lastStart != -1 && lastStart < end) {
            outList.add(data.copyOfRange(lastStart, end))
        }

        return outList
    }
}
