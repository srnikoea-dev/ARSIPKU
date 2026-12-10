package com.arsipguru.app

import android.content.Context
import java.security.MessageDigest
import java.util.UUID

/** PIN disimpan sebagai hash (SHA-256 + salt acak), bukan teks asli. */
object PinStore {
    private fun prefs(c: Context) = c.getSharedPreferences("security", Context.MODE_PRIVATE)

    private fun hash(pin: String, salt: String): String =
        MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun has(c: Context): Boolean = prefs(c).contains("hash")

    fun set(c: Context, pin: String) {
        val salt = UUID.randomUUID().toString()
        prefs(c).edit().putString("salt", salt).putString("hash", hash(pin, salt)).apply()
    }

    fun verify(c: Context, pin: String): Boolean {
        val p = prefs(c)
        val salt = p.getString("salt", null) ?: return false
        return p.getString("hash", null) == hash(pin, salt)
    }

    fun clear(c: Context) {
        prefs(c).edit().clear().apply()
    }
}
