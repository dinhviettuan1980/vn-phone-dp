package vn.tuandv.phoneintel

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class Entry(val digits: String, val label: String)

data class Snapshot(val entries: List<Entry>, val blocked: Set<String>, val syncedAt: Long) {
    private val byDigits by lazy { entries.associate { it.digits to it.label } }
    fun label(digits: String): String? = byDigits[digits]
}

/** Same data as the iOS app: GET /api/v1/export/call-directory, cached in a local file. */
object Directory {
    private const val EXPORT_URL = "https://vn-phone.tuandv.id.vn/api/v1/export/call-directory"
    @Volatile private var cached: Snapshot? = null

    private fun file(context: Context) = File(context.filesDir, "directory-snapshot.json")

    fun load(context: Context): Snapshot? {
        cached?.let { return it }
        val f = file(context)
        if (!f.exists()) return null
        return runCatching { parse(JSONObject(f.readText()), f.lastModified()) }.getOrNull()?.also { cached = it }
    }

    /** Blocking network call -- run off the main thread. Returns entry count. */
    fun sync(context: Context): Int {
        val conn = URL(EXPORT_URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        try {
            if (conn.responseCode !in 200..299) error("Máy chủ trả lỗi ${conn.responseCode}")
            val body = conn.inputStream.bufferedReader().readText()
            val snapshot = parse(JSONObject(body), System.currentTimeMillis())
            file(context).writeText(body)
            cached = snapshot
            return snapshot.entries.size
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(json: JSONObject, syncedAt: Long): Snapshot {
        val arr = json.optJSONArray("entries") ?: JSONArray()
        val entries = (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Entry(o.getString("phoneDigits"), o.getString("label"))
        }
        val b = json.optJSONArray("blocked_digits") ?: JSONArray()
        val blocked = (0 until b.length()).map { b.getString(it) }.toSet()
        return Snapshot(entries, blocked, syncedAt)
    }
}
