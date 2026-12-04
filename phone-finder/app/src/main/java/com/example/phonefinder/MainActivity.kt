package com.example.phonefinder

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(48, 48, 48, 48)
        }

        root.addView(TextView(this).apply {
            text = "التليفون فين 📱"
            textSize = 28f
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "شغّل الاستماع، وبعدها قول \"التليفون فين\" والتليفون هيرن."
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 48)
        })

        fun btn(label: String, onClick: () -> Unit) = Button(this).apply {
            text = label
            setOnClickListener { onClick() }
            root.addView(this)
        }

        btn("تشغيل الاستماع") { startListening() }
        btn("إيقاف الاستماع") {
            startService(Intent(this, ListenService::class.java).setAction(ListenService.ACTION_STOP_ALL))
        }
        btn("إيقاف الرنة") {
            startService(Intent(this, ListenService::class.java).setAction(ListenService.ACTION_STOP_RING))
        }
        btn("إعدادات البطارية (مهم)") {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }

        setContentView(root)
    }

    private fun startListening() {
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = perms.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), 1)
        } else {
            startForegroundService(Intent(this, ListenService::class.java))
        }
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startForegroundService(Intent(this, ListenService::class.java))
        }
    }
}
