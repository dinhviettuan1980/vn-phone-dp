package vn.tuandv.phoneintel

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Same switches and defaults as the iOS app (MessageFilterSettings / CallFilterSettings). */
class Settings(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("phoneintel", Context.MODE_PRIVATE)

    enum class BrandnameMode { ALL, SELECTED, NONE }

    /** What to do with a call from a number that is not in Contacts. */
    enum class UnknownCallMode { RING, SILENCE, REJECT }

    /** Hide SMS notifications from senders not in Contacts. Default ON. */
    var filterUnknownSms: Boolean
        get() = prefs.getBoolean("sms.filterUnknown", true)
        set(v) = prefs.edit().putBoolean("sms.filterUnknown", v).apply()

    var brandnameMode: BrandnameMode
        get() = runCatching { BrandnameMode.valueOf(prefs.getString("sms.brandnameMode", null)!!) }
            .getOrDefault(BrandnameMode.ALL)
        set(v) = prefs.edit().putString("sms.brandnameMode", v.name).apply()

    var allowedBrandnames: List<String>
        get() = prefs.getString("sms.allowedBrandnames", "")!!.split('\n').filter { it.isNotBlank() }
        set(v) = prefs.edit().putString("sms.allowedBrandnames", v.joinToString("\n")).apply()

    var customBrandnames: List<String>
        get() = prefs.getString("sms.customBrandnames", "")!!.split('\n').filter { it.isNotBlank() }
        set(v) = prefs.edit().putString("sms.customBrandnames", v.joinToString("\n")).apply()

    /** ON = use the synced list (caller-ID label + blocked numbers); OFF = empty list. Default OFF. */
    var callListEnabled: Boolean
        get() = prefs.getBoolean("call.listEnabled", false)
        set(v) = prefs.edit().putBoolean("call.listEnabled", v).apply()

    /** Default RING: unknown callers ring as normal. */
    var unknownCallMode: UnknownCallMode
        get() = runCatching { UnknownCallMode.valueOf(prefs.getString("call.unknownMode", null)!!) }
            .getOrDefault(UnknownCallMode.RING)
        set(v) = prefs.edit().putString("call.unknownMode", v.name).apply()

    fun isAllowedBrandname(sender: String): Boolean = when (brandnameMode) {
        BrandnameMode.ALL -> true
        BrandnameMode.NONE -> false
        BrandnameMode.SELECTED -> {
            val key = Brandnames.normalize(sender)
            allowedBrandnames.any { Brandnames.normalize(it) == key }
        }
    }

    // Diagnostics: last decision of each filter, shown on the main screen.
    fun recordSms(sender: String, decision: String) = record("diag.sms", sender, decision)
    fun recordCall(sender: String, decision: String) = record("diag.call", sender, decision)
    val lastSms: String? get() = prefs.getString("diag.sms", null)
    val lastCall: String? get() = prefs.getString("diag.call", null)

    private fun record(key: String, sender: String, decision: String) {
        val time = SimpleDateFormat("HH:mm:ss dd/MM", Locale.US).format(Date())
        prefs.edit().putString(key, "$time · ${sender.ifBlank { "(không rõ)" }} → $decision").apply()
    }
}
