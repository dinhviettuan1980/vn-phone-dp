package vn.tuandv.phoneintel

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Toast

/** Browse the synced caller-ID list (local copy, works offline). Long-press copies the number. */
class DirectoryListActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val all = Directory.load(this)?.entries.orEmpty().sortedBy { it.label.lowercase() }
        val adapter = ArrayAdapter<String>(this, android.R.layout.simple_list_item_1)
        var shown = all

        fun apply(q: String) {
            val digits = q.filter { it.isDigit() }
            shown = all.filter {
                q.isBlank() || it.label.contains(q, ignoreCase = true) ||
                    (digits.isNotEmpty() && (it.digits.contains(digits) || Phones.display(it.digits).contains(digits)))
            }
            adapter.clear()
            adapter.addAll(shown.map { "${Phones.display(it.digits)}\n${it.label}" })
            title = "Danh sách (${shown.size})"
        }

        val search = EditText(this).apply {
            hint = "Tìm theo số hoặc tên"
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) = apply(s.toString())
            })
        }
        val list = ListView(this).apply {
            this.adapter = adapter
            setOnItemLongClickListener { _, _, pos, _ ->
                val number = Phones.display(shown[pos].digits)
                getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("số", number))
                Toast.makeText(this@DirectoryListActivity, "Đã sao chép $number", Toast.LENGTH_SHORT).show()
                true
            }
        }
        setContentView(vbox(8).apply {
            addView(search)
            addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        })
        apply("")
    }
}
