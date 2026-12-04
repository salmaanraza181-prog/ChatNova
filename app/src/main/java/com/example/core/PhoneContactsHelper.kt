package com.example.core

import android.content.Context
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class DevicePhoneContact(
    val name: String,
    val rawNumber: String,
    val normalizedE164: String,
    val phoneHash: String
)

object PhoneContactsHelper {
    private const val HMAC_DOMAIN_KEY = "ChatNova_Phone_Directory_Key_v1"

    fun defaultDialCode(context: Context): String {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val iso = (tm?.simCountryIso?.takeIf { it.isNotBlank() }
            ?: tm?.networkCountryIso?.takeIf { it.isNotBlank() }
            ?: Locale.getDefault().country)
            .uppercase(Locale.US)
        return when (iso) {
            "PK" -> "+92"
            "US", "CA" -> "+1"
            "GB" -> "+44"
            "IN" -> "+91"
            "AE" -> "+971"
            "SA" -> "+966"
            "DE" -> "+49"
            "AU" -> "+61"
            else -> "+92"
        }
    }

    fun normalizeToE164(rawPhone: String, defaultCountryDialCode: String = "+92"): String? {
        val trimmed = rawPhone.trim()
        if (trimmed.isEmpty()) return null
        val cleaned = buildString {
            trimmed.forEachIndexed { idx, c ->
                if (c.isDigit() || (idx == 0 && c == '+')) append(c)
            }
        }
        if (cleaned.length < 7) return null
        val normalized = when {
            cleaned.startsWith("+") -> cleaned
            cleaned.startsWith("00") -> "+" + cleaned.drop(2)
            cleaned.startsWith("0") -> defaultCountryDialCode + cleaned.drop(1)
            else -> defaultCountryDialCode + cleaned
        }
        val digitsOnly = normalized.drop(1)
        return if (digitsOnly.length in 7..15 && digitsOnly.all { it.isDigit() }) {
            "+$digitsOnly"
        } else null
    }

    fun computePhoneHash(normalizedE164: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(HMAC_DOMAIN_KEY.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val digest = mac.doFinal(normalizedE164.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun readDeviceContacts(
        context: Context,
        defaultCountryDialCode: String = defaultDialCode(context)
    ): List<DevicePhoneContact> {
        val results = linkedMapOf<String, DevicePhoneContact>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && results.size < 250) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                    val raw = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                    val e164 = normalizeToE164(raw, defaultCountryDialCode) ?: continue
                    val hash = computePhoneHash(e164)
                    if (!results.containsKey(hash)) {
                        results[hash] = DevicePhoneContact(
                            name = name.ifBlank { e164 },
                            rawNumber = raw,
                            normalizedE164 = e164,
                            phoneHash = hash
                        )
                    }
                }
            }
        }
        return results.values.toList()
    }
}
