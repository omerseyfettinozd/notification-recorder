package com.omer.bildirimkaydedici

import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.omer.bildirimkaydedici.adapter.NotificationAdapter
import com.omer.bildirimkaydedici.room.AppDatabase
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var btnPermission: Button
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: NotificationAdapter
    private lateinit var database: AppDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        btnPermission = findViewById(R.id.btnPermission)
        recyclerView = findViewById(R.id.recyclerView)

        adapter = NotificationAdapter()
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        database = AppDatabase.getDatabase(this)

        btnPermission.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        observeNotifications()
    }

    override fun onResume() {
        super.onResume()
        checkPermission()
    }

    private fun checkPermission() {
        val isEnabled = isNotificationServiceEnabled()
        if (isEnabled) {
            tvStatus.text = "Bildirim Okuma İzni Verildi"
            tvStatus.setTextColor(Color.parseColor("#388E3C")) // Yeşil
            btnPermission.isEnabled = false
            btnPermission.text = "İzin Tamam"
        } else {
            tvStatus.text = "Bildirim Okuma İzni Gerekli"
            tvStatus.setTextColor(Color.parseColor("#D32F2F")) // Kırmızı
            btnPermission.isEnabled = true
            btnPermission.text = "İzin Ver"
        }
    }

    private fun isNotificationServiceEnabled(): Boolean {
        val pkgName = packageName
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        if (!TextUtils.isEmpty(flat)) {
            val names = flat.split(":")
            for (name in names) {
                val cn = ComponentName.unflattenFromString(name)
                if (cn != null && TextUtils.equals(pkgName, cn.packageName)) {
                    return true
                }
            }
        }
        return false
    }

    private fun observeNotifications() {
        lifecycleScope.launch {
            // Sadece WhatsApp bildirimlerini istiyorsak:
            // database.notificationDao().getNotificationsByPackage("com.whatsapp").collectLatest { ... }
            database.notificationDao().getAllNotifications().collectLatest { list ->
                adapter.setNotifications(list)
            }
        }
    }
}
