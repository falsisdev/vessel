package dev.falsis.vessel.util

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

data class PhoneLinkCopy(
    val lang: String = "en",
    val pageTitle: String = "Send Plugin Link to Vessel TV",
    val heading: String = "Send Plugin Link",
    val description: String = "Paste a configured plugin link, manifest URL, or shortcode below. It will open automatically on your TV.",
    val placeholder: String = "https://... or shortcode",
    val submitLabel: String = "Send to TV",
    val invalidTitle: String = "Invalid or empty link",
    val invalidBody: String = "Please paste a valid plugin link or shortcode and try again.",
    val sentTitle: String = "Sent to TV",
    val sentBody: String = "The plugin link was sent to your TV screen. You can close this page.",
    val alreadySentTitle: String = "Already Sent",
    val alreadySentBody: String = "This one-time session is already complete.",
)

/**
 * Ephemeral, single-use LAN HTTP receiver so users can scan a QR code on Android TV
 * with their phone camera and push a single plugin/repository URL (or shortcode) directly
 * into the Extensions screen without typing long configured links on a D-Pad.
 */
class PhoneLinkReceiver private constructor(
    val url: String,
    private val serverSocket: ServerSocket,
    private val token: String,
    private val copy: PhoneLinkCopy,
    private val onLinkReceived: (String) -> Unit,
) {
    private val closed = AtomicBoolean(false)
    private val delivered = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val workerPool = Executors.newFixedThreadPool(MAX_CONCURRENT_CONNECTIONS)
    private val connPermits = Semaphore(MAX_CONCURRENT_CONNECTIONS)
    private val autoCloseRunnable = Runnable { close() }

    private fun startLoop() {
        mainHandler.postDelayed(autoCloseRunnable, SESSION_IDLE_TIMEOUT_MS)
        thread(name = "vessel-phone-link", isDaemon = true) {
            while (!closed.get() && !serverSocket.isClosed) {
                val socket = runCatching { serverSocket.accept() }.getOrNull() ?: break
                if (!connPermits.tryAcquire()) {
                    runCatching {
                        sendResponse(socket, "503 Service Unavailable", "text/plain; charset=utf-8", "Too many connections.")
                        socket.close()
                    }
                    continue
                }
                workerPool.execute {
                    try {
                        handleClient(socket)
                    } finally {
                        connPermits.release()
                    }
                }
            }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            runCatching {
                sock.soTimeout = 10_000
                val input = BufferedInputStream(sock.getInputStream())
                val headerBytes = ByteArrayOutputStream()
                var matched = 0
                val term = byteArrayOf('\r'.code.toByte(), '\n'.code.toByte(), '\r'.code.toByte(), '\n'.code.toByte())
                while (headerBytes.size() < 8192) {
                    val b = input.read()
                    if (b == -1) break
                    headerBytes.write(b)
                    if (b.toByte() == term[matched]) {
                        matched++
                        if (matched == 4) break
                    } else {
                        matched = if (b.toByte() == term[0]) 1 else 0
                    }
                }
                val headerText = headerBytes.toString(StandardCharsets.UTF_8.name())
                val lines = headerText.split("\r\n")
                val requestLine = lines.firstOrNull().orEmpty()
                val parts = requestLine.split(" ")
                if (parts.size < 2) {
                    sendResponse(sock, "400 Bad Request", "text/plain; charset=utf-8", "Bad request")
                    return
                }
                val method = parts[0].uppercase()
                val rawTarget = parts[1]
                val path = rawTarget.substringBefore('?')
                val query = rawTarget.substringAfter('?', "")
                val reqToken = parseQueryParam(query, "t")

                if (reqToken != token) {
                    sendResponse(sock, "403 Forbidden", "text/plain; charset=utf-8", "Invalid or expired link.")
                    return
                }

                when {
                    method == "GET" && (path == "/" || path == "/index.html") -> {
                        sendResponse(sock, "200 OK", "text/html; charset=utf-8", buildFormHtml(token, copy))
                    }
                    method == "POST" && path == "/submit" -> {
                        val contentLength = lines
                            .drop(1)
                            .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                            ?.substringAfter(':')
                            ?.trim()
                            ?.toIntOrNull()
                            ?.coerceIn(0, 8192)
                            ?: 0
                        val bodyBytes = ByteArray(contentLength)
                        var offset = 0
                        while (offset < contentLength) {
                            val read = input.read(bodyBytes, offset, contentLength - offset)
                            if (read <= 0) break
                            offset += read
                        }
                        val body = String(bodyBytes, 0, offset, StandardCharsets.UTF_8)
                        val contentType = lines
                            .drop(1)
                            .firstOrNull { it.startsWith("Content-Type:", ignoreCase = true) }
                            ?.substringAfter(':')
                            ?.trim()
                            .orEmpty()
                        val rawLink = extractSubmittedLink(body, contentType).trim()
                        if (rawLink.isEmpty() || rawLink.length > 2048) {
                            sendResponse(
                                sock,
                                "400 Bad Request",
                                "text/html; charset=utf-8",
                                buildStatusHtml(copy.lang, copy.invalidTitle, copy.invalidBody, false),
                            )
                            return
                        }
                        if (delivered.compareAndSet(false, true)) {
                            sendResponse(
                                sock,
                                "200 OK",
                                "text/html; charset=utf-8",
                                buildStatusHtml(copy.lang, copy.sentTitle, copy.sentBody, true),
                            )
                            mainHandler.post {
                                onLinkReceived(rawLink)
                                close()
                            }
                        } else {
                            sendResponse(
                                sock,
                                "200 OK",
                                "text/html; charset=utf-8",
                                buildStatusHtml(copy.lang, copy.alreadySentTitle, copy.alreadySentBody, true),
                            )
                        }
                    }
                    else -> {
                        sendResponse(sock, "404 Not Found", "text/plain; charset=utf-8", "Not found")
                    }
                }
            }
        }
    }

    fun close() {
        if (closed.compareAndSet(false, true)) {
            mainHandler.removeCallbacks(autoCloseRunnable)
            runCatching { serverSocket.close() }
            workerPool.shutdownNow()
        }
    }

    companion object {
        private const val MAX_CONCURRENT_CONNECTIONS = 4
        private const val SESSION_IDLE_TIMEOUT_MS = 5 * 60 * 1000L

        fun start(
            copy: PhoneLinkCopy = PhoneLinkCopy(),
            onLinkReceived: (String) -> Unit,
        ): Result<PhoneLinkReceiver> = runCatching {
            val ip = findLocalIpv4Address()
                ?: error("No local Wi-Fi or Ethernet IPv4 address found.")
            val serverSocket = ServerSocket(0, 8, InetAddress.getByName("0.0.0.0"))
            val tokenBytes = ByteArray(8)
            SecureRandom().nextBytes(tokenBytes)
            val token = tokenBytes.joinToString("") { "%02x".format(it) }
            val url = "http://$ip:${serverSocket.localPort}/?t=$token"
            PhoneLinkReceiver(url, serverSocket, token, copy, onLinkReceived).also { it.startLoop() }
        }

        fun renderQrBitmap(content: String, sizePx: Int = 512): Bitmap {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(matrix.width * matrix.height)
            for (y in 0 until matrix.height) {
                val offset = y * matrix.width
                for (x in 0 until matrix.width) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            return Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
            }
        }

        private fun isRfc1918Ipv4(host: String): Boolean {
            val octets = host.split('.')
            if (octets.size != 4) return false
            val a = octets[0].toIntOrNull() ?: return false
            val b = octets[1].toIntOrNull() ?: return false
            return a == 10 || (a == 192 && b == 168) || (a == 172 && b in 16..31)
        }

        private fun isVpnOrVirtualInterface(name: String): Boolean {
            val low = name.lowercase()
            return low.startsWith("tun") ||
                low.startsWith("wg") ||
                low.startsWith("ppp") ||
                low.startsWith("tap") ||
                low.startsWith("utun") ||
                low.startsWith("ipsec") ||
                low.startsWith("docker") ||
                low.startsWith("rmnet")
        }

        private fun findLocalIpv4Address(): String? {
            val candidates = mutableListOf<String>()
            val ifaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull() ?: return null
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                if (isVpnOrVirtualInterface(iface.name.orEmpty())) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val host = addr.hostAddress ?: continue
                        if (isRfc1918Ipv4(host)) {
                            return host
                        }
                        candidates.add(host)
                    }
                }
            }
            return candidates.firstOrNull()
        }

        private fun parseQueryParam(query: String, key: String): String? {
            if (query.isEmpty()) return null
            for (pair in query.split('&')) {
                val k = pair.substringBefore('=')
                if (k == key) {
                    val v = pair.substringAfter('=', "")
                    return runCatching { URLDecoder.decode(v, StandardCharsets.UTF_8.name()) }.getOrDefault(v)
                }
            }
            return null
        }

        private fun extractSubmittedLink(body: String, contentType: String): String {
            return if (contentType.contains("application/x-www-form-urlencoded", ignoreCase = true)) {
                parseQueryParam(body, "url").orEmpty()
            } else {
                body
            }
        }

        private fun sendResponse(socket: Socket, status: String, contentType: String, body: String) {
            val bytes = body.toByteArray(StandardCharsets.UTF_8)
            val header = buildString {
                append("HTTP/1.1 ").append(status).append("\r\n")
                append("Content-Type: ").append(contentType).append("\r\n")
                append("Content-Length: ").append(bytes.size).append("\r\n")
                append("Connection: close\r\n")
                append("Cache-Control: no-store\r\n\r\n")
            }
            val out = socket.getOutputStream()
            out.write(header.toByteArray(StandardCharsets.UTF_8))
            out.write(bytes)
            out.flush()
        }

        private fun escapeHtml(raw: String): String =
            raw.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")

        private fun buildFormHtml(token: String, copy: PhoneLinkCopy): String = """
<!doctype html>
<html lang="${escapeHtml(copy.lang)}">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>${escapeHtml(copy.pageTitle)}</title>
  <style>
    * { box-sizing: border-box; }
    body {
      margin: 0; min-height: 100vh; display: flex; align-items: center; justify-content: center;
      padding: 20px; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      background: radial-gradient(circle at top left, rgba(203,166,247,0.22), transparent 55%), #0f111a;
      color: #f4f4f8;
    }
    .card {
      width: 100%; max-width: 440px; padding: 24px; border-radius: 20px;
      background: rgba(24,27,39,0.92); border: 1px solid rgba(255,255,255,0.1);
      box-shadow: 0 20px 50px rgba(0,0,0,0.45);
    }
    .badge {
      display: inline-block; padding: 4px 10px; border-radius: 999px;
      background: rgba(203,166,247,0.16); color: #cba6f7;
      font-size: 12px; font-weight: 700; letter-spacing: 0.04em; margin-bottom: 12px;
    }
    h1 { margin: 0 0 8px; font-size: 22px; font-weight: 800; letter-spacing: -0.02em; }
    p { margin: 0 0 18px; color: #a6adc8; font-size: 14px; line-height: 1.5; }
    textarea {
      width: 100%; min-height: 92px; padding: 14px; border-radius: 14px;
      background: #11131d; color: #fff; border: 1px solid rgba(255,255,255,0.16);
      font-size: 15px; line-height: 1.4; resize: vertical; outline: none;
    }
    textarea:focus { border-color: #cba6f7; }
    button {
      width: 100%; margin-top: 14px; padding: 14px; border: none; border-radius: 999px;
      background: #cba6f7; color: #11111b; font-size: 16px; font-weight: 800; cursor: pointer;
    }
    button:active { transform: scale(0.99); }
  </style>
</head>
<body>
  <div class="card">
    <div class="badge">VESSEL TV</div>
    <h1>${escapeHtml(copy.heading)}</h1>
    <p>${escapeHtml(copy.description)}</p>
    <form method="POST" action="/submit?t=$token">
      <textarea name="url" placeholder="${escapeHtml(copy.placeholder)}" autofocus required></textarea>
      <button type="submit">${escapeHtml(copy.submitLabel)}</button>
    </form>
  </div>
</body>
</html>
        """.trimIndent()

        private fun buildStatusHtml(lang: String, title: String, message: String, ok: Boolean): String {
            val accent = if (ok) "#a6e3a1" else "#f38ba8"
            return """
<!doctype html>
<html lang="${escapeHtml(lang)}">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>${escapeHtml(title)}</title>
  <style>
    body {
      margin: 0; min-height: 100vh; display: flex; align-items: center; justify-content: center;
      padding: 20px; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      background: #0f111a; color: #f4f4f8; text-align: center;
    }
    .card {
      width: 100%; max-width: 400px; padding: 28px 24px; border-radius: 20px;
      background: rgba(24,27,39,0.94); border: 1px solid rgba(255,255,255,0.1);
    }
    h1 { margin: 0 0 10px; font-size: 22px; color: $accent; }
    p { margin: 0; color: #a6adc8; font-size: 14px; line-height: 1.5; }
  </style>
</head>
<body>
  <div class="card">
    <h1>${escapeHtml(title)}</h1>
    <p>${escapeHtml(message)}</p>
  </div>
</body>
</html>
            """.trimIndent()
        }
    }
}
