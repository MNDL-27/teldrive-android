package com.tgdrive.app.auth

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Stores the teldrive JWT securely on-device.
 *
 * The token is minted by the QR login flow ([QrLogin]) and used by
 * [com.tgdrive.app.api.TeldriveClient] on every request.
 */
class TokenStore(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "td_tokens",
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefFileEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun save(token: String) = prefs.edit().putString(KEY, token).apply()

    fun load(): String? = prefs.getString(KEY, null)

    fun clear() = prefs.edit().remove(KEY).apply()

    private companion object {
        const val KEY = "teldrive_jwt"
    }
}
