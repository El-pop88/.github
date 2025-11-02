package com.secure.phantom.data.database

import androidx.room.*
import com.secure.phantom.data.model.*

/**
 * DAO للبيانات المخزنة مؤقتاً
 */
@Dao
interface CachedDataDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(data: CachedData)
    
    @Query("SELECT * FROM cached_data WHERE key = :key")
    suspend fun getByKey(key: String): CachedData?
    
    @Query("DELETE FROM cached_data WHERE key = :key")
    suspend fun deleteByKey(key: String)
    
    @Query("DELETE FROM cached_data WHERE timestamp < :timestamp")
    suspend fun deleteOlderThan(timestamp: Long)
    
    @Query("SELECT * FROM cached_data ORDER BY timestamp DESC")
    suspend fun getAll(): List<CachedData>
    
    @Query("DELETE FROM cached_data")
    suspend fun deleteAll()
}

/**
 * DAO لسجلات الاتصال
 */
@Dao
interface ConnectionLogDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ConnectionLog)
    
    @Query("SELECT * FROM connection_logs ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<ConnectionLog>
    
    @Query("SELECT * FROM connection_logs WHERE success = 1 ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getSuccessful(limit: Int): List<ConnectionLog>
    
    @Query("SELECT * FROM connection_logs WHERE success = 0 ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getFailed(limit: Int): List<ConnectionLog>
    
    @Query("DELETE FROM connection_logs WHERE timestamp < :timestamp")
    suspend fun deleteOlderThan(timestamp: Long)
    
    @Query("SELECT COUNT(*) FROM connection_logs WHERE success = 1")
    suspend fun getSuccessCount(): Int
    
    @Query("SELECT COUNT(*) FROM connection_logs WHERE success = 0")
    suspend fun getFailureCount(): Int
    
    @Query("DELETE FROM connection_logs")
    suspend fun deleteAll()
}

/**
 * DAO لملفات التعريف الوهمية
 */
@Dao
interface FakeProfileDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: FakeProfile)
    
    @Query("SELECT * FROM fake_profiles ORDER BY RANDOM() LIMIT 1")
    suspend fun getRandom(): FakeProfile?
    
    @Query("SELECT * FROM fake_profiles")
    suspend fun getAll(): List<FakeProfile>
    
    @Query("SELECT * FROM fake_profiles WHERE id = :id")
    suspend fun getById(id: Long): FakeProfile?
    
    @Delete
    suspend fun delete(profile: FakeProfile)
    
    @Query("DELETE FROM fake_profiles")
    suspend fun deleteAll()
}

/**
 * DAO لنتائج البحث
 */
@Dao
interface SearchResultDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(result: SearchResult)
    
    @Query("SELECT * FROM search_results WHERE query LIKE :query OR title LIKE :query OR snippet LIKE :query ORDER BY relevanceScore DESC, timestamp DESC")
    suspend fun search(query: String): List<SearchResult>
    
    @Query("SELECT * FROM search_results ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<SearchResult>
    
    @Query("DELETE FROM search_results WHERE timestamp < :timestamp")
    suspend fun deleteOlderThan(timestamp: Long)
    
    @Query("SELECT DISTINCT query FROM search_results ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentQueries(limit: Int): List<String>
    
    @Delete
    suspend fun delete(result: SearchResult)
    
    @Query("DELETE FROM search_results")
    suspend fun deleteAll()
}

/**
 * DAO لمرايا Git
 */
@Dao
interface GitMirrorDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(mirror: GitMirror)
    
    @Update
    suspend fun update(mirror: GitMirror)
    
    @Query("SELECT * FROM git_mirrors")
    suspend fun getAll(): List<GitMirror>
    
    @Query("SELECT * FROM git_mirrors WHERE id = :id")
    suspend fun getById(id: Long): GitMirror?
    
    @Query("SELECT * FROM git_mirrors WHERE repositoryUrl = :url")
    suspend fun getByUrl(url: String): GitMirror?
    
    @Delete
    suspend fun delete(mirror: GitMirror)
    
    @Query("DELETE FROM git_mirrors")
    suspend fun deleteAll()
}

/**
 * DAO لنقاط الوصول
 */
@Dao
interface AccessPointDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(point: AccessPoint)
    
    @Update
    suspend fun update(point: AccessPoint)
    
    @Query("SELECT * FROM access_points WHERE isActive = 1")
    suspend fun getActive(): List<AccessPoint>
    
    @Query("SELECT * FROM access_points WHERE isActive = 1 ORDER BY RANDOM() LIMIT 1")
    suspend fun getRandomActive(): AccessPoint?
    
    @Query("SELECT * FROM access_points WHERE type = :type AND isActive = 1")
    suspend fun getByType(type: AccessPointType): List<AccessPoint>
    
    @Query("SELECT * FROM access_points")
    suspend fun getAll(): List<AccessPoint>
    
    @Query("SELECT * FROM access_points WHERE id = :id")
    suspend fun getById(id: Long): AccessPoint?
    
    @Delete
    suspend fun delete(point: AccessPoint)
    
    @Query("DELETE FROM access_points")
    suspend fun deleteAll()
}

/**
 * DAO لمسارات Knight
 */
@Dao
interface KnightPathDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(path: KnightPath)
    
    @Update
    suspend fun update(path: KnightPath)
    
    @Query("SELECT * FROM knight_paths ORDER BY successRate DESC, estimatedLatency ASC")
    suspend fun getAllSorted(): List<KnightPath>
    
    @Query("SELECT * FROM knight_paths WHERE successRate > :minSuccessRate ORDER BY RANDOM() LIMIT 1")
    suspend fun getRandomReliable(minSuccessRate: Float = 80f): KnightPath?
    
    @Query("SELECT * FROM knight_paths WHERE id = :id")
    suspend fun getById(id: Long): KnightPath?
    
    @Delete
    suspend fun delete(path: KnightPath)
    
    @Query("DELETE FROM knight_paths")
    suspend fun deleteAll()
}

/**
 * DAO لإحصائيات الاستخدام
 */
@Dao
interface UsageStatsDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(stats: UsageStats)
    
    @Update
    suspend fun update(stats: UsageStats)
    
    @Query("SELECT * FROM usage_stats WHERE date = :date")
    suspend fun getByDate(date: String): UsageStats?
    
    @Query("SELECT * FROM usage_stats ORDER BY date DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<UsageStats>
    
    @Query("SELECT SUM(totalRequests) FROM usage_stats")
    suspend fun getTotalRequests(): Int?
    
    @Query("SELECT SUM(dataDownloaded) FROM usage_stats")
    suspend fun getTotalDataDownloaded(): Long?
    
    @Query("SELECT SUM(dataUploaded) FROM usage_stats")
    suspend fun getTotalDataUploaded(): Long?
    
    @Query("DELETE FROM usage_stats")
    suspend fun deleteAll()
}
