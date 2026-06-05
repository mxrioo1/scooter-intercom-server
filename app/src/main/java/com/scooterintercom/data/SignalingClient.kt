package com.scooterintercom.data

import okhttp3.*
import org.json.JSONObject
import java.util.concurrent.TimeUnit

typealias SignalingListener = (type: String, data: JSONObject) -> Unit

class SignalingClient(private val serverUrl: String, private val roomId: String) {
    private var webSocket: WebSocket? = null
    private var listener: SignalingListener? = null
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .build()

    fun connect(listener: SignalingListener) {
        this.listener = listener
        val request = Request.Builder().url("$serverUrl?room=$roomId").build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                listener("open", JSONObject())
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                val json = JSONObject(text)
                val type = json.getString("type")
                listener(type, json)
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                listener("close", JSONObject())
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                listener("error", JSONObject().put("message", t.message))
            }
        })
    }

    fun send(type: String, data: JSONObject) {
        val msg = JSONObject().apply {
            put("type", type)
            data.keys().forEach { key -> put(key, data.get(key)) }
        }
        webSocket?.send(msg.toString())
    }

    fun close() {
        webSocket?.close(1000, null)
    }
}
