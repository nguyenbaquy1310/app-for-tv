package vn.syduong.tvmusic

import android.content.*
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        // Android 10+ chỉ cho mở khi đã cấp quyền "hiển thị trên ứng dụng khác"
        runCatching {
            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { Log.e("Boot", "Không tự mở được", it) }
    }
}
