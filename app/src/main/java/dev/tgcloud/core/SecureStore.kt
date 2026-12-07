package dev.tgcloud.core

import android.content.Context
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.SecureRandom

class SecureStore(ctx: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        ctx, "secure_prefs",
        MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    var apiId: Int
        get() = prefs.getInt("api_id", 0)
        set(v) { prefs.edit().putInt("api_id", v).apply() }

    var apiHash: String
        get() = prefs.getString("api_hash", "") ?: ""
        set(v) { prefs.edit().putString("api_hash", v).apply() }

    val hasCreds: Boolean get() = apiId > 0 && apiHash.isNotBlank()

    fun saveCreds(id: Int, hash: String) { apiId = id; apiHash = hash }

    fun clearCredentials() {
        prefs.edit().remove("api_id").remove("api_hash").remove("db_key").apply()
    }

    fun dbKey(): ByteArray {
        prefs.getString("db_key", null)?.let { return Base64.decode(it, Base64.NO_WRAP) }
        val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
        prefs.edit().putString("db_key", Base64.encodeToString(key, Base64.NO_WRAP)).apply()
        return key
    }
}
