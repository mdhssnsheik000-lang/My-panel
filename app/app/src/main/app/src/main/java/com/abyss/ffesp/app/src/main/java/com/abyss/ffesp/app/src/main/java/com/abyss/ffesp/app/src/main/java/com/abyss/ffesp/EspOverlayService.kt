package com.abyss.ffesp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager

class EspOverlayService : Service() {
    companion object {
        @Volatile private var inst: EspOverlayService? = null
        fun update(list: List<Detection>, w: Int, h: Int) {
            val s = inst ?: return
            s.view?.post {
                val v = s.view ?: return@post
                val sp = s.getSharedPreferences(Prefs.NAME, MODE_PRIVATE)
                if (!sp.getBoolean(Prefs.ESP, false)) v.setDetections(emptyList(), w, h)
                else v.setDetections(list, w, h)
            }
        }
    }

    private lateinit var wm: WindowManager
    private var view: OverlayView? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        inst = this
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("esp", "esp", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "esp")
            .setContentTitle("FF ESP").setContentText("overlay")
            .setSmallIcon(android.R.drawable.ic_menu_view).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1002, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1002, n)

        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val v = OverlayView(this)
        val type = if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }

        view = v
        wm.addView(v, p)
    }

    override fun onDestroy() {
        inst = null
        try { view?.let { wm.removeView(it) } } catch (_: Throwable) {}
        view = null
        super.onDestroy()
    }
}
