package com.secure.phantom

import android.app.Application
import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.secure.phantom.core.security.SecurityManager
import com.secure.phantom.core.storage.LocalStorageManager
import com.secure.phantom.core.network.NetworkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.security.Security

/**
 * تطبيق Phantom الرئيسي
 * يدير جميع المكونات الأساسية للنظام
 */
class PhantomApplication : Application() {

    companion object {
        private lateinit var instance: PhantomApplication
        
        fun getInstance(): PhantomApplication = instance
        
        fun getAppContext(): Context = instance.applicationContext
    }

    // Coroutine Scope للتطبيق
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // المديرين الأساسيين
    lateinit var securityManager: SecurityManager
        private set
    
    lateinit var localStorageManager: LocalStorageManager
        private set
    
    lateinit var networkManager: NetworkManager
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        
        // تهيئة BouncyCastle للتشفير المتقدم
        Security.removeProvider("BC")
        Security.addProvider(org.bouncycastle.jce.provider.BouncyCastleProvider())
        
        // تهيئة المكونات الأساسية
        initializeCore()
        
        // تنظيف الذاكرة المؤقتة عند البدء
        clearTemporaryData()
    }

    /**
     * تهيئة المكونات الأساسية للنظام
     */
    private fun initializeCore() {
        // إنشاء MasterKey للتشفير
        val masterKey = MasterKey.Builder(applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        // تهيئة مدير الأمان
        securityManager = SecurityManager(applicationContext, masterKey)
        
        // تهيئة مدير التخزين المحلي
        localStorageManager = LocalStorageManager(applicationContext, securityManager)
        
        // تهيئة مدير الشبكة
        networkManager = NetworkManager(applicationContext, securityManager)
    }

    /**
     * تنظيف البيانات المؤقتة
     */
    private fun clearTemporaryData() {
        try {
            // حذف الملفات المؤقتة
            cacheDir.deleteRecursively()
            externalCacheDir?.deleteRecursively()
            
            // إنشاء ملف .nomedia لإخفاء الملفات من المعرض
            val noMediaFile = java.io.File(filesDir, ".nomedia")
            if (!noMediaFile.exists()) {
                noMediaFile.createNewFile()
            }
        } catch (e: Exception) {
            // تجاهل الأخطاء
        }
    }

    override fun onTerminate() {
        // تنظيف شامل عند إغلاق التطبيق
        clearTemporaryData()
        securityManager.clearSensitiveData()
        super.onTerminate()
    }
}
