package com.crul.mapmenu

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {
    private lateinit var status: TextView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48,120,48,48) }
        status = TextView(this).apply { textSize = 15f; text = "Mulai dari langkah 1" }
        val btnPerm = Button(this).apply {
            text = "1. Izin Overlay"
            setOnClickListener { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }
        }
        val btnShizuku = Button(this).apply {
            text = "2. Izin Shizuku"
            setOnClickListener { if (!Shizuku.isPreV11()) Shizuku.requestPermission(1001) }
        }
        val btnStart = Button(this).apply {
            text = "3. Jalankan Map Menu"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) { status.text = "Izin overlay belum aktif"; return@setOnClickListener }
                val i = Intent(this@MainActivity, OverlayService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
                status.text = "Jalan. Buka MLBB."
            }
        }
        root.addView(status); root.addView(btnPerm); root.addView(btnShizuku); root.addView(btnStart)
        setContentView(root)
        Shizuku.addRequestPermissionResultListener { _, grant ->
            status.text = if (grant == 0) "Shizuku aktif" else "Shizuku ditolak"
        }
    }
}
