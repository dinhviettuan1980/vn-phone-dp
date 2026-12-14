package vn.tuandv.phoneintel

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var settings: Settings
    private lateinit var syncStatus: TextView
    private lateinit var syncButton: Button
    private lateinit var listButton: Button
    private lateinit var brandButton: Button
    private lateinit var smsAccess: TextView
    private lateinit var smsAccessButton: Button
    private lateinit var smsLast: TextView
    private lateinit var roleStatus: TextView
    private lateinit var roleButton: Button
    private lateinit var callLast: TextView
    private lateinit var contactsWarning: TextView
    private lateinit var appsButton: Button
    private lateinit var appsLogButton: Button
    private lateinit var appsAccess: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = Settings(this)
        actionBar?.hide()

        val root = vbox()
        root.add(
            text("Tra Số VN", 28f, bold = true),
            text("Hiện tên tổ chức khi số đã biết gọi đến, lờ tin nhắn và cuộc gọi từ số lạ.", secondary = true),
        )
        contactsWarning = text("⚠️ Chưa cấp quyền Danh bạ — app không phân biệt được số lạ, nên chưa lọc gì cả.").apply {
            setTextColor(0xFFD32F2F.toInt())
            setOnClickListener { requestRuntimePermissions() }
        }
        root.addView(contactsWarning)

        // --- Trang web tra cứu ---
        root.addView(card().add(
            text("Tra cứu số", 17f, bold = true),
            text("Tra một số bất kỳ, báo cáo số lừa đảo, xem danh sách — mở trang vn-phone.tuandv.id.vn ngay trong app.", secondary = true),
            Button(this).apply {
                text = "🔎 Mở trang tra cứu"
                setOnClickListener { startActivity(Intent(this@MainActivity, WebActivity::class.java)) }
            },
        ))

        // --- Sync ---
        syncStatus = text("", secondary = true)
        syncButton = Button(this).apply { text = "Đồng bộ dữ liệu ngay"; setOnClickListener { sync() } }
        listButton = Button(this).apply {
            text = "Xem danh sách số đã nạp"
            setOnClickListener { startActivity(Intent(this@MainActivity, DirectoryListActivity::class.java)) }
        }
        root.addView(card().add(text("Dữ liệu", 17f, bold = true), syncStatus, syncButton, listButton))

        // --- Unknown senders: SMS ---
        val smsSwitch = Switch(this).apply {
            text = "Lờ tin nhắn từ số lạ"
            textSize = 15f
            isChecked = settings.filterUnknownSms
            setOnCheckedChangeListener { _, on -> settings.filterUnknownSms = on; brandButton.isEnabled = on }
        }
        brandButton = Button(this).apply {
            isEnabled = settings.filterUnknownSms
            setOnClickListener { startActivity(Intent(this@MainActivity, BrandnameActivity::class.java)) }
        }
        smsAccess = text("")
        smsAccessButton = Button(this).apply {
            text = "Cấp quyền đọc thông báo"
            setOnClickListener { startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }
        smsLast = text("", 12f, secondary = true).apply { typeface = android.graphics.Typeface.MONOSPACE }

        // --- Unknown senders: calls ---
        val listSwitch = Switch(this).apply {
            text = "Nhận diện / chặn cuộc gọi theo danh sách"
            textSize = 15f
            isChecked = settings.callListEnabled
            setOnCheckedChangeListener { _, on -> settings.callListEnabled = on }
        }
        val modes = listOf(
            Settings.UnknownCallMode.RING to "Đổ chuông bình thường",
            Settings.UnknownCallMode.SILENCE to "Im lặng (vẫn hiện màn hình gọi)",
            Settings.UnknownCallMode.REJECT to "Chặn hẳn (không hiện gì, vẫn có trong nhật ký)",
        )
        val modeGroup = RadioGroup(this)
        modes.forEachIndexed { i, (mode, label) ->
            modeGroup.addView(RadioButton(this).apply {
                id = 100 + i
                text = label
                isChecked = settings.unknownCallMode == mode
            })
        }
        modeGroup.setOnCheckedChangeListener { _, id -> settings.unknownCallMode = modes[id - 100].first }
        roleStatus = text("")
        roleButton = Button(this).apply { text = "Đặt Tra Số VN làm app chặn cuộc gọi"; setOnClickListener { requestScreeningRole() } }
        callLast = text("", 12f, secondary = true).apply { typeface = android.graphics.Typeface.MONOSPACE }

        root.addView(card().add(
            text("Số lạ (không có trong Danh bạ)", 17f, bold = true),
            text("Tin nhắn", 15f, bold = true),
            smsSwitch,
            text("Ẩn thông báo và đánh dấu đã đọc. Tin vẫn nằm trong app Tin nhắn — Android không cho app khác dời hay xoá tin.", 13f, secondary = true),
            brandButton, smsAccess, smsAccessButton, smsLast,
            text("Cuộc gọi", 15f, bold = true).apply { setPadding(0, dp(14), 0, 0) },
            listSwitch,
            text("Bật: số ngân hàng… trong danh sách hiện tên khi gọi đến, số lừa đảo bị chặn. Tắt: danh sách rỗng.", 13f, secondary = true),
            text("Cuộc gọi từ số lạ:", 15f).apply { setPadding(0, dp(8), 0, 0) },
            modeGroup, roleStatus, roleButton, callLast,
        ))

        // --- Other apps' notifications ---
        val appsSwitch = Switch(this).apply {
            text = "Chỉ cho app đã chọn hiện thông báo"
            textSize = 15f
            isChecked = AppFilter.isEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, on ->
                AppFilter.setEnabled(this@MainActivity, on)
                if (on) SmsNotificationFilter.instance?.sweep()
                refresh()
            }
        }
        appsButton = Button(this).apply {
            setOnClickListener { startActivity(Intent(this@MainActivity, AppsActivity::class.java)) }
        }
        appsLogButton = Button(this).apply {
            setOnClickListener { startActivity(Intent(this@MainActivity, BlockedLogActivity::class.java)) }
        }
        appsAccess = text("")
        root.addView(card().add(
            text("Thông báo ứng dụng", 17f, bold = true),
            appsSwitch,
            text("Bật: chỉ các app bạn tick (VD Zalo, Grab, Be) được hiện thông báo, app khác bị gỡ ngay và ghi lại để xem sau. " +
                "Gọi điện, SMS và báo thức không bị ảnh hưởng.", 13f, secondary = true),
            appsAccess, appsButton, appsLogButton,
        ))

        setContentView(ScrollView(this).apply { addView(root) })
        requestRuntimePermissions()
        if (Directory.load(this) == null) sync()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val snap = Directory.load(this)
        syncStatus.text = if (snap == null) "Chưa đồng bộ lần nào" else
            "Lần đồng bộ gần nhất: ${SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.US).format(Date(snap.syncedAt))}\nSố điện thoại đã nạp: ${snap.entries.size}"
        listButton.isEnabled = snap != null
        brandButton.text = "Tin brandname: " + BrandnameActivity.summary(settings)

        contactsWarning.visibility = if (Contacts.canRead(this)) android.view.View.GONE else android.view.View.VISIBLE

        val listenerOn = getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(ComponentName(this, SmsNotificationFilter::class.java))
        smsAccess.text = if (listenerOn) "✅ Đã có quyền đọc thông báo" else "⚠️ Chưa có quyền đọc thông báo — lọc tin nhắn chưa chạy"
        smsAccessButton.visibility = if (listenerOn) android.view.View.GONE else android.view.View.VISIBLE
        smsLast.text = "Lần lọc tin gần nhất: ${settings.lastSms ?: "chưa có"}"

        val appsOn = AppFilter.isEnabled(this)
        appsButton.isEnabled = appsOn
        appsButton.text = "Chọn app được báo (${AppFilter.allowed(this).size} app)"
        appsLogButton.text = "Thông báo đã chặn (${AppFilter.log(this).size})"
        appsAccess.text = if (!appsOn) "" else if (listenerOn) "✅ Đang chặn thông báo app khác" else "⚠️ Cần cấp quyền đọc thông báo (nút ở phần Tin nhắn) thì mới chặn được"
        appsAccess.visibility = if (appsOn) android.view.View.VISIBLE else android.view.View.GONE

        val roleOn = getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        roleStatus.text = if (roleOn) "✅ Đang là app chặn cuộc gọi" else "⚠️ Chưa là app chặn cuộc gọi — phần cuộc gọi chưa chạy"
        roleButton.visibility = if (roleOn) android.view.View.GONE else android.view.View.VISIBLE
        callLast.text = "Cuộc gọi lạ gần nhất: ${settings.lastCall ?: "chưa có"}"
    }

    private fun sync() {
        syncButton.isEnabled = false
        syncButton.text = "Đang đồng bộ…"
        thread {
            val result = runCatching { Directory.sync(this) }
            runOnUiThread {
                syncButton.isEnabled = true
                syncButton.text = "Đồng bộ dữ liệu ngay"
                result.exceptionOrNull()?.let {
                    syncStatus.text = "Đồng bộ lỗi: ${it.message}"
                } ?: refresh()
            }
        }
    }

    private fun requestScreeningRole() {
        val rm = getSystemService(RoleManager::class.java)
        if (rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), 2)
        }
    }

    private fun requestRuntimePermissions() {
        val wanted = buildList {
            add(Manifest.permission.READ_CONTACTS)
            if (android.os.Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.filter { checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
        if (wanted.isNotEmpty()) requestPermissions(wanted.toTypedArray(), 1)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }
}
