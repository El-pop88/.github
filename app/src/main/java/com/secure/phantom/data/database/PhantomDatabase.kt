package com.secure.phantom.data.database

import android.content.Context
import androidx.room.*
import androidx.sqlite.db.SupportSQLiteDatabase
import com.secure.phantom.data.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * قاعدة البيانات الرئيسية
 */
@Database(
    entities = [
        CachedData::class,
        ConnectionLog::class,
        FakeProfile::class,
        SearchResult::class,
        GitMirror::class,
        AccessPoint::class,
        KnightPath::class,
        UsageStats::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class PhantomDatabase : RoomDatabase() {
    
    abstract fun cachedDataDao(): CachedDataDao
    abstract fun connectionLogDao(): ConnectionLogDao
    abstract fun fakeProfileDao(): FakeProfileDao
    abstract fun searchResultDao(): SearchResultDao
    abstract fun gitMirrorDao(): GitMirrorDao
    abstract fun accessPointDao(): AccessPointDao
    abstract fun knightPathDao(): KnightPathDao
    abstract fun usageStatsDao(): UsageStatsDao

    companion object {
        @Volatile
        private var INSTANCE: PhantomDatabase? = null

        fun getInstance(context: Context): PhantomDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    PhantomDatabase::class.java,
                    "phantom_database"
                )
                .addCallback(DatabaseCallback(context))
                .fallbackToDestructiveMigration()
                .build()
                
                INSTANCE = instance
                instance
            }
        }
    }

    /**
     * Callback لتهيئة البيانات الأولية
     */
    private class DatabaseCallback(
        private val context: Context
    ) : RoomDatabase.Callback() {
        
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            
            INSTANCE?.let { database ->
                CoroutineScope(Dispatchers.IO).launch {
                    populateDatabase(database)
                }
            }
        }

        /**
         * ملء قاعدة البيانات ببيانات أولية
         */
        private suspend fun populateDatabase(database: PhantomDatabase) {
            // إضافة ملفات تعريف وهمية
            val fakeProfiles = listOf(
                FakeProfile(
                    name = "Profile 1",
                    userAgent = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36",
                    fingerprint = "fp_${System.currentTimeMillis()}_1",
                    cookieSignature = "sig_${System.currentTimeMillis()}_1",
                    country = "US"
                ),
                FakeProfile(
                    name = "Profile 2",
                    userAgent = "Mozilla/5.0 (Linux; Android 12; SM-G998B) AppleWebKit/537.36",
                    fingerprint = "fp_${System.currentTimeMillis()}_2",
                    cookieSignature = "sig_${System.currentTimeMillis()}_2",
                    country = "GB"
                ),
                FakeProfile(
                    name = "Profile 3",
                    userAgent = "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36",
                    fingerprint = "fp_${System.currentTimeMillis()}_3",
                    cookieSignature = "sig_${System.currentTimeMillis()}_3",
                    country = "DE"
                )
            )
            
            fakeProfiles.forEach { profile ->
                database.fakeProfileDao().insert(profile)
            }

            // إضافة نقاط وصول عامة (أمثلة)
            val accessPoints = listOf(
                AccessPoint(
                    name = "Public Proxy 1",
                    host = "proxy.example.com",
                    port = 8080,
                    type = AccessPointType.HTTP,
                    country = "US",
                    speed = 100
                ),
                AccessPoint(
                    name = "Public Proxy 2",
                    host = "proxy2.example.com",
                    port = 3128,
                    type = AccessPointType.HTTPS,
                    country = "GB",
                    speed = 80
                )
            )
            
            accessPoints.forEach { point ->
                database.accessPointDao().insert(point)
            }
        }
    }
}

/**
 * محولات الأنواع
 */
class Converters {
    
    @TypeConverter
    fun fromStringList(value: List<String>): String {
        return value.joinToString(",")
    }

    @TypeConverter
    fun toStringList(value: String): List<String> {
        return if (value.isEmpty()) emptyList() else value.split(",")
    }

    @TypeConverter
    fun fromMirrorStatus(value: MirrorStatus): String {
        return value.name
    }

    @TypeConverter
    fun toMirrorStatus(value: String): MirrorStatus {
        return MirrorStatus.valueOf(value)
    }

    @TypeConverter
    fun fromAccessPointType(value: AccessPointType): String {
        return value.name
    }

    @TypeConverter
    fun toAccessPointType(value: String): AccessPointType {
        return AccessPointType.valueOf(value)
    }
}
