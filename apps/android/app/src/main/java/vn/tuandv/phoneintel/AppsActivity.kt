package vn.tuandv.phoneintel

import android.app.Activity
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread

/** Tick the apps that may show notifications; all others are blocked. Applied on "Lưu". */
class AppsActivity : Activity() {
    private val allowed = mutableSetOf<String>()
    private var apps: List<AppFilter.App> = emptyList()
    private var query = ""
    private lateinit var listBox: LinearLayout
    private lateinit var count: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Ứng dụng được báo"
        allowed += AppFilter.allowed(this)

        count = text("", 13f, secondary = true)
        val search = EditText(this).apply {
            hint = "Tìm ứng dụng"
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { query = s.toString(); render() }
            })
        }
        val save = Button(this).apply {
            text = "Lưu"
            setOnClickListener {
                AppFilter.setAllowed(this@AppsActivity, allowed)
                SmsNotificationFilter.instance?.sweep()
                Toast.makeText(this@AppsActivity, "Đã lưu", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
        listBox = vbox(0).add(text("Đang tải danh sách ứng dụng…", secondary = true))

        val root = vbox().add(
            text("Ứng dụng được báo", 22f, bold = true),
            text("Tick app nào thì app đó được hiện thông báo. App không tick: thông báo bị gỡ ngay khi đến và ghi vào \"Thông báo đã chặn\". " +
                "Gọi điện, tin nhắn SMS, báo thức luôn đi theo luật riêng, không bị chặn ở đây.", 13f, secondary = true),
            count, search, listBox, save,
        )
        setContentView(ScrollView(this).apply { addView(root) })

        thread {
            val loaded = AppFilter.launcherApps(this)
            runOnUiThread { apps = loaded; render() }
        }
    }

    private fun render() {
        count.text = "Đang cho phép ${allowed.count { p -> apps.any { it.pkg == p } }} / ${apps.size} ứng dụng"
        listBox.removeAllViews()
        val key = Brandnames.normalize(query)
        // Allowed apps first, so the short list is visible at a glance.
        val shown = apps.filter { key.isEmpty() || Brandnames.normalize(it.label).contains(key) }
            .sortedBy { if (it.pkg in allowed) 0 else 1 }
        shown.forEach { app ->
            listBox.addView(CheckBox(this).apply {
                text = app.label
                textSize = 16f
                isChecked = app.pkg in allowed
                compoundDrawablePadding = dp(10)
                app.icon?.let { setCompoundDrawablesRelative(null, null, sized(it), null) }
                setPadding(dp(6), dp(6), 0, dp(6))
                setOnCheckedChangeListener { _, on ->
                    if (on) allowed += app.pkg else allowed -= app.pkg
                    count.text = "Đang cho phép ${allowed.count { p -> apps.any { it.pkg == p } }} / ${apps.size} ứng dụng"
                }
            })
        }
    }

    private fun sized(d: Drawable): Drawable = d.mutate().apply { setBounds(0, 0, dp(32), dp(32)) }
}
