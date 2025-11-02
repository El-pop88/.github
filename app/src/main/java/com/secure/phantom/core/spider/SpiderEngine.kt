package com.secure.phantom.core.spider

import com.secure.phantom.core.network.NetworkManager
import com.secure.phantom.core.security.SecurityManager
import com.secure.phantom.core.storage.LocalStorageManager
import com.secure.phantom.data.model.SearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.URL
import kotlin.random.Random

/**
 * محرك Spider المتقدم
 * يوفر زحف ذكي وآمن للمواقع مع تحليل المحتوى
 */
class SpiderEngine(
    private val networkManager: NetworkManager,
    private val securityManager: SecurityManager,
    private val storageManager: LocalStorageManager
) {
    
    companion object {
        private const val DEFAULT_MAX_DEPTH = 3
        private const val DEFAULT_MAX_PAGES = 20
        private const val MIN_DELAY_MS = 1000L
        private const val MAX_DELAY_MS = 3000L
        private const val USER_AGENT_ROTATION_INTERVAL = 5
    }

    /**
     * بدء عملية الزحف
     */
    suspend fun crawl(
        startUrl: String,
        config: SpiderConfig = SpiderConfig()
    ): SpiderResult = withContext(Dispatchers.IO) {
        
        val visited = mutableSetOf<String>()
        val toVisit = mutableListOf(CrawlTask(startUrl, 0, null))
        val results = mutableListOf<CrawledPage>()
        val errors = mutableListOf<CrawlError>()
        var requestCount = 0
        
        val startTime = System.currentTimeMillis()
        
        while (toVisit.isNotEmpty() && visited.size < config.maxPages) {
            val task = toVisit.removeAt(0)
            
            // تخطي الصفحات المزارة أو التي تجاوزت العمق المحدد
            if (task.url in visited || task.depth > config.maxDepth) {
                continue
            }
            
            visited.add(task.url)
            requestCount++
            
            // تدوير User-Agent كل عدة طلبات
            if (requestCount % USER_AGENT_ROTATION_INTERVAL == 0) {
                // سيتم تدوير User-Agent تلقائياً في NetworkManager
            }
            
            // تأخير عشوائي بين الطلبات
            if (requestCount > 1) {
                delay(Random.nextLong(MIN_DELAY_MS, MAX_DELAY_MS))
            }
            
            try {
                // جلب الصفحة
                val response = networkManager.secureGet(
                    url = task.url,
                    useProxy = config.useProxy
                )
                
                when (response) {
                    is NetworkManager.NetworkResponse.Success -> {
                        val page = CrawledPage(
                            url = task.url,
                            content = response.data,
                            depth = task.depth,
                            parentUrl = task.parentUrl,
                            timestamp = System.currentTimeMillis(),
                            statusCode = response.statusCode,
                            contentLength = response.data.length
                        )
                        
                        results.add(page)
                        
                        // تحليل المحتوى
                        if (config.extractLinks && task.depth < config.maxDepth) {
                            val links = extractLinks(response.data, task.url)
                            
                            // تصفية الروابط
                            val filteredLinks = links
                                .filter { it !in visited }
                                .filter { isValidUrl(it) }
                                .filter { matchesPattern(it, config.urlPattern) }
                                .take(config.maxLinksPerPage)
                            
                            // إضافة الروابط للزيارة
                            filteredLinks.forEach { link ->
                                toVisit.add(CrawlTask(link, task.depth + 1, task.url))
                            }
                        }
                        
                        // استخراج البيانات إذا كان مطلوباً
                        if (config.extractData) {
                            val extractedData = extractData(response.data, config)
                            
                            // حفظ النتائج
                            if (extractedData.isNotEmpty()) {
                                extractedData.forEach { data ->
                                    val searchResult = SearchResult(
                                        query = config.searchQuery ?: "",
                                        title = data.title,
                                        url = task.url,
                                        snippet = data.snippet,
                                        source = "spider",
                                        relevanceScore = calculateRelevance(data, config.searchQuery)
                                    )
                                    storageManager.saveSearchResult(searchResult)
                                }
                            }
                        }
                        
                        // استدعاء callback
                        config.onPageCrawled?.invoke(page)
                    }
                    
                    is NetworkManager.NetworkResponse.Error -> {
                        errors.add(
                            CrawlError(
                                url = task.url,
                                error = response.message,
                                depth = task.depth
                            )
                        )
                        
                        config.onError?.invoke(task.url, response.message)
                    }
                    
                    else -> {}
                }
                
            } catch (e: Exception) {
                errors.add(
                    CrawlError(
                        url = task.url,
                        error = e.message ?: "Unknown error",
                        depth = task.depth
                    )
                )
                
                config.onError?.invoke(task.url, e.message ?: "Unknown error")
            }
        }
        
        val duration = System.currentTimeMillis() - startTime
        
        SpiderResult(
            pages = results,
            errors = errors,
            totalVisited = visited.size,
            totalRequests = requestCount,
            duration = duration,
            success = errors.isEmpty()
        )
    }

    /**
     * استخراج الروابط من HTML
     */
    private fun extractLinks(html: String, baseUrl: String): List<String> {
        val links = mutableSetOf<String>()
        
        // استخراج روابط href
        val hrefRegex = """href=["']([^"']+)["']""".toRegex()
        hrefRegex.findAll(html).forEach { match ->
            val link = match.groupValues[1]
            val absoluteUrl = resolveUrl(link, baseUrl)
            if (absoluteUrl != null) {
                links.add(absoluteUrl)
            }
        }
        
        // استخراج روابط src (للصور والسكريبتات)
        val srcRegex = """src=["']([^"']+)["']""".toRegex()
        srcRegex.findAll(html).forEach { match ->
            val link = match.groupValues[1]
            val absoluteUrl = resolveUrl(link, baseUrl)
            if (absoluteUrl != null && link.contains("http")) {
                links.add(absoluteUrl)
            }
        }
        
        return links.toList()
    }

    /**
     * تحويل URL نسبي إلى مطلق
     */
    private fun resolveUrl(link: String, baseUrl: String): String? {
        return try {
            when {
                link.startsWith("http://") || link.startsWith("https://") -> link
                link.startsWith("//") -> "https:$link"
                link.startsWith("/") -> {
                    val url = URL(baseUrl)
                    "${url.protocol}://${url.host}$link"
                }
                link.startsWith("#") || link.startsWith("javascript:") -> null
                else -> {
                    val url = URL(baseUrl)
                    val path = url.path.substringBeforeLast("/")
                    "${url.protocol}://${url.host}$path/$link"
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * التحقق من صحة URL
     */
    private fun isValidUrl(url: String): Boolean {
        return try {
            val urlObj = URL(url)
            urlObj.protocol in listOf("http", "https")
        } catch (e: Exception) {
            false
        }
    }

    /**
     * التحقق من تطابق URL مع النمط
     */
    private fun matchesPattern(url: String, pattern: String?): Boolean {
        if (pattern == null) return true
        
        return try {
            url.contains(pattern, ignoreCase = true) ||
            Regex(pattern).containsMatchIn(url)
        } catch (e: Exception) {
            true
        }
    }

    /**
     * استخراج البيانات من HTML
     */
    private fun extractData(html: String, config: SpiderConfig): List<ExtractedData> {
        val results = mutableListOf<ExtractedData>()
        
        // استخراج العناوين
        val titleRegex = """<title>([^<]+)</title>""".toRegex(RegexOption.IGNORE_CASE)
        val title = titleRegex.find(html)?.groupValues?.get(1)?.trim() ?: ""
        
        // استخراج meta description
        val descRegex = """<meta\s+name=["']description["']\s+content=["']([^"']+)["']""".toRegex(RegexOption.IGNORE_CASE)
        val description = descRegex.find(html)?.groupValues?.get(1)?.trim() ?: ""
        
        // استخراج النصوص من الفقرات
        val paragraphRegex = """<p[^>]*>([^<]+)</p>""".toRegex(RegexOption.IGNORE_CASE)
        val paragraphs = paragraphRegex.findAll(html)
            .map { it.groupValues[1].trim() }
            .filter { it.length > 50 }
            .take(5)
            .toList()
        
        // استخراج العناوين الفرعية
        val headingRegex = """<h[1-6][^>]*>([^<]+)</h[1-6]>""".toRegex(RegexOption.IGNORE_CASE)
        val headings = headingRegex.findAll(html)
            .map { it.groupValues[1].trim() }
            .take(10)
            .toList()
        
        if (title.isNotEmpty() || description.isNotEmpty() || paragraphs.isNotEmpty()) {
            results.add(
                ExtractedData(
                    title = title,
                    snippet = description.ifEmpty { paragraphs.firstOrNull() ?: "" },
                    paragraphs = paragraphs,
                    headings = headings
                )
            )
        }
        
        return results
    }

    /**
     * حساب مدى الصلة
     */
    private fun calculateRelevance(data: ExtractedData, query: String?): Float {
        if (query == null || query.isEmpty()) return 0.5f
        
        val queryLower = query.lowercase()
        var score = 0f
        
        // التحقق من العنوان
        if (data.title.lowercase().contains(queryLower)) {
            score += 0.4f
        }
        
        // التحقق من الوصف
        if (data.snippet.lowercase().contains(queryLower)) {
            score += 0.3f
        }
        
        // التحقق من الفقرات
        val matchingParagraphs = data.paragraphs.count { 
            it.lowercase().contains(queryLower) 
        }
        score += (matchingParagraphs * 0.1f).coerceAtMost(0.3f)
        
        return score.coerceIn(0f, 1f)
    }

    /**
     * تكوين Spider
     */
    data class SpiderConfig(
        val maxDepth: Int = DEFAULT_MAX_DEPTH,
        val maxPages: Int = DEFAULT_MAX_PAGES,
        val maxLinksPerPage: Int = 10,
        val extractLinks: Boolean = true,
        val extractData: Boolean = true,
        val useProxy: Boolean = false,
        val urlPattern: String? = null,
        val searchQuery: String? = null,
        val onPageCrawled: ((CrawledPage) -> Unit)? = null,
        val onError: ((url: String, error: String) -> Unit)? = null
    )

    /**
     * مهمة الزحف
     */
    private data class CrawlTask(
        val url: String,
        val depth: Int,
        val parentUrl: String?
    )

    /**
     * صفحة تم الزحف إليها
     */
    data class CrawledPage(
        val url: String,
        val content: String,
        val depth: Int,
        val parentUrl: String?,
        val timestamp: Long,
        val statusCode: Int,
        val contentLength: Int
    )

    /**
     * خطأ في الزحف
     */
    data class CrawlError(
        val url: String,
        val error: String,
        val depth: Int
    )

    /**
     * نتيجة Spider
     */
    data class SpiderResult(
        val pages: List<CrawledPage>,
        val errors: List<CrawlError>,
        val totalVisited: Int,
        val totalRequests: Int,
        val duration: Long,
        val success: Boolean
    )

    /**
     * بيانات مستخرجة
     */
    data class ExtractedData(
        val title: String,
        val snippet: String,
        val paragraphs: List<String>,
        val headings: List<String>
    )
}
