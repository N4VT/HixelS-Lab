package com.h.imagelab
import android.app.*
import android.content.*
import android.graphics.Bitmap
import android.os.IBinder
import androidx.compose.runtime.*
import kotlinx.coroutines.*

object Work {
    var busy by mutableStateOf(false); var progress by mutableFloatStateOf(0f)
    var before by mutableStateOf<Bitmap?>(null); var live by mutableStateOf<Bitmap?>(null)
    var result by mutableStateOf<Bitmap?>(null); var msg by mutableStateOf("")
    private var job: Job? = null
    fun small(b: Bitmap): Bitmap { val k = minOf(1f, 2048f / maxOf(b.width, b.height))
        return Bitmap.createScaledBitmap(b, maxOf(1, (b.width * k).toInt()), maxOf(1, (b.height * k).toInt()), true).let { if (it === b) b.copy(Bitmap.Config.ARGB_8888, false) else it } }
    fun cancel() { job?.cancel() }
    fun run(c: Context, block: suspend CoroutineScope.() -> Unit) {
        val app = c.applicationContext; busy = true; progress = 0f; msg = ""; live = null
        app.startForegroundService(Intent(app, KeepAlive::class.java))
        job = CoroutineScope(Dispatchers.Default).launch {
            try { block() } catch (e: CancellationException) { msg = "Dibatalkan" }
            catch (e: Throwable) { msg = if (e is OutOfMemoryError) "Memori tidak cukup" else e.message ?: "Gagal memproses" }
            finally { busy = false; app.stopService(Intent(app, KeepAlive::class.java)) }
        }
    }
}

class KeepAlive : Service() {
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("w", "Proses", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, "w").setSmallIcon(R.drawable.logo).setContentTitle("HixelS sedang memproses").build())
        return START_NOT_STICKY
    }
    override fun onTaskRemoved(i: Intent?) {
        if (!getSharedPreferences("set", MODE_PRIVATE).getBoolean("bg", true)) { Work.cancel(); stopSelf() }
    }
}
