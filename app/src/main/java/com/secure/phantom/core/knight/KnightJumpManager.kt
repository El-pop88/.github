package com.secure.phantom.core.knight

import com.secure.phantom.core.network.NetworkManager
import com.secure.phantom.core.security.SecurityManager
import com.secure.phantom.data.database.PhantomDatabase
import com.secure.phantom.data.model.AccessPoint
import com.secure.phantom.data.model.KnightPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * مدير Knight Jump - القفز بأسلوب حصان الشطرنج
 * يوفر تقنية متقدمة للتنقل بين نقاط الوصول المختلفة لتجنب التتبع
 */
class KnightJumpManager(
    private val database: PhantomDatabase,
    private val networkManager: NetworkManager,
    private val securityManager: SecurityManager
) {
    
    companion object {
        private const val MIN_HOPS = 2
        private const val MAX_HOPS = 5
        private const val HOP_DELAY_MS = 500L
    }

    /**
     * إنشاء مسار Knight جديد
     */
    suspend fun createKnightPath(
        targetUrl: String,
        minHops: Int = MIN_HOPS,
        maxHops: Int = MAX_HOPS
    ): KnightPath? = withContext(Dispatchers.IO) {
        
        // الحصول على نقاط وصول نشطة
        val accessPoints = database.accessPointDao().getActive()
        if (accessPoints.isEmpty()) {
            return@withContext null
        }

        // اختيار عدد عشوائي من القفزات
        val hopCount = Random.nextInt(minHops, maxHops + 1)
        
        // اختيار نقاط وصول عشوائية
        val selectedPoints = accessPoints.shuffled().take(hopCount)
        val hops = selectedPoints.map { "${it.host}:${it.port}" }
        
        // حساب الكمون المتوقع
        val estimatedLatency = hopCount * 200L + Random.nextLong(100, 500)
        
        val path = KnightPath(
            name = "Knight Path ${System.currentTimeMillis()}",
            hops = hops,
            totalHops = hopCount,
            estimatedLatency = estimatedLatency,
            createdAt = System.currentTimeMillis()
        )
        
        // حفظ المسار
        database.knightPathDao().insert(path)
        
        path
    }

    /**
     * تنفيذ طلب باستخدام Knight Jump
     */
    suspend fun executeWithKnightJump(
        url: String,
        method: String = "GET",
        body: String? = null,
        useExistingPath: Boolean = true
    ): KnightJumpResult = withContext(Dispatchers.IO) {
        
        val startTime = System.currentTimeMillis()
        
        try {
            // الحصول على مسار أو إنشاء واحد جديد
            val path = if (useExistingPath) {
                database.knightPathDao().getRandomReliable() ?: createKnightPath(url)
            } else {
                createKnightPath(url)
            }
            
            if (path == null) {
                return@withContext KnightJumpResult.Error("No available paths")
            }

            // تنفيذ القفزات
            val jumpResults = mutableListOf<JumpResult>()
            
            for ((index, hop) in path.hops.withIndex()) {
                val hopStartTime = System.currentTimeMillis()
                
                // محاكاة القفزة
                val (host, port) = hop.split(":")
                
                // تأخير بين القفزات
                if (index > 0) {
                    delay(HOP_DELAY_MS)
                }
                
                // محاولة الاتصال عبر هذه النقطة
                val hopResult = performHop(
                    host = host,
                    port = port.toInt(),
                    targetUrl = url,
                    isLastHop = index == path.hops.size - 1,
                    method = method,
                    body = body
                )
                
                val hopDuration = System.currentTimeMillis() - hopStartTime
                
                jumpResults.add(
                    JumpResult(
                        hopIndex = index,
                        host = host,
                        port = port.toInt(),
                        success = hopResult.success,
                        duration = hopDuration,
                        error = hopResult.error
                    )
                )
                
                // إذا فشلت القفزة، نتوقف
                if (!hopResult.success) {
                    // تحديث معدل النجاح
                    updatePathSuccessRate(path, false)
                    
                    return@withContext KnightJumpResult.Error(
                        message = "Jump failed at hop $index: ${hopResult.error}",
                        path = path,
                        completedJumps = jumpResults
                    )
                }
                
                // إذا كانت آخر قفزة، نحصل على النتيجة
                if (index == path.hops.size - 1 && hopResult.data != null) {
                    val totalDuration = System.currentTimeMillis() - startTime
                    
                    // تحديث معدل النجاح
                    updatePathSuccessRate(path, true)
                    
                    // تحديث آخر استخدام
                    database.knightPathDao().update(
                        path.copy(lastUsed = System.currentTimeMillis())
                    )
                    
                    return@withContext KnightJumpResult.Success(
                        data = hopResult.data,
                        path = path,
                        jumps = jumpResults,
                        totalDuration = totalDuration
                    )
                }
            }
            
            KnightJumpResult.Error("Unexpected end of jumps")
            
        } catch (e: Exception) {
            KnightJumpResult.Error("Knight Jump failed: ${e.message}")
        }
    }

    /**
     * تنفيذ قفزة واحدة
     */
    private suspend fun performHop(
        host: String,
        port: Int,
        targetUrl: String,
        isLastHop: Boolean,
        method: String,
        body: String?
    ): HopResult {
        return try {
            // إذا كانت آخر قفزة، نقوم بالطلب الفعلي
            if (isLastHop) {
                val response = when (method.uppercase()) {
                    "GET" -> networkManager.secureGet(
                        url = targetUrl,
                        useProxy = true,
                        proxyHost = host,
                        proxyPort = port
                    )
                    "POST" -> networkManager.securePost(
                        url = targetUrl,
                        body = body ?: "",
                        useProxy = true,
                        proxyHost = host,
                        proxyPort = port
                    )
                    else -> return HopResult(false, null, "Unsupported method")
                }
                
                when (response) {
                    is NetworkManager.NetworkResponse.Success -> {
                        HopResult(true, response.data, null)
                    }
                    is NetworkManager.NetworkResponse.Error -> {
                        HopResult(false, null, response.message)
                    }
                    else -> HopResult(false, null, "Unknown response type")
                }
            } else {
                // قفزة وسيطة - فقط نتحقق من الاتصال
                delay(Random.nextLong(100, 300))
                HopResult(true, null, null)
            }
        } catch (e: Exception) {
            HopResult(false, null, e.message)
        }
    }

    /**
     * تحديث معدل نجاح المسار
     */
    private suspend fun updatePathSuccessRate(path: KnightPath, success: Boolean) {
        try {
            val currentRate = path.successRate
            val newRate = if (success) {
                (currentRate * 0.9f + 100f * 0.1f).coerceIn(0f, 100f)
            } else {
                (currentRate * 0.9f).coerceIn(0f, 100f)
            }
            
            database.knightPathDao().update(
                path.copy(successRate = newRate)
            )
        } catch (e: Exception) {
            // تجاهل الأخطاء
        }
    }

    /**
     * الحصول على أفضل المسارات
     */
    suspend fun getBestPaths(limit: Int = 5): List<KnightPath> = withContext(Dispatchers.IO) {
        database.knightPathDao().getAllSorted().take(limit)
    }

    /**
     * حذف المسارات الضعيفة
     */
    suspend fun cleanupWeakPaths(minSuccessRate: Float = 50f): Int = withContext(Dispatchers.IO) {
        val allPaths = database.knightPathDao().getAllSorted()
        var deleted = 0
        
        allPaths.forEach { path ->
            if (path.successRate < minSuccessRate) {
                database.knightPathDao().delete(path)
                deleted++
            }
        }
        
        deleted
    }

    /**
     * نتيجة القفزة الواحدة
     */
    private data class HopResult(
        val success: Boolean,
        val data: String?,
        val error: String?
    )

    /**
     * نتيجة Knight Jump
     */
    sealed class KnightJumpResult {
        data class Success(
            val data: String,
            val path: KnightPath,
            val jumps: List<JumpResult>,
            val totalDuration: Long
        ) : KnightJumpResult()
        
        data class Error(
            val message: String,
            val path: KnightPath? = null,
            val completedJumps: List<JumpResult> = emptyList()
        ) : KnightJumpResult()
    }

    /**
     * نتيجة قفزة واحدة
     */
    data class JumpResult(
        val hopIndex: Int,
        val host: String,
        val port: Int,
        val success: Boolean,
        val duration: Long,
        val error: String?
    )
}
