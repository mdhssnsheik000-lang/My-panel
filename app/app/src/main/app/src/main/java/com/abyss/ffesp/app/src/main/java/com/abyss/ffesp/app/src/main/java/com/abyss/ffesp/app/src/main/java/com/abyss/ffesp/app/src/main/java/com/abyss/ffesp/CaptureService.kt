package com.abyss.ffesp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager

class CaptureService : Service() {
    companion object {
        const val ACTION_START = "start"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
    }

    private var projection: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var handler: Handler? = null
    private var thread: HandlerThread? = null
    private var detector: TFLiteHelper? = null
    private var w = 0; private var h = 0; private var dpi = 0
    private var lastT = 0L

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        thread = HandlerThread("cap").also { it.start() }
        handler = Handler(thread!!.looper)
        detector = TFLiteHelper(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("cap", "cap", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == ACTION_START) {
            val n = Notification.Builder(this, "cap")
                .setContentTitle("FF ESP").setContentText("capture")
                .setSmallIcon(android.R.drawable.ic_menu_view).setOngoing(true).build()
            if (Build.VERSION.SDK_INT >= 29)
                startForeground(1001, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            else startForeground(1001, n)

            val code = i.getIntExtra(EXTRA_CODE, 0)
            @Suppress("DEPRECATION")
            val data = i.getParcelableExtra<Intent>(EXTRA_DATA)
            if (data != null) start(code, data)
        }
        return START_NOT_STICKY
    }

    private fun start(code: Int, data: Intent) {
        val wm = getSystemService(WindowManager::class.java)
        val m = DisplayMetrics()
        @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(m)
        w = m.widthPixels; h = m.heightPixels; dpi = m.densityDpi

        val mpm = getSystemService(MediaProjectionManager::class.java)
        projection = mpm.getMediaProjection(code, data)
        reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        vd = projection?.createVirtualDisplay(
            "cap", w, h, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader?.surface, null, handler
        )
        reader?.setOnImageAvailableListener({ r ->
            val now = System.currentTimeMillis()
            if (now - lastT < 33) {
                r.acquireLatestImage()?.close()
                return@setOnImageAvailableListener
            }
            lastT = now
            val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
            try { process(img) } catch (_: Throwable) {} finally { img.close() }
        }, handler)
    }

    private fun process(img: Image) {
        val pl = img.planes[0]
        val buf = pl.buffer
        val ps = pl.pixelStride
        val rs = pl.rowStride
        val pad = rs - ps * w
        val bw = w + pad / ps
        val bmp = Bitmap.createBitmap(bw, h, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(buf)
        val crop = Bitmap.createBitmap(bmp, 0, 0, w, h)
        if (crop !== bmp) bmp.recycle()
        val det = detector?.detect(crop) ?: emptyList()
        crop.recycle()
        EspOverlayService.update(det, w, h)
    }

    override fun onDestroy() {
        try { vd?.release() } catch (_: Throwable) {}
        try { reader?.close() } catch (_: Throwable) {}
        try { projection?.stop() } catch (_: Throwable) {}
        thread?.quitSafely()
        detector?.close()
        super.onDestroy()
    }
}
