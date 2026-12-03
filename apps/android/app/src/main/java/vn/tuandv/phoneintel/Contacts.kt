package vn.tuandv.phoneintel

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract

/** "Số lạ" = not in Contacts. Without READ_CONTACTS we treat everyone as known (fail open). */
object Contacts {
    fun canRead(context: Context) =
        context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun hasNumber(context: Context, number: String): Boolean {
        if (!canRead(context)) return true
        if (number.isBlank()) return false
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        return runCatching {
            context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
                ?.use { it.count > 0 } ?: false
        }.getOrDefault(true)
    }

    /** An SMS notification titled "Mẹ" is from a contact, not a brandname called "Mẹ". */
    fun hasName(context: Context, name: String): Boolean {
        if (!canRead(context)) return true
        return runCatching {
            context.contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                arrayOf(ContactsContract.Contacts._ID),
                "${ContactsContract.Contacts.DISPLAY_NAME} = ?", arrayOf(name), null,
            )?.use { it.count > 0 } ?: false
        }.getOrDefault(true)
    }
}
