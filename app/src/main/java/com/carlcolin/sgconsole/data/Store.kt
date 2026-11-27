package com.carlcolin.sgconsole.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject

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

    fun savedConnections(): List<SavedConnection> {
        val raw = prefs.getString("saved_connections", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { index ->
                val obj = arr.optJSONObject(index) ?: return@mapNotNull null
                val base = obj.optString("base")
                if (base.isBlank()) return@mapNotNull null
                SavedConnection(
                    base = base,
                    key = obj.optString("key"),
                    name = obj.optString("name").ifBlank { displayName(base) },
                    lastUsed = obj.optLong("lastUsed", 0)
                )
            }
        }.getOrDefault(emptyList()).sortedByDescending { it.lastUsed }
    }

    fun saveConnection(base: String, key: String) {
        if (base.isBlank()) return
        val list = savedConnections().toMutableList()
        list.removeAll { it.base == base }
        list.add(
            0,
            SavedConnection(
                base = base,
                key = key,
                name = displayName(base),
                lastUsed = System.currentTimeMillis()
            )
        )
        persist(list.take(10))
    }

    fun removeConnection(base: String) {
        persist(savedConnections().filterNot { it.base == base })
    }

    private fun persist(list: List<SavedConnection>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject()
                    .put("base", item.base)
                    .put("key", item.key)
                    .put("name", item.name)
                    .put("lastUsed", item.lastUsed)
            )
        }
        prefs.edit().putString("saved_connections", arr.toString()).apply()
    }

    private fun displayName(base: String): String {
        return runCatching {
            val uri = java.net.URI(base)
            val host = uri.host ?: base.removePrefix("http://").removePrefix("https://")
            if (uri.port > 0) "$host:${uri.port}" else host
        }.getOrDefault(base)
    }
}
