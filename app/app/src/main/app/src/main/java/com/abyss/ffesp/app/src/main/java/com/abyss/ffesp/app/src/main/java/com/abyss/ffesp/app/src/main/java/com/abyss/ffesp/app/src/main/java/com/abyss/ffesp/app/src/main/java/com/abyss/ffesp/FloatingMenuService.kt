package com.abyss.ffesp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView

class FloatingMenuService : Service() {
    private lateinit var wm: WindowManager
    private var icon: TextView? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("fmenu", "menu", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "fmenu")
            .setContentTitle("FF ESP").setContentText("menu")
            .setSmallIcon(android.R.drawable.ic_menu_view).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(2001, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(2001, n)

        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        addIcon()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun addIcon() {
        val size = dp(56)
        val tv = TextView(this).apply {
            text = "FF"
            setTextColor(0xFF39FF14.toInt())
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xCC0A0A0A.toInt())
                setStroke(dp(2), 0xFF39FF14.toInt())
            }
        }
        val type = if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        val p = WindowManager.LayoutParams(
            size, size, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = dp(16); y = dp(120) }

        var dx0 = 0f; var dy0 = 0f; var sx = 0; var sy = 0; var moved = false
        tv.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dx0 = e.rawX; dy0 = e.rawY; sx = p.x; sy = p.y; moved = false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - dx0
                    val dy = e.rawY - dy0
                    if (kotlin.math.abs(dx) > dp(6) || kotlin.math.abs(dy) > dp(6))
                        moved = true
                    if (moved) {
                        p.x = sx + dx.toInt()
                        p.y = sy + dy.toInt()
                        wm.updateViewLayout(tv, p)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val sp = getSharedPreferences(Prefs.NAME, MODE_PRIVATE)
                        val cur = sp.getBoolean(Prefs.ESP, false)
                        sp.edit().putBoolean(Prefs.ESP, !cur).apply()
                        tv.text = if (!cur) "ON" else "FF"
                    }
                    true
                }
                else -> false
            }
        }
        icon = tv
        wm.addView(tv, p)
    }

    override fun onDestroy() {
        try { icon?.let { wm.removeView(it) } } catch (_: Throwable) {}
        super.onDestroy()
    }
}
