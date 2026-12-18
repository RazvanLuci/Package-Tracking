package ro.scd.packagetracking.mobile

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Receives the events pushed by the server. The server speaks STOMP over a plain WebSocket (/ws),
 * so this class sends the two STOMP frames it needs (CONNECT, SUBSCRIBE) and parses MESSAGE frames.
 */
class LiveClient(
    private val onState: (connected: Boolean, info: String) -> Unit,
    private val onEvent: (JSONObject) -> Unit
) {
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private var socket: WebSocket? = null
    @Volatile private var closedByUser = false
    @Volatile private var generation = 0

    fun connect(baseUrl: String) {
        disconnect()
        closedByUser = false
        val gen = ++generation
        val url = baseUrl.trimEnd('/').replaceFirst("http", "ws") + "/ws"
        val request = try {
            Request.Builder().url(url).build()
        } catch (e: IllegalArgumentException) {
            onState(false, "Adresă invalidă")
            return
        }

        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send("CONNECT\naccept-version:1.2\nhost:localhost\n\n\u0000")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                when {
                    text.startsWith("CONNECTED") -> {
                        webSocket.send("SUBSCRIBE\nid:sub-0\ndestination:/topic/parcels\n\n\u0000")
                        onState(true, "Conectat la $url")
                    }
                    text.startsWith("MESSAGE") -> {
                        val body = text.substringAfter("\n\n", "").trimEnd('\u0000')
                        try {
                            onEvent(JSONObject(body))
                        } catch (e: Exception) {
                            // ignore malformed frame
                        }
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onState(false, "Deconectat: ${t.message ?: "eroare"}")
                scheduleReconnect(baseUrl, gen)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onState(false, "Deconectat")
                scheduleReconnect(baseUrl, gen)
            }
        })
    }

    private fun scheduleReconnect(baseUrl: String, gen: Int) {
        if (closedByUser || gen != generation) return
        Thread {
            try {
                Thread.sleep(5000)
            } catch (e: InterruptedException) {
                return@Thread
            }
            if (!closedByUser && gen == generation) connect(baseUrl)
        }.start()
    }

    fun disconnect() {
        closedByUser = true
        generation++
        socket?.close(1000, null)
        socket = null
    }
}
