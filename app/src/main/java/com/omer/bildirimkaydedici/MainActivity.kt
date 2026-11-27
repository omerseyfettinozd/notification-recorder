package com.omer.bildirimkaydedici

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputEditText
import com.omer.bildirimkaydedici.adapter.NotificationAdapter
import com.omer.bildirimkaydedici.room.AppDatabase
import com.omer.bildirimkaydedici.room.NotificationEntity
import com.omer.bildirimkaydedici.util.NotificationFilter
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvStats: TextView
    private lateinit var tvEmpty: TextView
    private lateinit var btnPermission: MaterialButton
    private lateinit var btnClearAll: MaterialButton
    private lateinit var btnExport: MaterialButton
    private lateinit var etSearch: TextInputEditText
    private lateinit var chipGroupApps: ChipGroup
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: NotificationAdapter
    private lateinit var database: AppDatabase

    private var allNotifications: List<NotificationEntity> = emptyList()
    private var searchQuery: String = ""
    private var selectedPackage: String? = null
    private var lastChipPackages: List<String> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        tvStats = findViewById(R.id.tvStats)
        tvEmpty = findViewById(R.id.tvEmpty)
        btnPermission = findViewById(R.id.btnPermission)
        btnClearAll = findViewById(R.id.btnClearAll)
        btnExport = findViewById(R.id.btnExport)
        etSearch = findViewById(R.id.etSearch)
        chipGroupApps = findViewById(R.id.chipGroupApps)
        recyclerView = findViewById(R.id.recyclerView)

        adapter = NotificationAdapter(
            onCopyClick = { copyNotification(it) },
            onDeleteClick = { deleteNotification(it) }
        )
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        database = AppDatabase.getDatabase(this)

        btnPermission.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        btnClearAll.setOnClickListener { confirmClearAll() }
        btnExport.setOnClickListener { exportNotifications() }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                searchQuery = s?.toString().orEmpty()
                applyFilter()
            }
        })

        observeNotifications()
    }

    override fun onResume() {
        super.onResume()
        checkPermission()
    }

    private fun checkPermission() {
        val isEnabled = isNotificationServiceEnabled()
        if (isEnabled) {
            tvStatus.text = "Bildirim Okuma İzni Aktif"
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_green))
            btnPermission.isEnabled = false
            btnPermission.text = "İzin Tamam"
        } else {
            tvStatus.text = "Bildirim Okuma İzni Gerekli"
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_red))
            btnPermission.isEnabled = true
            btnPermission.text = "İzin Ver"
        }
    }

    private fun isNotificationServiceEnabled(): Boolean {
        val pkgName = packageName
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        if (!TextUtils.isEmpty(flat)) {
            for (name in flat.split(":")) {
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
            database.notificationDao().getAllNotifications().collectLatest { list ->
                allNotifications = list
                val todayCount = NotificationFilter.countToday(list)
                tvStats.text = "Toplam: ${list.size} · Bugün: $todayCount"
                rebuildAppChips(list)
                applyFilter()
            }
        }
    }

    private fun rebuildAppChips(list: List<NotificationEntity>) {
        val packages = list.map { it.packageName }.distinct()
        if (packages == lastChipPackages && chipGroupApps.childCount > 0) {
            return
        }
        lastChipPackages = packages
        chipGroupApps.setOnCheckedStateChangeListener(null)
        chipGroupApps.removeAllViews()

        val allChip = createFilterChip("Tümü", null)
        allChip.isChecked = selectedPackage == null
        chipGroupApps.addView(allChip)

        for (pkg in packages) {
            val chip = createFilterChip(NotificationFilter.friendlyAppName(pkg), pkg)
            chip.isChecked = selectedPackage == pkg
            chipGroupApps.addView(chip)
        }

        if (selectedPackage != null && selectedPackage !in packages) {
            selectedPackage = null
            allChip.isChecked = true
        }

        chipGroupApps.setOnCheckedStateChangeListener { group, checkedIds ->
            val checkedId = checkedIds.firstOrNull()
            val chip = checkedId?.let { group.findViewById<Chip>(it) }
            selectedPackage = chip?.tag as? String
            applyFilter()
        }
    }

    private fun createFilterChip(label: String, pkg: String?): Chip {
        return Chip(this).apply {
            id = View.generateViewId()
            text = label
            tag = pkg
            isCheckable = true
            isCheckedIconVisible = false
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
            setChipBackgroundColorResource(R.color.bg_surface)
            setChipStrokeColorResource(R.color.stroke_subtle)
            chipStrokeWidth = resources.displayMetrics.density
        }
    }

    private fun applyFilter() {
        val filtered = NotificationFilter.filter(allNotifications, searchQuery, selectedPackage)
        adapter.submitList(filtered)
        tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun copyNotification(item: NotificationEntity) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val content = "${item.title.orEmpty()}: ${item.text.orEmpty()}".trim()
        clipboard.setPrimaryClip(ClipData.newPlainText("Bildirim", content))
        Toast.makeText(this, "Kopyalandı", Toast.LENGTH_SHORT).show()
    }

    private fun deleteNotification(item: NotificationEntity) {
        lifecycleScope.launch {
            database.notificationDao().deleteById(item.id)
        }
    }

    private fun confirmClearAll() {
        if (allNotifications.isEmpty()) {
            Toast.makeText(this, "Silinecek bildirim yok", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Tümünü Temizle")
            .setMessage("Kaydedilen ${allNotifications.size} bildirimin tamamı silinsin mi?")
            .setPositiveButton("Sil") { _, _ ->
                lifecycleScope.launch {
                    database.notificationDao().deleteAll()
                }
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun exportNotifications() {
        val filtered = NotificationFilter.filter(allNotifications, searchQuery, selectedPackage)
        if (filtered.isEmpty()) {
            Toast.makeText(this, "Dışa aktarılacak bildirim yok", Toast.LENGTH_SHORT).show()
            return
        }
        val json = NotificationFilter.exportAsJson(filtered)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Bildirim Kayıtları (${filtered.size})")
            putExtra(Intent.EXTRA_TEXT, json)
        }
        startActivity(Intent.createChooser(shareIntent, "Bildirimleri Dışa Aktar"))
    }
}
