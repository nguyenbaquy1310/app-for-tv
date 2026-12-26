package vn.syduong.tvmusic

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import java.io.File

/** Ưu tiên nhạc chép vào bộ nhớ TV; nếu không có thì dùng nhạc đóng gói trong APK. */
object MusicLibrary {
    fun load(context: Context): List<MediaItem> {
        val local = context.getExternalFilesDir("music")?.listFiles()
            ?.filter { it.isFile && it.extension.equals("mp3", true) }
            ?.sortedBy { it.name }.orEmpty()
        if (local.isNotEmpty()) return local.map { item(it.name, Uri.fromFile(it)) }
        return context.assets.list("music").orEmpty()
            .filter { it.endsWith(".mp3", true) }.sorted()
            .map { item(it, Uri.Builder().scheme("asset").path("/music/$it").build()) }
    }

    private fun item(name: String, uri: Uri) =
        MediaItem.Builder().setMediaId(name.substringBeforeLast('.')).setUri(uri).build()
}
