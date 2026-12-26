package vn.syduong.tvmusic

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.util.Log
import android.widget.EditText
import android.widget.LinearLayout
import androidx.media3.common.Player
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence

class Cloud(context: Context, private val player: Player) {
    private val prefs = context.getSharedPreferences("cloud", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private var client: MqttAsyncClient? = null
    private var feeds = ""
    private var status = ""

    private val changed = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "stamp") connect()
    }
    private val retry = Runnable { connect() }
    private val heartbeat = object : Runnable {
        override fun run() {
            val state = if (player.isPlaying) "playing" else "paused"
            publish(status, "online|${player.currentMediaItem?.mediaId}|$state")
            main.postDelayed(this, 30_000)
        }
    }

    fun start() {
        prefs.registerOnSharedPreferenceChangeListener(changed)
        connect()
    }

    fun stop() {
        prefs.unregisterOnSharedPreferenceChangeListener(changed)
        close()
    }

    private fun close() {
        main.removeCallbacksAndMessages(null)
        val old = client ?: return
        client = null
        old.setCallback(null)
        Thread { runCatching { old.disconnectForcibly(100, 1000); old.close(true) } }.start()
    }

    private fun show(text: String) = prefs.edit().putString("status", text).apply()

    private fun publish(topic: String, value: String) {
        runCatching { client?.takeIf { it.isConnected }?.publish(topic, value.toByteArray(), 0, false) }
    }

    private fun connect() {
        close()
        val user = prefs.getString("user", "").orEmpty()
        val key = prefs.getString("key", "").orEmpty()
        if (user.isEmpty() || key.isEmpty()) { show("Kết nối server"); return }
        val tv = prefs.getString("tv", "1")
        feeds = "$user/feeds"
        status = "$feeds/tv$tv-status"
        show("Đang kết nối (TV $tv)")
        try {
            val c = MqttAsyncClient("ssl://io.adafruit.com:8883", "sd-tv$tv-${System.currentTimeMillis() % 100000}", MemoryPersistence())
            client = c
            c.setCallback(object : MqttCallbackExtended {
                override fun connectComplete(reconnect: Boolean, uri: String) { main.post {
                    if (client !== c) return@post
                    show("Đã kết nối server (TV $tv)")
                    runCatching {
                        c.subscribe("$feeds/command", 1)
                        c.subscribe("$feeds/volume", 1)
                    }
                    publish("$feeds/volume/get", "") // lấy lại âm lượng mới nhất
                    main.removeCallbacks(heartbeat)
                    main.postDelayed(heartbeat, 2000)
                } }
                override fun connectionLost(cause: Throwable?) { main.post { show("Mất kết nối, đang thử lại") } }
                override fun messageArrived(topic: String, message: MqttMessage) {
                    val value = String(message.payload).trim()
                    main.post { if (client === c) handle(topic.substringAfterLast('/'), value) }
                }
                override fun deliveryComplete(token: IMqttDeliveryToken?) {}
            })
            val options = MqttConnectOptions().apply {
                userName = user
                password = key.toCharArray()
                isAutomaticReconnect = true
                keepAliveInterval = 60
                setWill(status, "offline".toByteArray(), 1, false)
            }
            c.connect(options, null, object : IMqttActionListener {
                override fun onSuccess(token: IMqttToken?) {}
                override fun onFailure(token: IMqttToken?, e: Throwable?) {
                    Log.e("Cloud", "Không kết nối được", e)
                    main.post {
                        if (client !== c) return@post
                        show("Lỗi kết nối, thử lại sau 15 giây")
                        main.postDelayed(retry, 15_000)
                    }
                }
            })
        } catch (e: Exception) {
            Log.e("Cloud", "Cấu hình lỗi", e)
            show("Thông tin server không hợp lệ")
        }
    }

    private fun handle(feed: String, value: String) {
        Log.i("Cloud", "$feed = $value")
        if (feed == "volume") {
            value.toFloatOrNull()?.let { player.volume = (it / 100f).coerceIn(0f, 1f) }
            return
        }
        when (value.uppercase()) {
            "PLAY" -> { if (player.playbackState == Player.STATE_IDLE) player.prepare(); player.play() }
            "PAUSE" -> player.pause()
            "STOP" -> { player.pause(); player.seekTo(0) }
            "NEXT" -> player.seekToNext()
            "PREVIOUS" -> player.seekToPrevious()
            "RESTART" -> player.seekTo(0)
            "MUTE" -> player.volume = 0f
            "UNMUTE" -> player.volume = 1f
        }
    }
}

fun showCloudDialog(activity: Activity) {
    val prefs = activity.getSharedPreferences("cloud", Context.MODE_PRIVATE)
    val box = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    fun field(name: String, label: String, type: Int) = EditText(activity).apply {
        hint = label
        inputType = type
        setText(prefs.getString(name, ""))
        box.addView(this)
    }
    val user = field("user", "Adafruit IO Username", InputType.TYPE_CLASS_TEXT)
    val key = field("key", "AIO Key", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
    val tv = field("tv", "Số TV: 1 hoặc 2", InputType.TYPE_CLASS_NUMBER)
    var dialog: AlertDialog? = null
    val phone = PhoneSetup(activity) { activity.runOnUiThread { dialog?.dismiss() } }
    dialog = AlertDialog.Builder(activity).setTitle("Kết nối server").setView(box)
        .setMessage(phone.start())
        .setNegativeButton("Hủy", null)
        .setPositiveButton("Lưu") { _, _ ->
            prefs.edit().putString("user", user.text.toString().trim())
                .putString("key", key.text.toString().trim())
                .putString("tv", if (tv.text.toString() == "2") "2" else "1")
                .putLong("stamp", System.currentTimeMillis()).apply()
        }.create()
    dialog?.setOnDismissListener { phone.stop() }
    dialog?.show()
}
