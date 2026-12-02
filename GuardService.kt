package com.kidshield.app

import android.app.*
import android.content.Intent
import android.graphics.*
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.ServiceCompat
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

class GuardService : Service() {
    private val threshold = 0.7f   // lower = stricter
    private var mp: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var interp: Interpreter? = null
    private var cover: TextView? = null
    private val ui = Handler(Looper.getMainLooper())
    private val thread = HandlerThread("ks-scan").apply { start() }
    private val bg = Handler(thread.looper)
    private var running = false
    private var hideAt = 0L

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i == null || i.action == "STOP") { stopSelf(); return START_NOT_STICKY }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("ks", "W3Y", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "ks").setContentTitle("W3Y is protecting this device")
            .setSmallIcon(android.R.drawable.ic_secure).build()
        ServiceCompat.startForeground(this, 1, n, 0x20) // mediaProjection
        @Suppress("DEPRECATION") val data = i.getParcelableExtra<Intent>("data")
        if (data == null) { stopSelf(); return START_NOT_STICKY }
        try {
            interp = Interpreter(loadModel())
            mp = getSystemService(MediaProjectionManager::class.java).getMediaProjection(i.getIntExtra("code", 0), data)
            mp!!.registerCallback(object : MediaProjection.Callback() { override fun onStop() { stopSelf() } }, ui)
            val dm = resources.displayMetrics
            val w = dm.widthPixels / 4; val h = dm.heightPixels / 4
            reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
            vd = mp!!.createVirtualDisplay("ks", w, h, dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, null)
            running = true; bg.post(scan)
            getSharedPreferences("ks", MODE_PRIVATE).edit().putBoolean("on", true).apply()
        } catch (e: Exception) { stopSelf() }
        return START_NOT_STICKY
    }

    private fun loadModel() = assets.openFd("nsfw.tflite").let { fd ->
        FileInputStream(fd.fileDescriptor).channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
    }

    private val scan = object : Runnable {
        override fun run() {
            if (!running) return
            val img = try { reader?.acquireLatestImage() } catch (e: Exception) { null }
            if (img != null) try {
                val p = img.planes[0]
                val full = Bitmap.createBitmap(p.rowStride / p.pixelStride, img.height, Bitmap.Config.ARGB_8888)
                full.copyPixelsFromBuffer(p.buffer)
                val bmp = Bitmap.createScaledBitmap(Bitmap.createBitmap(full, 0, 0, img.width, img.height), 224, 224, true)
                if (score(bmp) > threshold) ui.post { show() }
            } catch (e: Exception) {} finally { img.close() }
            bg.postDelayed(this, 1000)
        }
    }

    // Yahoo open_nsfw style input: 224x224 BGR, mean-subtracted. Output [sfw, nsfw].
    private fun score(b: Bitmap): Float {
        val buf = ByteBuffer.allocateDirect(224 * 224 * 3 * 4).order(ByteOrder.nativeOrder())
        val px = IntArray(224 * 224); b.getPixels(px, 0, 224, 0, 0, 224, 224)
        for (c in px) {
            buf.putFloat((c and 0xFF) - 104f); buf.putFloat(((c shr 8) and 0xFF) - 117f); buf.putFloat(((c shr 16) and 0xFF) - 123f)
        }
        val out = Array(1) { FloatArray(2) }
        interp!!.run(buf, out)
        return out[0][1]
    }

    private val hide = object : Runnable {
        override fun run() {
            if (SystemClock.uptimeMillis() < hideAt) { ui.postDelayed(this, 500); return }
            cover?.let { try { getSystemService(WindowManager::class.java).removeView(it) } catch (e: Exception) {} }
            cover = null
        }
    }

    private fun show() {
        hideAt = SystemClock.uptimeMillis() + 4000
        if (cover != null) return
        val sp = getSharedPreferences("ks", MODE_PRIVATE); val k = "d_" + SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        sp.edit().putInt("total", sp.getInt("total", 0) + 1).putInt(k, sp.getInt(k, 0) + 1).apply()
        Cloud.push(this)
        val t = TextView(this).apply {
            setBackgroundColor(Color.BLACK); setTextColor(Color.WHITE); textSize = 22f
            gravity = Gravity.CENTER; text = "🚫 Blocked by W3Y"
        }
        val lp = WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE)
        getSystemService(WindowManager::class.java).addView(t, lp)
        cover = t; ui.post(hide)
    }

    override fun onDestroy() {
        running = false; getSharedPreferences("ks", MODE_PRIVATE).edit().putBoolean("on", false).apply(); ui.removeCallbacksAndMessages(null)
        cover?.let { try { getSystemService(WindowManager::class.java).removeView(it) } catch (e: Exception) {} }
        vd?.release(); reader?.close(); try { mp?.stop() } catch (e: Exception) {}
        thread.quitSafely(); super.onDestroy()
    }
}
