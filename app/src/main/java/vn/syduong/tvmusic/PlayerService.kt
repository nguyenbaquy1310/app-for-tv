package vn.syduong.tvmusic

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class PlayerService : MediaSessionService() {
    private var session: MediaSession? = null
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("state", MODE_PRIVATE) }
    private val autosave = object : Runnable {
        override fun run() { save(); handler.postDelayed(this, 5000) }
    }

    private var cloud: Cloud? = null

    override fun onCreate() {
        super.onCreate()
        val audio = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audio, true)
            .setWakeMode(C.WAKE_MODE_LOCAL).build()
        val items = MusicLibrary.load(this)
        player.repeatMode = prefs.getInt("repeat", Player.REPEAT_MODE_ALL)
        player.shuffleModeEnabled = prefs.getBoolean("shuffle", false)
        player.addListener(object : Player.Listener {
            private var errors = 0
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) errors = 0
            }
            // File hỏng: bỏ qua, chỉ dừng khi mọi bài đều lỗi
            override fun onPlayerError(error: PlaybackException) {
                Log.e("Player", "Lỗi phát ${player.currentMediaItem?.mediaId}", error)
                if (++errors >= player.mediaItemCount) return
                player.seekTo((player.currentMediaItemIndex + 1) % player.mediaItemCount, 0)
                player.prepare()
            }
        })
        if (items.isNotEmpty()) {
            val last = items.indexOfFirst { it.mediaId == prefs.getString("track", null) }
            player.setMediaItems(items, last.coerceAtLeast(0), if (last >= 0) prefs.getLong("position", 0) else 0)
            player.prepare()
            player.play()
        }
        session = MediaSession.Builder(this, player).build()
        handler.post(autosave)
        cloud = Cloud(this, player).also { it.start() }
    }

    private fun save() {
        val p = session?.player ?: return
        val id = p.currentMediaItem?.mediaId ?: return
        prefs.edit().putString("track", id).putLong("position", p.currentPosition)
            .putInt("repeat", p.repeatMode).putBoolean("shuffle", p.shuffleModeEnabled).apply()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        cloud?.stop()
        handler.removeCallbacks(autosave)
        save()
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}
