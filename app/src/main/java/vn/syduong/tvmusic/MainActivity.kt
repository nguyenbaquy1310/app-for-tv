package vn.syduong.tvmusic

import android.app.Activity
import android.content.ComponentName
import android.graphics.BitmapFactory
import android.os.*
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

class MainActivity : Activity() {
    private var future: ListenableFuture<MediaController>? = null
    private var player: MediaController? = null
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { render(); handler.postDelayed(this, 500) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)
        click(R.id.prev) { it.seekToPrevious() }
        click(R.id.next) { it.seekToNext() }
        click(R.id.play) {
            if (it.isPlaying) it.pause() else {
                if (it.playbackState == Player.STATE_IDLE) it.prepare()
                it.play()
            }
        }
        click(R.id.shuffle) { it.shuffleModeEnabled = !it.shuffleModeEnabled }
        click(R.id.repeat) {
            it.repeatMode = if (it.repeatMode == Player.REPEAT_MODE_ALL) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
        }
        findViewById<View>(R.id.server).setOnClickListener { showCloudDialog(this) }
        findViewById<View>(R.id.play).requestFocus()
    }

    private fun click(id: Int, action: (MediaController) -> Unit) =
        findViewById<View>(id).setOnClickListener { player?.let(action); render() }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, PlayerService::class.java))
        val f = MediaController.Builder(this, token).buildAsync()
        future = f
        f.addListener({
            if (!f.isCancelled) runCatching { player = f.get() }
        }, { runOnUiThread(it) })
        handler.post(tick)
    }

    override fun onStop() {
        handler.removeCallbacks(tick)
        future?.let { MediaController.releaseFuture(it) }
        player = null
        super.onStop()
    }

    private fun text(id: Int, value: CharSequence) { findViewById<TextView>(id).text = value }

    private fun time(ms: Long) = (ms.coerceAtLeast(0) / 1000).let { "%d:%02d".format(it / 60, it % 60) }

    private var artKey: String? = null

    private fun render() {
        val p = player ?: return
        text(R.id.server, getSharedPreferences("cloud", MODE_PRIVATE).getString("status", null) ?: "Kết nối server")
        val meta = p.mediaMetadata
        text(R.id.title, meta.title ?: p.currentMediaItem?.mediaId ?: "Chưa có nhạc")
        text(R.id.artist, meta.artist ?: if (p.mediaItemCount == 0) "Thêm file MP3 theo hướng dẫn" else "")
        val art = meta.artworkData
        val key = "${p.currentMediaItem?.mediaId}-${art?.size}"
        if (key != artKey) {
            artKey = key
            val image = findViewById<ImageView>(R.id.art)
            val bitmap = art?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            if (bitmap != null) image.setImageBitmap(bitmap) else image.setImageResource(R.drawable.icon)
        }
        val duration = p.duration.coerceAtLeast(0)
        findViewById<ProgressBar>(R.id.progress).progress =
            if (duration > 0) (p.currentPosition * 1000 / duration).toInt() else 0
        text(R.id.time, "${time(p.currentPosition)} / ${time(duration)}")
        text(R.id.play, if (p.isPlaying) "Tạm dừng" else "Phát")
        text(R.id.shuffle, if (p.shuffleModeEnabled) "Ngẫu nhiên: bật" else "Ngẫu nhiên: tắt")
        text(R.id.repeat, if (p.repeatMode == Player.REPEAT_MODE_ONE) "Lặp: 1 bài" else "Lặp: tất cả")
    }
}
