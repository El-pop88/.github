package com.secure.phantom.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.secure.phantom.core.security.SecurityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.logging.HttpLoggingInterceptor
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * مدير الشبكة المتقدم
 * يوفر اتصال آمن ومخفي مع تقنيات Knight Jump و Spider
 */
class NetworkManager(
    private val context: Context,
    private val securityManager: SecurityManager
) {
    
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    
    companion object {
        private const val CONNECT_TIMEOUT = 30L
        private const val READ_TIMEOUT = 30L
        private const val WRITE_TIMEOUT = 30L
        private const val MAX_RETRIES = 3
        private const val RETRY_DELAY = 2000L
    }

    /**
     * إنشاء OkHttpClient مع إعدادات أمان متقدمة
     */
    private fun createSecureClient(
        useProxy: Boolean = false,
        proxyHost: String? = null,
        proxyPort: Int? = null
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)

        // إضافة Proxy إذا لزم الأمر (Knight Jump)
        if (useProxy && proxyHost != null && proxyPort != null) {
            val proxy = Proxy(Proxy.Type.HTTP, InetSocketAddress(proxyHost, proxyPort))
            builder.proxy(proxy)
        }

        // إضافة Interceptor لتزييف الهوية
        builder.addInterceptor { chain ->
            val original = chain.request()
            val request = original.newBuilder()
                .header("User-Agent", securityManager.generateFakeUserAgent())
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9,ar;q=0.8")
                .header("Accept-Encoding", "gzip, deflate, br")
                .header("DNT", "1")
                .header("Connection", "keep-alive")
                .header("Upgrade-Insecure-Requests", "1")
                .header("Sec-Fetch-Dest", "document")
                .header("Sec-Fetch-Mode", "navigate")
                .header("Sec-Fetch-Site", "none")
                .header("Cache-Control", "max-age=0")
                .header("X-Phantom-Signature", securityManager.generateFakeCookieSignature())
                .method(original.method, original.body)
                .build()
            
            chain.proceed(request)
        }

        // إضافة Interceptor لمسح الآثار
        builder.addInterceptor { chain ->
            val response = chain.proceed(chain.request())
            
            // مسح الكوكيز الحساسة
            val headers = response.headers
            val newHeaders = Headers.Builder()
            
            headers.names().forEach { name ->
                if (!name.equals("Set-Cookie", ignoreCase = true)) {
                    headers.values(name).forEach { value ->
                        newHeaders.add(name, value)
                    }
                }
            }
            
            response.newBuilder()
                .headers(newHeaders.build())
                .build()
        }

        // Logging في وضع التطوير فقط
        if (android.os.Build.VERSION.SDK_INT < 30) { // للتطوير
            val logging = HttpLoggingInterceptor()
            logging.level = HttpLoggingInterceptor.Level.NONE
            builder.addInterceptor(logging)
        }

        return builder.build()
    }

    /**
     * فحص الاتصال بالإنترنت
     */
    fun isNetworkAvailable(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
               capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    /**
     * طلب GET آمن مع إعادة المحاولة
     */
    suspend fun secureGet(
        url: String,
        headers: Map<String, String> = emptyMap(),
        useProxy: Boolean = false,
        proxyHost: String? = null,
        proxyPort: Int? = null
    ): NetworkResponse = withContext(Dispatchers.IO) {
        
        if (!isNetworkAvailable()) {
            return@withContext NetworkResponse.Error("No network connection")
        }

        var lastException: Exception? = null
        
        repeat(MAX_RETRIES) { attempt ->
            try {
                val client = createSecureClient(useProxy, proxyHost, proxyPort)
                val requestBuilder = Request.Builder().url(url)
                
                headers.forEach { (key, value) ->
                    requestBuilder.addHeader(key, value)
                }
                
                val request = requestBuilder.build()
                val response = client.newCall(request).execute()
                
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: ""
                    return@withContext NetworkResponse.Success(
                        data = body,
                        statusCode = response.code,
                        headers = response.headers.toMap()
                    )
                } else {
                    lastException = IOException("HTTP ${response.code}: ${response.message}")
                }
                
                response.close()
                
            } catch (e: Exception) {
                lastException = e
                if (attempt < MAX_RETRIES - 1) {
                    delay(RETRY_DELAY * (attempt + 1))
                }
            }
        }
        
        NetworkResponse.Error(lastException?.message ?: "Unknown error")
    }

    /**
     * طلب POST آمن
     */
    suspend fun securePost(
        url: String,
        body: String,
        contentType: String = "application/json",
        headers: Map<String, String> = emptyMap(),
        useProxy: Boolean = false,
        proxyHost: String? = null,
        proxyPort: Int? = null
    ): NetworkResponse = withContext(Dispatchers.IO) {
        
        if (!isNetworkAvailable()) {
            return@withContext NetworkResponse.Error("No network connection")
        }

        var lastException: Exception? = null
        
        repeat(MAX_RETRIES) { attempt ->
            try {
                val client = createSecureClient(useProxy, proxyHost, proxyPort)
                val requestBody = RequestBody.create(
                    MediaType.parse(contentType),
                    body
                )
                
                val requestBuilder = Request.Builder()
                    .url(url)
                    .post(requestBody)
                
                headers.forEach { (key, value) ->
                    requestBuilder.addHeader(key, value)
                }
                
                val request = requestBuilder.build()
                val response = client.newCall(request).execute()
                
                if (response.isSuccessful) {
                    val responseBody = response.body?.string() ?: ""
                    return@withContext NetworkResponse.Success(
                        data = responseBody,
                        statusCode = response.code,
                        headers = response.headers.toMap()
                    )
                } else {
                    lastException = IOException("HTTP ${response.code}: ${response.message}")
                }
                
                response.close()
                
            } catch (e: Exception) {
                lastException = e
                if (attempt < MAX_RETRIES - 1) {
                    delay(RETRY_DELAY * (attempt + 1))
                }
            }
        }
        
        NetworkResponse.Error(lastException?.message ?: "Unknown error")
    }

    /**
     * تنزيل ملف بشكل آمن
     */
    suspend fun secureDownload(
        url: String,
        headers: Map<String, String> = emptyMap()
    ): NetworkResponse = withContext(Dispatchers.IO) {
        
        if (!isNetworkAvailable()) {
            return@withContext NetworkResponse.Error("No network connection")
        }

        try {
            val client = createSecureClient()
            val requestBuilder = Request.Builder().url(url)
            
            headers.forEach { (key, value) ->
                requestBuilder.addHeader(key, value)
            }
            
            val request = requestBuilder.build()
            val response = client.newCall(request).execute()
            
            if (response.isSuccessful) {
                val bytes = response.body?.bytes() ?: ByteArray(0)
                return@withContext NetworkResponse.SuccessBytes(
                    data = bytes,
                    statusCode = response.code,
                    headers = response.headers.toMap()
                )
            } else {
                return@withContext NetworkResponse.Error("HTTP ${response.code}: ${response.message}")
            }
            
        } catch (e: Exception) {
            NetworkResponse.Error(e.message ?: "Download failed")
        }
    }

    /**
     * Spider Crawling - الزحف الآمن للصفحات
     */
    suspend fun spiderCrawl(
        startUrl: String,
        maxDepth: Int = 2,
        maxPages: Int = 10,
        onPageCrawled: (url: String, content: String) -> Unit
    ): SpiderResult = withContext(Dispatchers.IO) {
        
        val visited = mutableSetOf<String>()
        val toVisit = mutableListOf(startUrl to 0)
        val results = mutableListOf<CrawledPage>()
        
        while (toVisit.isNotEmpty() && visited.size < maxPages) {
            val (url, depth) = toVisit.removeAt(0)
            
            if (url in visited || depth > maxDepth) continue
            
            visited.add(url)
            
            when (val response = secureGet(url)) {
                is NetworkResponse.Success -> {
                    results.add(CrawledPage(url, response.data, depth))
                    onPageCrawled(url, response.data)
                    
                    // استخراج الروابط (بسيط)
                    if (depth < maxDepth) {
                        val links = extractLinks(response.data, url)
                        links.forEach { link ->
                            if (link !in visited) {
                                toVisit.add(link to depth + 1)
                            }
                        }
                    }
                }
                is NetworkResponse.Error -> {
                    // تجاهل الأخطاء والمتابعة
                }
                else -> {}
            }
            
            // تأخير بين الطلبات لتجنب الحظر
            delay(1000)
        }
        
        SpiderResult(results, visited.size)
    }

    /**
     * استخراج الروابط من HTML
     */
    private fun extractLinks(html: String, baseUrl: String): List<String> {
        val links = mutableListOf<String>()
        val regex = """href=["']([^"']+)["']""".toRegex()
        
        regex.findAll(html).forEach { match ->
            val link = match.groupValues[1]
            if (link.startsWith("http")) {
                links.add(link)
            } else if (link.startsWith("/")) {
                val base = baseUrl.substringBefore("://") + "://" + 
                           baseUrl.substringAfter("://").substringBefore("/")
                links.add(base + link)
            }
        }
        
        return links.take(10) // حد أقصى 10 روابط لكل صفحة
    }

    /**
     * تحويل Headers إلى Map
     */
    private fun Headers.toMap(): Map<String, String> {
        val map = mutableMapOf<String, String>()
        names().forEach { name ->
            map[name] = get(name) ?: ""
        }
        return map
    }

    /**
     * نتيجة الطلب
     */
    sealed class NetworkResponse {
        data class Success(
            val data: String,
            val statusCode: Int,
            val headers: Map<String, String>
        ) : NetworkResponse()
        
        data class SuccessBytes(
            val data: ByteArray,
            val statusCode: Int,
            val headers: Map<String, String>
        ) : NetworkResponse() {
            override fun equals(other: Any?): Boolean {
                if (this === other) return true
                if (javaClass != other?.javaClass) return false

                other as SuccessBytes

                if (!data.contentEquals(other.data)) return false
                if (statusCode != other.statusCode) return false
                if (headers != other.headers) return false

                return true
            }

            override fun hashCode(): Int {
                var result = data.contentHashCode()
                result = 31 * result + statusCode
                result = 31 * result + headers.hashCode()
                return result
            }
        }
        
        data class Error(val message: String) : NetworkResponse()
    }

    /**
     * نتيجة Spider
     */
    data class SpiderResult(
        val pages: List<CrawledPage>,
        val totalVisited: Int
    )

    /**
     * صفحة تم الزحف إليها
     */
    data class CrawledPage(
        val url: String,
        val content: String,
        val depth: Int
    )
}
