package com.tgdrive.app.auth

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.util.Base64

/**
 * One-time Telegram QR login → JWT, over `GET /api/auth/ws`.
 *
 * Flow:
 *  1. Open websocket to `/api/auth/ws` on your teldrive host
 *  2. Server pushes a QR-encodable payload (Telegram auth flow id + URL)
 *  3. User scans with the Telegram app on their phone
 *  4. Server confirms + mints a JWT → pushed back over the socket
 *  5. State becomes [State.Authenticated]; caller stores via [TokenStore]
 *
 * v1.8.3 has no cookie refresh endpoint, so this QR step is the only
 * re-auth path. Trigger it again when the app gets a 401.
 *
 * ponytail: hand-rolled WS client (RFC 6455 subset, text frames only).
 * Ceiling: no ping/pong, no continuation frames, no TLS. If teldrive ever
 * needs secure WS or binary frames, switch to OkHttp's WebSocket instead.
 */
class QrLogin(
    private val host: String,          // e.g. "172.19.0.10"
    private val port: Int = 8080,
) {
    sealed interface State {
        data object Idle : State
        data object Connecting : State
        data class QrReady(val payload: String) : State
        data object Scanning : State
        data class Authenticated(val token: String) : State
        data class Failed(val reason: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private val rng = SecureRandom()
    private var socket: Socket? = null

    /**
     * Open the websocket, wait for QR, then wait for the post-scan JWT.
     * Runs on [Dispatchers.IO]. Safe to call again for a retry.
     */
    fun run(scope: CoroutineScope) {
        _state.value = State.Connecting
        scope.launch(Dispatchers.IO) {
            try {
                Socket().use { sock ->
                    socket = sock
                    sock.connect(InetSocketAddress(host, port), 8_000)
                    sock.soTimeout = 300_000  // 5 min for the user to scan

                    val key = Base64.getEncoder().encodeToString(randomBytes(16))
                    val hs = buildString {
                        append("GET /api/auth/ws HTTP/1.1\r\n")
                        append("Host: $host:$port\r\n")
                        append("Upgrade: websocket\r\n")
                        append("Connection: Upgrade\r\n")
                        append("Sec-WebSocket-Key: $key\r\n")
                        append("Sec-WebSocket-Version: 13\r\n\r\n")
                    }
                    sock.getOutputStream().apply {
                        write(hs.toByteArray())
                        flush()
                    }

                    val statusLine = readHttpHeaders(sock.getInputStream()).firstOrNull().orEmpty()
                    if ("101" !in statusLine) {
                        _state.value = State.Failed("handshake failed: $statusLine")
                        return@launch
                    }

                    // First text frame = QR payload; later text frame = JWT.
                    var gotQr = false
                    while (true) {
                        val frame = readFrame(sock.getInputStream()) ?: break
                        if (frame.opcode == 0x8) {           // close
                            _state.value = State.Failed("server closed the login socket")
                            break
                        }
                        if (frame.opcode !in listOf(0x1, 0x2)) continue  // ignore ping/pong
                        val text = String(frame.data, Charsets.UTF_8)
                        if (!gotQr) {
                            gotQr = true
                            _state.value = State.QrReady(text)
                        } else if (text.count { it == '.' } == 2 && text.length > 50) {
                            _state.value = State.Authenticated(text)     // JWT shape
                            break
                        } else {
                            _state.value = State.Scanning
                        }
                    }
                }
            } catch (e: Exception) {
                if (_state.value !is State.Authenticated) {
                    _state.value = State.Failed(e.message ?: e.toString())
                }
            } finally {
                socket = null
            }
        }
    }

    fun cancel() {
        try { socket?.close() } catch (_: Exception) {}
    }

    // ── minimal websocket frame codec (RFC 6455 subset) ─────────────────────

    private fun randomBytes(n: Int) = ByteArray(n).also { rng.nextBytes(it) }

    /** Read until CRLFCRLF; returns header lines. */
    private fun readHttpHeaders(inp: InputStream): List<String> {
        val sb = StringBuilder()
        while (true) {
            val b = inp.read()
            if (b < 0) break
            sb.append(b.toChar())
            if (sb.endsWith("\r\n\r\n")) break
        }
        return sb.toString().split("\r\n").filter { it.isNotBlank() }
    }

    private class Frame(val opcode: Int, val data: ByteArray)

    private fun readFrame(inp: InputStream): Frame? {
        val b1 = inp.read(); if (b1 < 0) return null
        val b2 = inp.read(); if (b2 < 0) return null
        val opcode = b1 and 0x0F
        var len = (b2 and 0x7F).toLong()
        val masked = (b2 and 0x80) != 0
        if (len == 126L) {
            val hi = inp.read(); val lo = inp.read()
            if (hi < 0 || lo < 0) return null
            len = ((hi and 0xFF) shl 8 or (lo and 0xFF)).toLong()
        } else if (len == 127L) {
            len = 0
            repeat(8) {
                val v = inp.read(); if (v < 0) return null
                len = (len shl 8) or (v and 0xFF).toLong()
            }
        }
        val mask = if (masked) ByteArray(4).also { m ->
            for (i in m.indices) {
                val v = inp.read(); if (v < 0) return null
                m[i] = v.toByte()
            }
        } else ByteArray(0)
        val data = ByteArray(len.toInt())
        var read = 0
        while (read < data.size) {
            val chunk = inp.read(data, read, data.size - read)
            if (chunk < 0) break
            read += chunk
        }
        if (masked) for (i in data.indices) {
            data[i] = (data[i].toInt() xor mask[i % 4].toInt()).toByte()
        }
        return Frame(opcode, data)
    }
}
