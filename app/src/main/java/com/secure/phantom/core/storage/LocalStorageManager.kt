package com.secure.phantom.core.storage

import android.content.Context
import com.secure.phantom.core.security.SecurityManager
import com.secure.phantom.data.database.PhantomDatabase
import com.secure.phantom.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.*

/**
 * مدير التخزين المحلي
 * يدير قاعدة البيانات المحلية والملفات المشفرة
 */
class LocalStorageManager(
    private val context: Context,
    private val securityManager: SecurityManager
) {
    
    private val database: PhantomDatabase by lazy {
        PhantomDatabase.getInstance(context)
    }

    /**
     * حفظ بيانات في الذاكرة المحلية المشفرة
     */
    suspend fun saveData(key: String, data: ByteArray): Boolean = withContext(Dispatchers.IO) {
        try {
            val encrypted = securityManager.encrypt(data)
            val entity = CachedData(
                key = key,
                data = encrypted.data,
                iv = encrypted.iv,
                encryptionKey = encrypted.key,
                timestamp = System.currentTimeMillis()
            )
            database.cachedDataDao().insert(entity)
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * قراءة بيانات من الذاكرة المحلية
     */
    suspend fun getData(key: String): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val entity = database.cachedDataDao().getByKey(key) ?: return@withContext null
            val encryptedData = SecurityManager.EncryptedData(
                data = entity.data,
                iv = entity.iv,
                key = entity.encryptionKey
            )
            securityManager.decrypt(encryptedData)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * حذف بيانات من الذاكرة
     */
    suspend fun deleteData(key: String): Boolean = withContext(Dispatchers.IO) {
        try {
            database.cachedDataDao().deleteByKey(key)
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * حفظ سجل اتصال
     */
    suspend fun saveConnectionLog(log: ConnectionLog): Boolean = withContext(Dispatchers.IO) {
        try {
            database.connectionLogDao().insert(log)
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * الحصول على سجلات الاتصال
     */
    suspend fun getConnectionLogs(limit: Int = 100): List<ConnectionLog> = withContext(Dispatchers.IO) {
        try {
            database.connectionLogDao().getRecent(limit)
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * حفظ ملف تعريف وهمي
     */
    suspend fun saveFakeProfile(profile: FakeProfile): Boolean = withContext(Dispatchers.IO) {
        try {
            database.fakeProfileDao().insert(profile)
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * الحصول على ملف تعريف وهمي عشوائي
     */
    suspend fun getRandomFakeProfile(): FakeProfile? = withContext(Dispatchers.IO) {
        try {
            database.fakeProfileDao().getRandom()
        } catch (e: Exception) {
            null
        }
    }

    /**
     * حفظ نتيجة بحث
     */
    suspend fun saveSearchResult(result: SearchResult): Boolean = withContext(Dispatchers.IO) {
        try {
            database.searchResultDao().insert(result)
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * البحث في النتائج المحفوظة
     */
    suspend fun searchLocal(query: String): List<SearchResult> = withContext(Dispatchers.IO) {
        try {
            database.searchResultDao().search("%$query%")
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * تنظيف البيانات القديمة (أكثر من 30 يوم)
     */
    suspend fun cleanOldData(): Boolean = withContext(Dispatchers.IO) {
        try {
            val thirtyDaysAgo = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000)
            database.cachedDataDao().deleteOlderThan(thirtyDaysAgo)
            database.connectionLogDao().deleteOlderThan(thirtyDaysAgo)
            database.searchResultDao().deleteOlderThan(thirtyDaysAgo)
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * حفظ ملف مشفر
     */
    suspend fun saveEncryptedFile(fileName: String, data: ByteArray): File? = withContext(Dispatchers.IO) {
        try {
            val encrypted = securityManager.encrypt(data)
            val file = File(context.filesDir, "$fileName.enc")
            
            // حفظ البيانات المشفرة مع IV والمفتاح
            file.outputStream().use { output ->
                output.write(encrypted.iv.size)
                output.write(encrypted.iv)
                output.write(encrypted.key.size)
                output.write(encrypted.key)
                output.write(encrypted.data)
            }
            
            file
        } catch (e: Exception) {
            null
        }
    }

    /**
     * قراءة ملف مشفر
     */
    suspend fun readEncryptedFile(fileName: String): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val file = File(context.filesDir, "$fileName.enc")
            if (!file.exists()) return@withContext null
            
            file.inputStream().use { input ->
                val ivSize = input.read()
                val iv = ByteArray(ivSize)
                input.read(iv)
                
                val keySize = input.read()
                val key = ByteArray(keySize)
                input.read(key)
                
                val data = input.readBytes()
                
                val encryptedData = SecurityManager.EncryptedData(data, iv, key)
                securityManager.decrypt(encryptedData)
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * مسح جميع البيانات المحلية
     */
    suspend fun clearAll(): Boolean = withContext(Dispatchers.IO) {
        try {
            database.clearAllTables()
            context.filesDir.listFiles()?.forEach { it.deleteRecursively() }
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * الحصول على حجم البيانات المخزنة
     */
    suspend fun getStorageSize(): Long = withContext(Dispatchers.IO) {
        try {
            var size = 0L
            context.filesDir.walkTopDown().forEach { file ->
                if (file.isFile) size += file.length()
            }
            size
        } catch (e: Exception) {
            0L
        }
    }
}
