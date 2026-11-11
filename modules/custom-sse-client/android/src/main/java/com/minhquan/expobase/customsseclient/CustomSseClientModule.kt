package com.minhquan.expobase.customsseclient

import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class CustomSseClientModule : Module() {
  private val client: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(30, TimeUnit.SECONDS)
    .readTimeout(0, TimeUnit.MILLISECONDS) // 0 disables read timeout for persistent SSE streams
    .writeTimeout(30, TimeUnit.SECONDS)
    .build()

  private val activeCalls = ConcurrentHashMap<String, Call>()

  override fun definition() = ModuleDefinition {
    Name("CustomSseClient")

    Events(
      "onSseOpen",
      "onSseEvent",
      "onSseError",
      "onSseClose"
    )

    Function("connect") { id: String, url: String, options: Map<String, Any?>? ->
      // Cancel previous connection with same id if any
      activeCalls.remove(id)?.cancel()

      val method = (options?.get("method") as? String)?.uppercase() ?: "GET"
      val rawHeaders = (options?.get("headers") as? Map<*, *>)
      val bodyStr = options?.get("body") as? String

      val requestBuilder = Request.Builder().url(url)

      // Default SSE headers
      requestBuilder.header("Accept", "text/event-stream")
      requestBuilder.header("Cache-Control", "no-cache")

      var contentType = "application/json; charset=utf-8"
      rawHeaders?.forEach { (key, value) ->
        val k = key?.toString() ?: return@forEach
        val v = value?.toString() ?: return@forEach
        if (k.equals("Content-Type", ignoreCase = true)) {
          contentType = v
        }
        requestBuilder.header(k, v)
      }

      if (method == "POST" || method == "PUT" || method == "PATCH") {
        val requestBody = (bodyStr ?: "").toRequestBody(contentType.toMediaTypeOrNull())
        requestBuilder.method(method, requestBody)
      } else {
        requestBuilder.method(method, null)
      }

      val call = client.newCall(requestBuilder.build())
      activeCalls[id] = call

      call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
          val wasActive = activeCalls.remove(id) != null
          if (wasActive) {
            this@CustomSseClientModule.sendEvent("onSseError", mapOf(
              "id" to id,
              "message" to (e.message ?: "Network error"),
              "xhrState" to 4,
              "xhrStatus" to 0
            ))
            this@CustomSseClientModule.sendEvent("onSseClose", mapOf("id" to id))
          }
        }

        override fun onResponse(call: Call, response: Response) {
          if (!activeCalls.containsKey(id)) {
            response.close()
            return
          }

          if (!response.isSuccessful) {
            activeCalls.remove(id)
            val code = response.code
            val message = response.message.ifEmpty { "HTTP $code" }
            this@CustomSseClientModule.sendEvent("onSseError", mapOf(
              "id" to id,
              "message" to message,
              "xhrState" to 4,
              "xhrStatus" to code
            ))
            this@CustomSseClientModule.sendEvent("onSseClose", mapOf("id" to id))
            response.close()
            return
          }

          // Emit connection open
          this@CustomSseClientModule.sendEvent("onSseOpen", mapOf(
            "id" to id,
            "url" to url,
            "statusCode" to response.code
          ))

          val responseBody = response.body
          if (responseBody == null) {
            activeCalls.remove(id)
            this@CustomSseClientModule.sendEvent("onSseClose", mapOf("id" to id))
            response.close()
            return
          }

          val source = responseBody.source()
          var eventType = "message"
          val dataBuffer = StringBuilder()
          var lastEventId: String? = null

          try {
            while (!source.exhausted() && activeCalls.containsKey(id)) {
              val rawLine = source.readUtf8Line() ?: break
              val line = rawLine.trimEnd('\r')

              if (line.isEmpty()) {
                // Empty line triggers event dispatch if there is data
                if (dataBuffer.isNotEmpty() && activeCalls.containsKey(id)) {
                  this@CustomSseClientModule.sendEvent("onSseEvent", mapOf(
                    "id" to id,
                    "event" to eventType,
                    "data" to dataBuffer.toString(),
                    "lastEventId" to (lastEventId ?: ""),
                    "url" to url
                  ))
                  dataBuffer.setLength(0)
                  eventType = "message"
                }
              } else if (line.startsWith(":")) {
                // Comment / keepalive heartbeat line - ignore
                continue
              } else {
                val colonIdx = line.indexOf(':')
                val field: String
                val value: String
                if (colonIdx != -1) {
                  field = line.substring(0, colonIdx).trim()
                  var v = line.substring(colonIdx + 1)
                  if (v.startsWith(" ")) {
                    v = v.substring(1)
                  }
                  value = v
                } else {
                  field = line.trim()
                  value = ""
                }

                when (field) {
                  "event" -> eventType = value
                  "data" -> {
                    if (dataBuffer.isNotEmpty()) {
                      dataBuffer.append("\n")
                    }
                    dataBuffer.append(value)
                  }
                  "id" -> lastEventId = value
                }
              }
            }

            // Flush remaining data on EOF if stream ended before final empty line
            if (dataBuffer.isNotEmpty() && activeCalls.containsKey(id)) {
              this@CustomSseClientModule.sendEvent("onSseEvent", mapOf(
                "id" to id,
                "event" to eventType,
                "data" to dataBuffer.toString(),
                "lastEventId" to (lastEventId ?: ""),
                "url" to url
              ))
            }
          } catch (e: Exception) {
            if (activeCalls.containsKey(id)) {
              this@CustomSseClientModule.sendEvent("onSseError", mapOf(
                "id" to id,
                "message" to (e.message ?: "Stream read error"),
                "xhrState" to 4,
                "xhrStatus" to 0
              ))
            }
          } finally {
            response.close()
            val wasActive = activeCalls.remove(id) != null
            if (wasActive) {
              this@CustomSseClientModule.sendEvent("onSseClose", mapOf("id" to id))
            }
          }
        }
      })
    }

    Function("close") { id: String ->
      val call = activeCalls.remove(id)
      call?.cancel()
    }

    Function("closeAll") {
      activeCalls.forEach { (_, call) -> call.cancel() }
      activeCalls.clear()
    }

    OnDestroy {
      activeCalls.forEach { (_, call) -> call.cancel() }
      activeCalls.clear()
    }
  }
}
