package com.example.skyagent.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Local settings repository backed by SharedPreferences with Android Keystore AES-GCM
 * encryption for user-supplied API keys. Nothing leaves the device except requests
 * sent directly to the user's chosen AI endpoint.
 */
class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _configsByPreset = MutableStateFlow(loadAllConfigs())
    val configsByPreset: StateFlow<Map<ProviderPreset, ProviderConfig>> =
        _configsByPreset.asStateFlow()

    private val _activePreset = MutableStateFlow(
        ProviderPreset.fromId(prefs.getString(KEY_ACTIVE_PRESET, ProviderPreset.AI_NO_RESTRICTIONS.id))
    )
    val activePreset: StateFlow<ProviderPreset> = _activePreset.asStateFlow()

    private val _activeConfig = MutableStateFlow(
        _configsByPreset.value[_activePreset.value]
            ?: ProviderConfig(preset = _activePreset.value)
    )
    val activeConfig: StateFlow<ProviderConfig> = _activeConfig.asStateFlow()

    private val _approvalMatrix = MutableStateFlow(loadApprovalMatrix())
    val approvalMatrix: StateFlow<ApprovalMatrix> = _approvalMatrix.asStateFlow()

    private val _protectedPackages = MutableStateFlow(loadProtectedPackages())
    val protectedPackages: StateFlow<List<String>> = _protectedPackages.asStateFlow()

    fun selectPreset(preset: ProviderPreset) {
        prefs.edit().putString(KEY_ACTIVE_PRESET, preset.id).apply()
        _activePreset.value = preset
        _activeConfig.value = _configsByPreset.value[preset] ?: ProviderConfig(preset = preset)
    }

    fun saveProviderConfig(config: ProviderConfig) {
        val cleaned = config.copy(
            baseUrl = config.baseUrl.trim().ifBlank { config.preset.defaultBaseUrl },
            modelName = config.modelName.trim().ifBlank { config.preset.defaultModel },
            apiKey = config.apiKey.trim()
        )
        val encryptedKey = encryptSecret(cleaned.apiKey)
        prefs.edit()
            .putString(KEY_ACTIVE_PRESET, cleaned.preset.id)
            .putString("${cleaned.preset.id}_base_url", cleaned.baseUrl)
            .putString("${cleaned.preset.id}_model", cleaned.modelName)
            .putString("${cleaned.preset.id}_api_key_enc", encryptedKey)
            .apply()

        val updatedMap = _configsByPreset.value.toMutableMap()
        updatedMap[cleaned.preset] = cleaned
        _configsByPreset.value = updatedMap
        _activePreset.value = cleaned.preset
        _activeConfig.value = cleaned
    }

    fun updateApprovalMatrix(matrix: ApprovalMatrix) {
        prefs.edit()
            .putBoolean(KEY_CONFIRM_TAP, matrix.confirmTap)
            .putBoolean(KEY_CONFIRM_TYPE, matrix.confirmType)
            .putBoolean(KEY_CONFIRM_SWIPE, matrix.confirmSwipe)
            .putBoolean(KEY_CONFIRM_NAV, matrix.confirmNavigation)
            .apply()
        _approvalMatrix.value = matrix
    }

    fun addProtectedPackage(packageName: String): Boolean {
        val normalized = packageName.trim().lowercase()
        if (normalized.isBlank() || !normalized.contains('.')) return false
        val current = _protectedPackages.value
        if (current.any { it.equals(normalized, ignoreCase = true) }) return false
        val updated = current + normalized
        saveProtectedPackages(updated)
        return true
    }

    fun removeProtectedPackage(packageName: String) {
        val updated = _protectedPackages.value.filterNot { it.equals(packageName, ignoreCase = true) }
        saveProtectedPackages(updated)
    }

    fun isPackageProtected(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        return _protectedPackages.value.any { blocked ->
            packageName.equals(blocked, ignoreCase = true) ||
                packageName.startsWith("$blocked.", ignoreCase = true)
        }
    }

    private fun saveProtectedPackages(list: List<String>) {
        prefs.edit().putStringSet(KEY_PROTECTED_PACKAGES, list.toSet()).apply()
        _protectedPackages.value = list.sorted()
    }

    private fun loadAllConfigs(): Map<ProviderPreset, ProviderConfig> {
        return ProviderPreset.entries.associateWith { preset ->
            val baseUrl = prefs.getString("${preset.id}_base_url", preset.defaultBaseUrl)
                ?.ifBlank { preset.defaultBaseUrl } ?: preset.defaultBaseUrl
            val model = prefs.getString("${preset.id}_model", preset.defaultModel)
                ?.ifBlank { preset.defaultModel } ?: preset.defaultModel
            val encrypted = prefs.getString("${preset.id}_api_key_enc", "").orEmpty()
            val apiKey = if (encrypted.isNotBlank()) decryptSecret(encrypted) else ""
            ProviderConfig(
                preset = preset,
                baseUrl = baseUrl,
                modelName = model,
                apiKey = apiKey
            )
        }
    }

    private fun loadApprovalMatrix(): ApprovalMatrix = ApprovalMatrix(
        confirmTap = prefs.getBoolean(KEY_CONFIRM_TAP, true),
        confirmType = prefs.getBoolean(KEY_CONFIRM_TYPE, true),
        confirmSwipe = prefs.getBoolean(KEY_CONFIRM_SWIPE, false),
        confirmNavigation = prefs.getBoolean(KEY_CONFIRM_NAV, false)
    )

    private fun loadProtectedPackages(): List<String> {
        val saved = prefs.getStringSet(KEY_PROTECTED_PACKAGES, null)
        return (saved ?: DEFAULT_PROTECTED_PACKAGES).sorted()
    }

    private fun getOrCreateKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    private fun encryptSecret(plain: String): String {
        if (plain.isEmpty()) return ""
        val key = getOrCreateKey() ?: return PLAIN_PREFIX + Base64.encodeToString(
            plain.toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP
        )
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plain.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
            ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            PLAIN_PREFIX + Base64.encodeToString(
                plain.toByteArray(StandardCharsets.UTF_8),
                Base64.NO_WRAP
            )
        }
    }

    private fun decryptSecret(stored: String): String {
        return try {
            when {
                stored.startsWith(ENC_PREFIX) -> {
                    val key = getOrCreateKey() ?: return ""
                    val raw = Base64.decode(stored.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
                    if (raw.size <= GCM_IV_SIZE) return ""
                    val iv = raw.copyOfRange(0, GCM_IV_SIZE)
                    val cipherBytes = raw.copyOfRange(GCM_IV_SIZE, raw.size)
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                    String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
                }
                stored.startsWith(PLAIN_PREFIX) -> {
                    String(
                        Base64.decode(stored.removePrefix(PLAIN_PREFIX), Base64.NO_WRAP),
                        StandardCharsets.UTF_8
                    )
                }
                else -> ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    companion object {
        private const val PREFS_NAME = "skyagent_secure_prefs"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "skyagent_api_key_master"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_SIZE = 12
        private const val GCM_TAG_BITS = 128
        private const val ENC_PREFIX = "enc:"
        private const val PLAIN_PREFIX = "b64:"

        private const val KEY_ACTIVE_PRESET = "active_preset"
        private const val KEY_CONFIRM_TAP = "confirm_tap"
        private const val KEY_CONFIRM_TYPE = "confirm_type"
        private const val KEY_CONFIRM_SWIPE = "confirm_swipe"
        private const val KEY_CONFIRM_NAV = "confirm_nav"
        private const val KEY_PROTECTED_PACKAGES = "protected_packages"

        val DEFAULT_PROTECTED_PACKAGES = setOf(
            "com.android.settings",
            "com.google.android.apps.walletnfcrel",
            "com.paypal.android.p2pmobile"
        )
    }
}
