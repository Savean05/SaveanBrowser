@file:Suppress("DEPRECATION")

package com.example.saveanbrowser

import android.content.Context
import android.content.SharedPreferences
import android.webkit.JavascriptInterface
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONObject

@Suppress("DEPRECATION")
class PasswordManagerBridge(context: Context, private val activeUrlProvider: () -> String) {

    private var secureStorage: SharedPreferences? = null

    init {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            secureStorage = EncryptedSharedPreferences.create(
                context,
                "savean_secure_vault",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            android.util.Log.e("Security", "Device does not support EncryptedSharedPreferences", e)
        }
    }

    private fun getDomain(url: String): String {
        return try {
            java.net.URL(url).host
        } catch (_: Exception) {
            url
        }
    }

    @Suppress("unused")
    @JavascriptInterface
    fun saveCredentials(user: String, pass: String) {
        saveCredentials(activeUrlProvider(), user, pass)
    }

    fun saveCredentials(url: String, user: String, pass: String) {
        try {
            val domainKey = getDomain(url)
            val payload = JSONObject().apply {
                put("user", user)
                put("pass", pass)
            }
            secureStorage?.edit { putString(domainKey, payload.toString()) }
        } catch (_: Exception) {
        }
    }

    @Suppress("unused")
    @JavascriptInterface
    fun getCredentials(): String {
        val domainKey = getDomain(activeUrlProvider())
        return secureStorage?.getString(domainKey, "null") ?: "null"
    }

    @Suppress("unused")
    @JavascriptInterface
    fun getAllCredentialsJson(): String {
        val all = secureStorage?.all ?: return "{}"
        return JSONObject(all).toString()
    }

    fun getAllCredentials(): Map<String, *> {
        return secureStorage?.all ?: emptyMap<String, Any>()
    }

    fun deleteCredentials(url: String) {
        secureStorage?.edit { remove(url) }
    }
}