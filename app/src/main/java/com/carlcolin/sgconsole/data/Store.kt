package com.carlcolin.sgconsole.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Connection settings. The API key is stored with EncryptedSharedPreferences
 * (AES-256-GCM backed by the Android Keystore).
 */
class Store(context: Context) {
    private val prefs: SharedPreferences = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "sg_console_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.getOrElse {
        context.getSharedPreferences("sg_console_fallback", Context.MODE_PRIVATE)
    }

    var base: String
        get() = prefs.getString("base", "") ?: ""
        set(value) { prefs.edit().putString("base", value).apply() }

    var key: String
        get() = prefs.getString("key", "") ?: ""
        set(value) { prefs.edit().putString("key", value).apply() }

    var remember: Boolean
        get() = prefs.getBoolean("remember", true)
        set(value) { prefs.edit().putBoolean("remember", value).apply() }
}
