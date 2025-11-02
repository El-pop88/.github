package com.secure.phantom.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * البيانات المخزنة مؤقتاً
 */
@Entity(tableName = "cached_data")
data class CachedData(
    @PrimaryKey
    val key: String,
    val data: ByteArray,
    val iv: ByteArray,
    val encryptionKey: ByteArray,
    val timestamp: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as CachedData

        if (key != other.key) return false
        if (!data.contentEquals(other.data)) return false
        if (!iv.contentEquals(other.iv)) return false
        if (!encryptionKey.contentEquals(other.encryptionKey)) return false
        if (timestamp != other.timestamp) return false

        return true
    }

    override fun hashCode(): Int {
        var result = key.hashCode()
        result = 31 * result + data.contentHashCode()
        result = 31 * result + iv.contentHashCode()
        result = 31 * result + encryptionKey.contentHashCode()
        result = 31 * result + timestamp.hashCode()
        return result
    }
}

/**
 * سجل الاتصالات
 */
@Entity(tableName = "connection_logs")
data class ConnectionLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val url: String,
    val method: String,
    val statusCode: Int,
    val timestamp: Long,
    val duration: Long,
    val success: Boolean,
    val errorMessage: String? = null,
    val usedProxy: Boolean = false,
    val proxyHost: String? = null
)

/**
 * ملف تعريف وهمي
 */
@Entity(tableName = "fake_profiles")
@Parcelize
data class FakeProfile(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val userAgent: String,
    val fingerprint: String,
    val cookieSignature: String,
    val ipAddress: String? = null,
    val country: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) : Parcelable

/**
 * نتيجة بحث
 */
@Entity(tableName = "search_results")
@Parcelize
data class SearchResult(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val query: String,
    val title: String,
    val url: String,
    val snippet: String,
    val source: String,
    val timestamp: Long = System.currentTimeMillis(),
    val relevanceScore: Float = 0f
) : Parcelable

/**
 * مرآة Git
 */
@Entity(tableName = "git_mirrors")
data class GitMirror(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val repositoryUrl: String,
    val localPath: String,
    val lastSync: Long,
    val branch: String = "main",
    val commitHash: String? = null,
    val status: MirrorStatus = MirrorStatus.IDLE
)

enum class MirrorStatus {
    IDLE,
    SYNCING,
    SYNCED,
    ERROR
}

/**
 * نقطة وصول (Proxy/VPN)
 */
@Entity(tableName = "access_points")
@Parcelize
data class AccessPoint(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val host: String,
    val port: Int,
    val type: AccessPointType,
    val username: String? = null,
    val password: String? = null,
    val country: String? = null,
    val speed: Int = 0, // بالميجابت
    val isActive: Boolean = true,
    val lastUsed: Long? = null
) : Parcelable

enum class AccessPointType {
    HTTP,
    HTTPS,
    SOCKS5,
    VPN,
    TOR
}

/**
 * مسار Knight Jump (حصان الشطرنج)
 */
@Entity(tableName = "knight_paths")
data class KnightPath(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val hops: List<String>, // قائمة بعناوين IP أو نقاط الوصول
    val totalHops: Int,
    val estimatedLatency: Long, // بالميلي ثانية
    val createdAt: Long = System.currentTimeMillis(),
    val lastUsed: Long? = null,
    val successRate: Float = 100f
)

/**
 * إحصائيات الاستخدام
 */
@Entity(tableName = "usage_stats")
data class UsageStats(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val date: String, // YYYY-MM-DD
    val totalRequests: Int = 0,
    val successfulRequests: Int = 0,
    val failedRequests: Int = 0,
    val dataDownloaded: Long = 0, // بالبايت
    val dataUploaded: Long = 0,
    val averageLatency: Long = 0,
    val proxiesUsed: Int = 0
)

/**
 * تكوين النظام
 */
@Parcelize
data class SystemConfig(
    val autoCleanEnabled: Boolean = true,
    val cleanIntervalDays: Int = 30,
    val maxCacheSize: Long = 100 * 1024 * 1024, // 100 MB
    val useProxyByDefault: Boolean = false,
    val autoRotateProxies: Boolean = true,
    val knightJumpEnabled: Boolean = true,
    val maxKnightHops: Int = 3,
    val spiderMaxDepth: Int = 2,
    val spiderMaxPages: Int = 10,
    val enableLogging: Boolean = true,
    val autoDeleteLogs: Boolean = true,
    val logRetentionDays: Int = 7
) : Parcelable
