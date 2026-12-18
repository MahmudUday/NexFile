package com.nexfile.app.data

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/** Generates QR codes locally with ZXing. */
object QrGen {
    fun bitmap(text: String, size: Int = 640): Bitmap? {
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
            val pixels = IntArray(size * size)
            for (y in 0 until size) {
                val offset = y * size
                for (x in 0 until size) {
                    pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, size, 0, 0, size, size)
            }
        } catch (_: Throwable) {
            null
        }
    }
}

/**
 * Tiny local HTTP file server for secure LAN / QR sharing.
 * Only clients that know the random token in the URL can read files in the shared folder.
 * The server runs only while the share screen is open and stops when the screen closes.
 */
class LanShareServer(private val root: File) {

    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private val clients = CopyOnWriteArrayList<Socket>()
    @Volatile
    private var running = false

    val token: String = UUID.randomUUID().toString().replace("-", "").take(20)
    var port: Int = 0
        private set

    fun localIp(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList() ?: return null
            for (ni in interfaces) {
                if (!ni.isUp || ni.isLoopback) continue
                for (addr in ni.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        return addr.hostAddress
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun start(): String? {
        if (running) return null
        return try {
            if (!root.exists() || !root.isDirectory) return "Folder not found"
            val socket = ServerSocket(0)
            serverSocket = socket
            port = socket.localPort
            running = true
            acceptThread = Thread {
                while (running) {
                    val client = try {
                        socket.accept()
                    } catch (_: Exception) {
                        break
                    }
                    clients.add(client)
                    Thread { handle(client) }.apply { isDaemon = true; start() }
                }
            }.apply {
                isDaemon = true
                name = "NexFileShare"
                start()
            }
            null
        } catch (e: Exception) {
            running = false
            e.message ?: "Could not start the share server"
        }
    }

    fun url(): String? {
        val ip = localIp() ?: return null
        if (port <= 0) return null
        return "http://$ip:$port/$token/"
    }

    fun stop() {
        running = false
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
        for (c in clients) {
            try {
                c.close()
            } catch (_: Exception) {
            }
        }
        clients.clear()
    }

    private fun handle(client: Socket) {
        try {
            client.soTimeout = 15000
            val input = BufferedInputStream(client.getInputStream())
            val requestLine = readLine(input) ?: return
            // Drain headers
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
            }
            val parts = requestLine.split(" ")
            if (parts.size < 2 || parts[0] != "GET") {
                respond(client.getOutputStream(), 405, "text/plain", "Method not allowed".toByteArray())
                return
            }
            val rawPath = parts[1].substringBefore('?')
            val prefix = "/$token/"
            val out = client.getOutputStream()
            if (!rawPath.startsWith(prefix)) {
                respond(out, 404, "text/plain", "Not found".toByteArray())
                return
            }
            val rel = try {
                URLDecoder.decode(rawPath.removePrefix(prefix), "UTF-8")
            } catch (_: Exception) {
                ""
            }
            val base = root.canonicalFile
            val target = File(base, rel).canonicalFile
            if (target != base && !target.path.startsWith(base.path + File.separator)) {
                respond(out, 403, "text/plain", "Forbidden".toByteArray())
                return
            }
            if (!target.exists()) {
                respond(out, 404, "text/plain", "Not found".toByteArray())
                return
            }
            if (target.isDirectory) {
                serveListing(out, base, target, rel)
            } else {
                serveFile(out, target)
            }
        } catch (_: Exception) {
        } finally {
            try {
                client.close()
            } catch (_: Exception) {
            }
            clients.remove(client)
        }
    }

    private fun serveListing(out: OutputStream, base: File, dir: File, rel: String) {
        val children = try {
            dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        val relClean = rel.trim('/')
        val html = StringBuilder()
        html.append("<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>")
        html.append("<title>NexFile Share</title><style>body{background:#05070b;color:#f2f7ff;font-family:system-ui,sans-serif;margin:0;padding:20px}h1{font-size:20px}a{color:#7db9ff;text-decoration:none;display:block;padding:10px 12px;margin:6px 0;border:1px solid #243247;border-radius:14px;background:#0c1320}small{color:#93a4bf}</style></head><body>")
        html.append("<h1>NexFile Share</h1><small>").append(escape(if (relClean.isEmpty()) "/" else "/$relClean"))
            .append(" · ${children.size} item${if (children.size == 1) "" else "s"}</small>")
        if (relClean.isNotEmpty()) {
            val parent = File(relClean).parent?.replace('\\', '/') ?: ""
            html.append("<a href='/'").append(token).append("/").append(escape(parent)).append("'>⬆ Up</a>")
        }
        for (child in children) {
            val childRel = (if (relClean.isEmpty()) child.name else "$relClean/${child.name}").replace("\\", "/")
            val href = "/$token/" + childRel.split("/").joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
            val suffix = if (child.isDirectory) "/" else ""
            val meta = if (child.isDirectory) "Folder" else FileRepository.formatSize(child.length())
            html.append("<a href='").append(href).append(suffix).append("'>")
                .append(if (child.isDirectory) "📁 " else "📄 ").append(escape(child.name))
                .append(" <small>").append(meta).append("</small></a>")
        }
        html.append("</body></html>")
        respond(out, 200, "text/html; charset=utf-8", html.toString().toByteArray(Charsets.UTF_8))
    }

    private fun serveFile(out: OutputStream, file: File) {
        val length = file.length()
        val safeName = file.name.replace("\"", "_")
        val header = "HTTP/1.1 200 OK\r\n" +
            "Content-Type: ${FileRepository.mimeType(file)}\r\n" +
            "Content-Length: $length\r\n" +
            "Content-Disposition: attachment; filename=\"$safeName\"\r\n" +
            "Accept-Ranges: none\r\n" +
            "Connection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.US_ASCII))
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n <= 0) break
                out.write(buffer, 0, n)
            }
        }
        out.flush()
    }

    private fun respond(out: OutputStream, code: Int, type: String, body: ByteArray) {
        val reason = when (code) {
            200 -> "OK"
            403 -> "Forbidden"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            else -> "Error"
        }
        val header = "HTTP/1.1 $code $reason\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.US_ASCII))
        out.write(body)
        out.flush()
    }

    private fun readLine(input: BufferedInputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val c = input.read()
            if (c == -1) return if (sb.isEmpty()) null else sb.toString()
            if (c == '\n'.code) return sb.toString().trimEnd('\r')
            if (sb.length > 8192) return null
            sb.append(c.toChar())
        }
    }

    private fun escape(text: String): String =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
