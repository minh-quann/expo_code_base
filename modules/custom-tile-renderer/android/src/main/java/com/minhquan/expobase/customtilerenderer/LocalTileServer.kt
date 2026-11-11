package com.minhquan.expobase.customtilerenderer

import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.regex.Pattern

class LocalTileServer(private val renderer: TileRenderer) {
    private var serverSocket: ServerSocket? = null
    private var executor: ExecutorService? = null
    private var isRunning = false
    var port: Int = 0
        private set

    companion object {
        private const val TAG = "LocalTileServer"
        // Pattern: /tiles/{layerId}/{z}/{x}/{y}.png
        private val TILE_PATH_PATTERN = Pattern.compile("^/tiles/([^/]+)/(\\d+)/(\\d+)/(\\d+)\\.png.*$")
    }

    @Synchronized
    fun start(): Int {
        if (isRunning && serverSocket != null) {
            return port
        }

        try {
            // Bind to 127.0.0.1 with port 0 (OS allocates available random free port)
            val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
            serverSocket = socket
            port = socket.localPort
            isRunning = true

            executor = Executors.newFixedThreadPool(4)

            Thread({
                Log.d(TAG, "LocalTileServer listening on http://127.0.0.1:$port")
                while (isRunning && !socket.isClosed) {
                    try {
                        val client = socket.accept()
                        executor?.execute { handleClient(client) }
                    } catch (e: Exception) {
                        if (!isRunning) break
                        Log.e(TAG, "Accept error: ${e.message}")
                    }
                }
            }, "TileServer-AcceptThread").start()

            return port
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start tile server: ${e.message}", e)
            throw e
        }
    }

    private fun handleClient(client: Socket) {
        try {
            client.soTimeout = 3000
            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
            val firstLine = reader.readLine() ?: return client.close()

            // Parse: GET /tiles/... HTTP/1.1
            val parts = firstLine.split(" ")
            if (parts.size < 2 || parts[0] != "GET") {
                sendResponse(client.getOutputStream(), 400, "Bad Request", null)
                client.close()
                return
            }

            val path = parts[1]
            val matcher = TILE_PATH_PATTERN.matcher(path)
            if (!matcher.matches()) {
                sendResponse(client.getOutputStream(), 404, "Not Found", null)
                client.close()
                return
            }

            val layerId = matcher.group(1) ?: ""
            val zoom = matcher.group(2)?.toIntOrNull() ?: 0
            val x = matcher.group(3)?.toIntOrNull() ?: 0
            val y = matcher.group(4)?.toIntOrNull() ?: 0

            val tileBytes = renderer.renderTile(layerId, x, y, zoom)
            sendPngResponse(client.getOutputStream(), tileBytes)
        } catch (e: Exception) {
            // Socket closed or timeout
        } finally {
            try {
                client.close()
            } catch (_: Exception) {}
        }
    }

    private fun sendPngResponse(out: OutputStream, data: ByteArray) {
        val header = "HTTP/1.1 200 OK\r\n" +
                "Content-Type: image/png\r\n" +
                "Content-Length: ${data.size}\r\n" +
                "Cache-Control: public, max-age=86400\r\n" +
                "Connection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.US_ASCII))
        out.write(data)
        out.flush()
    }

    private fun sendResponse(out: OutputStream, statusCode: Int, statusText: String, body: String?) {
        val bodyBytes = body?.toByteArray(Charsets.UTF_8) ?: ByteArray(0)
        val header = "HTTP/1.1 $statusCode $statusText\r\n" +
                "Content-Type: text/plain\r\n" +
                "Content-Length: ${bodyBytes.size}\r\n" +
                "Connection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.US_ASCII))
        if (bodyBytes.isNotEmpty()) {
            out.write(bodyBytes)
        }
        out.flush()
    }

    @Synchronized
    fun stop() {
        isRunning = false
        try {
            serverSocket?.close()
        } catch (_: Exception) {}
        serverSocket = null

        executor?.shutdownNow()
        executor = null
    }

    fun getTileUrlTemplate(layerId: String): String {
        return "http://127.0.0.1:$port/tiles/$layerId/{z}/{x}/{y}.png"
    }
}
