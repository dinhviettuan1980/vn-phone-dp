package vn.tuandv.phoneintel

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.provider.Telephony
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * "Chặn thông báo ứng dụng": only the apps the user ticks may show
 * notifications; every other app's notification is removed as it arrives and
 * written to a log the user can read in the app.
 *
 * Calls and SMS keep their own rules (CallScreener / SMS filter), so the
 * dialer and the SMS app are never blocked here.
 */
object AppFilter {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("phoneintel", Context.MODE_PRIVATE)

    /** Default OFF: turning it on is a deliberate choice on the main screen. */
    fun isEnabled(c: Context) = prefs(c).getBoolean("apps.enabled", false)
    fun setEnabled(c: Context, on: Boolean) {
        if (on) ensureDefaults(c)
        prefs(c).edit().putBoolean("apps.enabled", on).apply()
    }

    fun allowed(c: Context): Set<String> = prefs(c).getStringSet("apps.allowed", emptySet())!!.toSet()
    fun setAllowed(c: Context, pkgs: Set<String>) =
        prefs(c).edit().putStringSet("apps.allowed", pkgs).putBoolean("apps.initialized", true).apply()

    /** First time on: pre-tick the apps the user named (Zalo, Grab, Be) and the clock / calendar. */
    private fun ensureDefaults(c: Context) {
        if (prefs(c).getBoolean("apps.initialized", false)) return
        val picks = launcherApps(c).filter { app ->
            val l = Brandnames.normalize(app.label)
            l in DEFAULT_LABELS || app.pkg in DEFAULT_PACKAGES
        }.map { it.pkg }.toSet()
        setAllowed(c, picks)
    }

    private val DEFAULT_LABELS = setOf("ZALO", "GRAB", "BE", "DONGHO", "CLOCK", "LICH", "CALENDAR") // Brandnames.normalize form
    private val DEFAULT_PACKAGES = setOf(
        "com.zing.zalo", "com.grabtaxi.passenger", "xyz.be.customer",
        "com.google.android.deskclock", "com.sec.android.app.clockpackage", "com.android.deskclock",
    )

    /** Apps the system itself needs to talk to the user through, never blocked. */
    fun alwaysAllowed(c: Context, pkg: String): Boolean {
        if (pkg == c.packageName || pkg == "android" || pkg == "com.android.systemui") return true
        if (pkg == "com.android.server.telecom" || pkg == "com.android.phone") return true
        val dialer = runCatching { c.getSystemService(TelecomManager::class.java).defaultDialerPackage }.getOrNull()
        if (pkg == dialer) return true
        if (pkg == Telephony.Sms.getDefaultSmsPackage(c) || pkg in SMS_APPS) return true
        return false
    }

    /** Things that are not really "messages": progress, media players, alarms, foreground services. */
    fun isExempt(sbn: StatusBarNotification): Boolean {
        val n = sbn.notification
        if (sbn.isOngoing) return true
        if (n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return true
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return true
        return n.category == Notification.CATEGORY_ALARM || n.category == Notification.CATEGORY_TRANSPORT ||
            n.category == Notification.CATEGORY_PROGRESS || n.category == Notification.CATEGORY_NAVIGATION
    }

    fun shouldBlock(c: Context, sbn: StatusBarNotification): Boolean =
        isEnabled(c) && !alwaysAllowed(c, sbn.packageName) && !isExempt(sbn) && sbn.packageName !in allowed(c)

    val SMS_APPS = setOf(
        "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms",
        "com.android.messaging", "com.oneplus.mms", "com.coloros.mms", "com.vivo.message", "com.huawei.message",
    )

    // ------------------------------------------------------------ installed apps

    data class App(val pkg: String, val label: String, val icon: Drawable?)

    /** Apps with a launcher icon (what the user recognises), sorted by name. */
    fun launcherApps(c: Context): List<App> {
        val pm = c.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != c.packageName }
            .map { App(it.packageName, pm.getApplicationLabel(it).toString(), runCatching { pm.getApplicationIcon(it) }.getOrNull()) }
            .sortedBy { Brandnames.normalize(it.label) }
    }

    fun label(c: Context, pkg: String): String = runCatching {
        val pm = c.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    // ------------------------------------------------------------ blocked log

    data class Entry(val time: Long, val pkg: String, val app: String, val title: String, val text: String)

    private const val MAX_LOG = 500
    private fun logFile(c: Context) = File(c.filesDir, "blocked-notifications.json")

    @Synchronized
    fun log(c: Context): List<Entry> = runCatching {
        val arr = JSONArray(logFile(c).readText())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Entry(o.getLong("t"), o.getString("p"), o.getString("a"), o.optString("ti"), o.optString("tx"))
        }
    }.getOrDefault(emptyList())

    @Synchronized
    fun record(c: Context, sbn: StatusBarNotification) {
        val e = sbn.notification.extras
        val title = (e.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE) ?: e.getCharSequence(Notification.EXTRA_TITLE))?.toString().orEmpty()
        val text = (e.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: e.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        val entries = (listOf(Entry(System.currentTimeMillis(), sbn.packageName, label(c, sbn.packageName), title, text.take(300))) + log(c)).take(MAX_LOG)
        val arr = JSONArray()
        entries.forEach {
            arr.put(JSONObject().put("t", it.time).put("p", it.pkg).put("a", it.app).put("ti", it.title).put("tx", it.text))
        }
        logFile(c).writeText(arr.toString())
    }

    @Synchronized
    fun clearLog(c: Context) { logFile(c).delete() }
}
