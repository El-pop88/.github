package com.secure.phantom.core.security

import android.content.Context
import android.os.Build
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.bouncycastle.crypto.engines.AESEngine
import org.bouncycastle.crypto.modes.GCMBlockCipher
import org.bouncycastle.crypto.params.AEADParameters
import org.bouncycastle.crypto.params.KeyParameter
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.*
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * مدير الأمان المتقدم
 * يوفر تشفير متعدد الطبقات وإدارة المفاتيح
 */
class SecurityManager(
    private val context: Context,
    private val masterKey: MasterKey
) {
    
    private val secureRandom = SecureRandom()
    private val encryptedPrefs: android.content.SharedPreferences
    
    companion object {
        private const val PREFS_NAME = "phantom_secure_prefs"
        private const val AES_KEY_SIZE = 256
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_LENGTH = 128
    }

    init {
        // إنشاء SharedPreferences مشفر
        encryptedPrefs = EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    /**
     * تشفير البيانات باستخدام AES-256-GCM
     */
    fun encrypt(data: ByteArray, key: ByteArray? = null): EncryptedData {
        val encryptionKey = key ?: generateAESKey()
        val iv = ByteArray(GCM_IV_LENGTH)
        secureRandom.nextBytes(iv)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val secretKey = SecretKeySpec(encryptionKey, "AES")
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
        
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, gcmSpec)
        val encrypted = cipher.doFinal(data)

        return EncryptedData(
            data = encrypted,
            iv = iv,
            key = encryptionKey
        )
    }

    /**
     * فك تشفير البيانات
     */
    fun decrypt(encryptedData: EncryptedData): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val secretKey = SecretKeySpec(encryptedData.key, "AES")
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH, encryptedData.iv)
        
        cipher.init(Cipher.DECRYPT_MODE, secretKey, gcmSpec)
        return cipher.doFinal(encryptedData.data)
    }

    /**
     * توليد مفتاح AES عشوائي
     */
    fun generateAESKey(): ByteArray {
        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(AES_KEY_SIZE, secureRandom)
        return keyGen.generateKey().encoded
    }

    /**
     * حساب SHA-256 Hash
     */
    fun sha256(data: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(data)
    }

    /**
     * حساب SHA-512 Hash
     */
    fun sha512(data: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-512")
        return digest.digest(data)
    }

    /**
     * توليد معرف فريد للجهاز (Device Fingerprint)
     */
    fun generateDeviceFingerprint(): String {
        val builder = StringBuilder()
        
        // معلومات الجهاز
        builder.append(Build.MANUFACTURER)
        builder.append(Build.MODEL)
        builder.append(Build.DEVICE)
        builder.append(Build.PRODUCT)
        builder.append(Build.HARDWARE)
        builder.append(Build.BRAND)
        
        // Hash النتيجة
        val hash = sha256(builder.toString().toByteArray())
        return Base64.getEncoder().encodeToString(hash)
    }

    /**
     * توليد توقيع وهمي لملفات تعريف الارتباط
     */
    fun generateFakeCookieSignature(): String {
        val timestamp = System.currentTimeMillis()
        val random = UUID.randomUUID().toString()
        val data = "$timestamp-$random-${generateDeviceFingerprint()}"
        
        val hash = sha512(data.toByteArray())
        return Base64.getEncoder().encodeToString(hash).take(64)
    }

    /**
     * توليد User-Agent وهمي
     */
    fun generateFakeUserAgent(): String {
        val androidVersions = listOf("10", "11", "12", "13", "14")
        val chromeVersions = listOf("119", "120", "121", "122")
        val devices = listOf(
            "SM-G991B", "SM-G998B", "Pixel 7", "Pixel 8", 
            "OnePlus 11", "Xiaomi 13", "OPPO Find X6"
        )
        
        val androidVersion = androidVersions.random()
        val chromeVersion = chromeVersions.random()
        val device = devices.random()
        
        return "Mozilla/5.0 (Linux; Android $androidVersion; $device) " +
               "AppleWebKit/537.36 (KHTML, like Gecko) " +
               "Chrome/$chromeVersion.0.0.0 Mobile Safari/537.36"
    }

    /**
     * حفظ قيمة مشفرة
     */
    fun saveSecure(key: String, value: String) {
        encryptedPrefs.edit().putString(key, value).apply()
    }

    /**
     * قراءة قيمة مشفرة
     */
    fun getSecure(key: String, defaultValue: String = ""): String {
        return encryptedPrefs.getString(key, defaultValue) ?: defaultValue
    }

    /**
     * حذف قيمة
     */
    fun removeSecure(key: String) {
        encryptedPrefs.edit().remove(key).apply()
    }

    /**
     * مسح جميع البيانات الحساسة
     */
    fun clearSensitiveData() {
        encryptedPrefs.edit().clear().apply()
        
        // مسح الذاكرة المؤقتة
        System.gc()
    }

    /**
     * فئة البيانات المشفرة
     */
    data class EncryptedData(
        val data: ByteArray,
        val iv: ByteArray,
        val key: ByteArray
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as EncryptedData

            if (!data.contentEquals(other.data)) return false
            if (!iv.contentEquals(other.iv)) return false
            if (!key.contentEquals(other.key)) return false

            return true
        }

        override fun hashCode(): Int {
            var result = data.contentHashCode()
            result = 31 * result + iv.contentHashCode()
            result = 31 * result + key.contentHashCode()
            return result
        }
    }
}
