package com.abyss.ffesp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var pm: MediaProjectionManager
    private lateinit var status: TextView

    private val overlayPerm = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()) {
        if (Settings.canDrawOverlays(this)) {
            startMenu()
            capLauncher.launch(pm.createScreenCaptureIntent())
        }
    }

    private val capLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == RESULT_OK && res.data != null) {
            val i = Intent(this, CaptureService::class.java).apply {
                action = CaptureService.ACTION_START
                putExtra(CaptureService.EXTRA_CODE, res.resultCode)
                putExtra(CaptureService.EXTRA_DATA, res.data)
            }
            ContextCompat.startForegroundService(this, i)
            ContextCompat.startForegroundService(
                this, Intent(this, EspOverlayService::class.java))
            startMenu()
            status.text = "running"
            toast("started")
        } else toast("denied")
    }

    private val notifPerm = registerForActivityResult(
        ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        pm = getSystemService(MediaProjectionManager::class.java)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply { text = "idle" }
        val start = Button(this).apply { text = "START ESP ENGINE" }
        val stop = Button(this).apply { text = "STOP" }
        root.addView(status)
        root.addView(start)
        root.addView(stop)
        setContentView(root)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED) {
            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Settings.canDrawOverlays(this)) startMenu()

        start.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                overlayPerm.launch(Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")))
            } else capLauncher.launch(pm.createScreenCaptureIntent())
        }
        stop.setOnClickListener {
            stopService(Intent(this, CaptureService::class.java))
            stopService(Intent(this, EspOverlayService::class.java))
            stopService(Intent(this, FloatingMenuService::class.java))
            status.text = "stopped"
            toast("stopped")
        }
    }

    private fun startMenu() {
        if (!Settings.canDrawOverlays(this)) return
        ContextCompat.startForegroundService(
            this, Intent(this, FloatingMenuService::class.java))
    }

    private fun toast(s: String) =
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
