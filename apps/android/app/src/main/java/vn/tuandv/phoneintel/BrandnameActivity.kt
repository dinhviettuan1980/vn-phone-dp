package vn.tuandv.phoneintel

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Same screen as iOS BrandnameSettingsView: mode + checklist + custom names, applied on "Lưu". */
class BrandnameActivity : Activity() {
    private lateinit var settings: Settings
    private var mode = Settings.BrandnameMode.ALL
    private val allowed = mutableSetOf<String>()      // normalized keys
    private val custom = mutableListOf<String>()
    private var query = ""

    private lateinit var footer: TextView
    private lateinit var selectedPart: LinearLayout
    private lateinit var listBox: LinearLayout

    companion object {
        fun summary(s: Settings): String = when (s.brandnameMode) {
            Settings.BrandnameMode.ALL -> "nhận tất cả"
            Settings.BrandnameMode.NONE -> "không nhận"
            Settings.BrandnameMode.SELECTED -> s.allowedBrandnames.size.let {
                if (it == 0) "chỉ đã chọn (chưa chọn cái nào)" else "chỉ nhận $it đã chọn"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = Settings(this)
        mode = settings.brandnameMode
        allowed += settings.allowedBrandnames.map(Brandnames::normalize)
        custom += settings.customBrandnames

        val root = vbox()
        val modes = listOf(
            Settings.BrandnameMode.ALL to "Tất cả",
            Settings.BrandnameMode.SELECTED to "Chỉ những brandname đã chọn",
            Settings.BrandnameMode.NONE to "Không nhận (kể cả OTP)",
        )
        val group = RadioGroup(this)
        modes.forEachIndexed { i, (m, label) ->
            group.addView(RadioButton(this).apply { id = 200 + i; text = label; isChecked = m == mode })
        }
        group.setOnCheckedChangeListener { _, id -> mode = modes[id - 200].first; render() }
        footer = text("", 13f, secondary = true)

        val input = EditText(this).apply { hint = "Thêm brandname, VD: CGV"; isSingleLine = true }
        val addBtn = Button(this).apply {
            text = "Thêm"
            setOnClickListener {
                val name = input.text.toString().trim()
                val key = Brandnames.normalize(name)
                if (key.isNotEmpty()) {
                    if (allNames().none { Brandnames.normalize(it) == key }) custom += name
                    allowed += key
                    input.setText("")
                    render()
                }
            }
        }
        val addRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(input, LinearLayout.LayoutParams(0, -2, 1f))
            addView(addBtn)
        }
        val search = EditText(this).apply {
            hint = "Tìm brandname"
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { query = s.toString(); render() }
            })
        }
        listBox = vbox(0)
        selectedPart = vbox(0).add(addRow, search, listBox)

        val save = Button(this).apply {
            text = "Lưu"
            setOnClickListener {
                settings.brandnameMode = mode
                settings.customBrandnames = custom
                settings.allowedBrandnames = allNames().filter { Brandnames.normalize(it) in allowed }
                Toast.makeText(this@BrandnameActivity, "Đã lưu", Toast.LENGTH_SHORT).show()
                finish()
            }
        }

        root.add(text("Tin brandname", 22f, bold = true), group, footer, selectedPart, save)
        setContentView(ScrollView(this).apply { addView(root) })
        render()
    }

    private fun allNames(): List<String> {
        val seen = mutableSetOf<String>()
        return (Brandnames.presets.flatMap { it.second } + custom).filter { seen.add(Brandnames.normalize(it)) }
    }

    private fun matches(name: String) =
        query.isBlank() || Brandnames.normalize(name).contains(Brandnames.normalize(query))

    private fun checkbox(name: String, deletable: Boolean): CheckBox = CheckBox(this).apply {
        val key = Brandnames.normalize(name)
        text = name
        isChecked = key in allowed
        setOnCheckedChangeListener { _, on -> if (on) allowed += key else allowed -= key }
        if (deletable) setOnLongClickListener {
            AlertDialog.Builder(this@BrandnameActivity)
                .setMessage("Xoá \"$name\" khỏi danh sách?")
                .setPositiveButton("Xoá") { _, _ -> custom -= name; allowed -= key; render() }
                .setNegativeButton("Huỷ", null)
                .show()
            true
        }
    }

    private fun render() {
        footer.text = when (mode) {
            Settings.BrandnameMode.ALL -> "Mọi tin từ brandname (tên chữ, không phải số) đều có thông báo."
            Settings.BrandnameMode.NONE -> "Tin brandname cũng bị ẩn thông báo như số lạ — kể cả OTP ngân hàng."
            Settings.BrandnameMode.SELECTED -> "Chỉ brandname được tick mới có thông báo. Tên phải khớp tên người gửi trong app Tin nhắn (không phân biệt hoa/thường, dấu, dấu cách). Nhấn giữ tên tự thêm để xoá."
        }
        selectedPart.visibility = if (mode == Settings.BrandnameMode.SELECTED) View.VISIBLE else View.GONE
        listBox.removeAllViews()
        val customShown = custom.filter(::matches)
        if (customShown.isNotEmpty()) {
            listBox.addView(text("Tự thêm", 15f, bold = true))
            customShown.forEach { listBox.addView(checkbox(it, deletable = true)) }
        }
        for ((groupName, names) in Brandnames.presets) {
            val shown = names.filter(::matches)
            if (shown.isEmpty()) continue
            listBox.addView(text(groupName, 15f, bold = true).apply { setPadding(0, dp(10), 0, 0) })
            shown.forEach { listBox.addView(checkbox(it, deletable = false)) }
        }
    }
}
