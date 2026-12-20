package dev.falsis.vessel.tv.lan

import dev.falsis.vessel.data.UpsertIptvProfilePayload
import dev.falsis.vessel.data.VesselRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Ephemeral, zero-dependency LAN Web Setup server for Android TV.
 * Lets any phone/iOS/PC browser on the same Wi-Fi scan a QR code and push
 * plugin repository URLs, IPTV M3U playlists, or TMDB API keys directly to the TV.
 */
class TvLanSetupServer(private val repo: VesselRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var token: String = ""

    @Volatile
    var setupUrl: String? = null
        private set

    fun start(onStatus: (String) -> Unit = {}): String? {
        stop()
        val ip = detectLanIpv4() ?: return null
        token = (100000..999999).random().toString()
        val sock = runCatching { ServerSocket(0) }.getOrNull() ?: return null
        serverSocket = sock
        val url = "http://$ip:${sock.localPort}/setup/$token"
        setupUrl = url

        acceptJob = scope.launch {
            while (isActive && !sock.isClosed) {
                val client = runCatching { sock.accept() }.getOrNull() ?: break
                launch {
                    runCatching { handleClient(client, onStatus) }
                    runCatching { client.close() }
                }
            }
        }
        return url
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        setupUrl = null
    }

    private suspend fun handleClient(
        socket: java.net.Socket,
        onStatus: (String) -> Unit,
    ) {
        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
        val requestLine = reader.readLine() ?: return
        val parts = requestLine.split(" ")
        if (parts.size < 2) return
        val method = parts[0]
        val path = parts[1]

        var contentLength = 0
        while (true) {
            val header = reader.readLine() ?: break
            if (header.isEmpty()) break
            if (header.startsWith("Content-Length:", ignoreCase = true)) {
                contentLength = header.substringAfter(":").trim().toIntOrNull() ?: 0
            }
        }

        if (!path.startsWith("/setup/$token")) {
            writeHttp(socket, 404, "text/plain", "Not Found")
            return
        }

        if (method.equals("POST", ignoreCase = true) && contentLength in 1..32768) {
            val buf = CharArray(contentLength)
            var read = 0
            while (read < contentLength) {
                val r = reader.read(buf, read, contentLength - read)
                if (r <= 0) break
                read += r
            }
            val body = String(buf, 0, read)
            val params = parseForm(body)
            val pluginSrc = params["plugin"].orEmpty().trim()
            val m3uUrl = params["m3u"].orEmpty().trim()
            val m3uName = params["m3uName"].orEmpty().trim().ifBlank { "TV IPTV" }
            val tmdbKey = params["tmdb"].orEmpty().trim()

            val results = mutableListOf<String>()
            if (pluginSrc.isNotEmpty()) {
                runCatching { repo.installSource(pluginSrc) }
                    .onSuccess { results += "Plugin source installed" }
                    .onFailure { results += "Plugin error: ${it.message}" }
            }
            if (m3uUrl.isNotEmpty()) {
                runCatching {
                    repo.upsertIptvProfile(
                        UpsertIptvProfilePayload(
                            id = "tv-iptv-${System.currentTimeMillis()}",
                            name = m3uName,
                            kind = "m3u",
                            serverUrl = m3uUrl,
                        ),
                    )
                }.onSuccess { results += "IPTV added: $m3uName" }
                    .onFailure { results += "IPTV error: ${it.message}" }
            }
            if (tmdbKey.isNotEmpty()) {
                runCatching { repo.setTmdbApiKey(tmdbKey) }
                    .onSuccess { results += "TMDB API key saved" }
                    .onFailure { results += "TMDB error: ${it.message}" }
            }
            val summary = if (results.isEmpty()) "No fields provided." else results.joinToString(" • ")
            onStatus(summary)
            repo.notify(summary)
            writeHttp(socket, 200, "text/html; charset=utf-8", renderHtml(summary))
            return
        }

        writeHttp(socket, 200, "text/html; charset=utf-8", renderHtml(null))
    }

    private fun parseForm(raw: String): Map<String, String> {
        val out = mutableMapOf<String, String>()
        for (pair in raw.split("&")) {
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val k = URLDecoder.decode(pair.substring(0, eq), "UTF-8")
            val v = URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
            out[k] = v
        }
        return out
    }

    private fun writeHttp(socket: java.net.Socket, status: Int, contentType: String, body: String) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 $status OK\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        val out = socket.getOutputStream()
        out.write(header.toByteArray(StandardCharsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun renderHtml(message: String?): String = """
        <!doctype html>
        <html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
        <title>Vessel TV Setup</title>
        <style>
          body{font-family:system-ui,sans-serif;background:#0d0d14;color:#f4f4f8;max-width:480px;margin:24px auto;padding:0 16px}
          h1{font-size:22px;margin-bottom:4px} p{color:#a1a1b5;font-size:14px}
          .card{background:#181825;border:1px solid #2e2e44;border-radius:14px;padding:16px;margin-top:16px}
          label{display:block;font-size:13px;font-weight:600;margin:10px 0 6px}
          input{width:100%;box-sizing:border-box;padding:10px 12px;border-radius:10px;border:1px solid #353552;background:#11111b;color:#fff;font-size:14px}
          button{margin-top:16px;width:100%;padding:12px;border:none;border-radius:10px;background:#cba6f7;color:#0d0d14;font-weight:700;font-size:15px;cursor:pointer}
          .msg{padding:10px 12px;border-radius:10px;background:#233529;color:#a6e3a1;margin-top:12px;font-size:13px}
        </style></head><body>
        <h1>Vessel TV — Quick Setup</h1>
        <p>Send plugins, IPTV playlists, or API keys directly to your TV over local Wi-Fi.</p>
        ${if (!message.isNullOrBlank()) "<div class='msg'>$message</div>" else ""}
        <form method="POST" class="card">
          <label>Plugin / Repository URL or Shortcode</label>
          <input name="plugin" placeholder="e.g. anthology or https://.../repo.json" />
          <label>IPTV M3U URL (optional)</label>
          <input name="m3u" placeholder="https://example.com/playlist.m3u" />
          <label>IPTV Name (optional)</label>
          <input name="m3uName" placeholder="My IPTV" />
          <label>TMDB API Key (optional)</label>
          <input name="tmdb" placeholder="TMDB v3 API Key" />
          <button type="submit">Send to TV</button>
        </form></body></html>
    """.trimIndent()

    private fun detectLanIpv4(): String? {
        return runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress
                    }
                }
            }
            null
        }.getOrNull()
    }
}
