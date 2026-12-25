package dev.openfold

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class ProfileStore(context: Context) {
    private val prefs = context.getSharedPreferences("openfold", Context.MODE_PRIVATE)
    private val keyAlias = "openfold.profile.password"
    private val keys get() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    fun profiles(): List<Profile> = prefs.getString("profiles", null)?.let(json::decodeFromString) ?: emptyList()
    var active: String?
        get() = prefs.getString("active", null)
        set(value) { prefs.edit().putString("active", value).apply() }
    var theme: String
        get() = prefs.getString("theme", "system") ?: "system"
        set(value) { prefs.edit().putString("theme", value).apply() }
    var accent: Boolean
        get() = prefs.getBoolean("accent", false)
        set(value) { prefs.edit().putBoolean("accent", value).apply() }

    var animateAscii: Boolean
        get() = prefs.getBoolean("animate_ascii", prefs.getBoolean("animate_grain", true))
        set(value) { prefs.edit().putBoolean("animate_ascii", value).apply() }

    fun selection(id: String, kind: String) = prefs.getString("selection/$id/$kind", null)
    fun select(id: String, kind: String, value: String?) {
        prefs.edit().putString("selection/$id/$kind", value).apply()
    }

    private fun cipher() = Cipher.getInstance("AES/GCM/NoPadding")
    private fun associatedData(profile: Profile) = "${profile.id}\n${profile.address}".encodeToByteArray()

    fun password(profile: Profile): String {
        val token = prefs.getString("secret/${profile.id}", null) ?: return ""
        val bytes = Base64.decode(token, Base64.NO_WRAP)
        val secret = keys.getKey(keyAlias, null) as SecretKey
        return cipher().run {
            init(Cipher.DECRYPT_MODE, secret, GCMParameterSpec(128, bytes, 0, 12))
            updateAAD(associatedData(profile))
            doFinal(bytes, 12, bytes.size - 12).decodeToString()
        }
    }

    fun save(all: List<Profile>, profile: Profile, password: String, resetSelection: Boolean) {
        val token = password.takeIf(String::isNotEmpty)?.let {
            val secret = keys.getKey(keyAlias, null) as? SecretKey ?: KeyGenerator
                .getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                .apply {
                    init(KeyGenParameterSpec.Builder(keyAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .build())
                }.generateKey()
            cipher().run {
                init(Cipher.ENCRYPT_MODE, secret)
                updateAAD(associatedData(profile))
                Base64.encodeToString(iv + doFinal(it.encodeToByteArray()), Base64.NO_WRAP)
            }
        }
        check(prefs.edit().putString("profiles", json.encodeToString(all)).putString("active", profile.id)
            .putString("secret/${profile.id}", token).apply {
                if (resetSelection) {
                    remove("selection/${profile.id}/project")
                    remove("selection/${profile.id}/session")
                    remove("selection/${profile.id}/default-folder")
                }
            }.commit())
    }

    fun remove(all: List<Profile>, id: String, active: String?) {
        check(prefs.edit().putString("profiles", json.encodeToString(all)).putString("active", active)
            .remove("secret/$id").remove("selection/$id/project").remove("selection/$id/session").remove("selection/$id/default-folder").commit())
    }
}
