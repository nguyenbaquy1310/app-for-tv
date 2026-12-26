package vn.syduong.tvmusic

import android.content.Context
import android.util.Log
import java.net.*
import kotlin.concurrent.thread

/** Trang cấu hình trong mạng nội bộ, chỉ chạy khi hộp thoại trên TV đang mở. */
class PhoneSetup(context: Context, private val onSaved: () -> Unit) {
    private val prefs = context.getSharedPreferences("cloud", Context.MODE_PRIVATE)
    private val pin = (100000 + java.security.SecureRandom().nextInt(900000)).toString()
    private var server: ServerSocket? = null
    private var wrong = 0

    fun start(): String {
        val ip = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
        }.getOrNull() ?: return "TV chưa vào mạng Wi-Fi/LAN."
        val s = runCatching { ServerSocket(8080) }.getOrNull() ?: return "Cổng 8080 đang bận, hãy mở lại."
        server = s
        thread {
            while (!s.isClosed) runCatching { s.accept().use { serve(it) } }
                .onFailure { if (!s.isClosed) Log.w("Setup", "Yêu cầu lỗi", it) }
        }
        return "Điện thoại cùng Wi-Fi, mở:  http://$ip:8080\nMã PIN:  $pin"
    }

    fun stop() { runCatching { server?.close() } }

    private fun serve(socket: Socket) {
        socket.soTimeout = 3000
        val input = socket.getInputStream().bufferedReader(Charsets.ISO_8859_1)
        val request = input.readLine() ?: return
        var length = 0
        for (i in 1..60) {
            val line = input.readLine()
            if (line.isNullOrEmpty()) break
            if (line.startsWith("Content-Length:", true)) length = line.substringAfter(':').trim().toIntOrNull() ?: 0
        }
        var message = ""
        var saved = false
        if (request.startsWith("POST") && length in 1..2000) {
            val body = CharArray(length)
            var read = 0
            while (read < length) {
                val n = input.read(body, read, length - read)
                if (n < 0) return
                read += n
            }
            val form = String(body).split('&').associate {
                it.substringBefore('=') to URLDecoder.decode(it.substringAfter('=', ""), "UTF-8").trim()
            }
            val user = form["user"].orEmpty()
            val key = form["key"].orEmpty()
            when {
                wrong >= 5 -> message = "Sai PIN quá nhiều. Đóng và mở lại hộp thoại trên TV."
                form["pin"] != pin -> { wrong++; message = "Sai mã PIN." }
                user.isEmpty() || key.isEmpty() -> message = "Nhập đủ Username và AIO Key."
                else -> {
                    prefs.edit().putString("user", user).putString("key", key)
                        .putString("tv", if (form["tv"] == "2") "2" else "1")
                        .putLong("stamp", System.currentTimeMillis()).apply()
                    message = "Đã lưu. Xem trạng thái kết nối trên TV."
                    saved = true
                }
            }
        }
        val html = """<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<style>body{font:18px sans-serif;background:#3d462b;color:#fff;max-width:420px;margin:auto;padding:20px}
input,select,button{width:100%;box-sizing:border-box;font-size:18px;padding:12px;margin:6px 0;border:0;border-radius:6px}</style>
<h2>Sỹ Dương Music</h2><p>$message</p><form method="post">
<input name="pin" inputmode="numeric" placeholder="Mã PIN trên TV" required>
<input name="user" placeholder="Adafruit IO Username" autocapitalize="none" required>
<input name="key" type="password" placeholder="AIO Key" required>
<select name="tv"><option value="1">TV 1</option><option value="2">TV 2</option></select>
<button>Lưu và kết nối</button></form>""".toByteArray()
        socket.getOutputStream().apply {
            write("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\nContent-Length: ${html.size}\r\nConnection: close\r\n\r\n".toByteArray())
            write(html)
            flush()
        }
        if (saved) onSaved()
    }
}
