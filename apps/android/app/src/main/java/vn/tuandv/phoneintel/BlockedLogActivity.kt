package vn.tuandv.phoneintel

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What the app filter removed, newest first; tap an app's row to allow that app from now on. */
class BlockedLogActivity : Activity() {
    private lateinit var listBox: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Thông báo đã chặn"
        listBox = vbox(0)
        val clear = Button(this).apply {
            text = "Xoá nhật ký"
            setOnClickListener { AppFilter.clearLog(this@BlockedLogActivity); render() }
        }
        val root = vbox().add(
            text("Thông báo đã chặn", 22f, bold = true),
            text("500 thông báo gần nhất. Chạm vào một dòng để cho phép app đó từ giờ.", 13f, secondary = true),
            clear, listBox,
        )
        setContentView(ScrollView(this).apply { addView(root) })
        render()
    }

    private fun render() {
        listBox.removeAllViews()
        val entries = AppFilter.log(this)
        if (entries.isEmpty()) {
            listBox.addView(text("Chưa chặn thông báo nào.", secondary = true))
            return
        }
        val fmt = SimpleDateFormat("HH:mm dd/MM", Locale.US)
        val allowed = AppFilter.allowed(this)
        entries.forEach { e ->
            val row = card().add(
                text("${e.app} · ${fmt.format(Date(e.time))}", 13f, bold = true, secondary = true),
                text(e.title.ifBlank { "(không tiêu đề)" }, 15f, bold = true),
            )
            if (e.text.isNotBlank()) row.addView(text(e.text, 14f))
            if (e.pkg in allowed) row.addView(text("✅ Đã cho phép", 12f, secondary = true))
            row.setOnClickListener {
                if (e.pkg in AppFilter.allowed(this)) return@setOnClickListener
                AlertDialog.Builder(this)
                    .setMessage("Cho phép ${e.app} hiện thông báo từ giờ?")
                    .setPositiveButton("Cho phép") { _, _ ->
                        AppFilter.setAllowed(this, AppFilter.allowed(this) + e.pkg)
                        render()
                    }
                    .setNegativeButton("Huỷ", null)
                    .show()
            }
            listBox.addView(row)
        }
    }
}
