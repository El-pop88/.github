package com.secure.phantom.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.snackbar.Snackbar
import com.secure.phantom.PhantomApplication
import com.secure.phantom.R
import com.secure.phantom.core.spider.SpiderEngine
import com.secure.phantom.databinding.FragmentSpiderBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Fragment Spider
 */
class SpiderFragment : Fragment() {

    private var _binding: FragmentSpiderBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var app: PhantomApplication
    private lateinit var spiderEngine: SpiderEngine
    private var crawlJob: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSpiderBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        app = requireActivity().application as PhantomApplication
        spiderEngine = SpiderEngine(
            app.networkManager,
            app.securityManager,
            app.localStorageManager
        )
        
        setupListeners()
    }

    private fun setupListeners() {
        binding.startButton.setOnClickListener {
            startCrawling()
        }
        
        binding.stopButton.setOnClickListener {
            stopCrawling()
        }
    }

    private fun startCrawling() {
        val url = binding.urlInput.text.toString().trim()
        
        if (url.isEmpty()) {
            Snackbar.make(binding.root, "الرجاء إدخال URL", Snackbar.LENGTH_SHORT).show()
            return
        }
        
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            Snackbar.make(binding.root, "URL غير صحيح", Snackbar.LENGTH_SHORT).show()
            return
        }
        
        binding.startButton.isEnabled = false
        binding.stopButton.isEnabled = true
        binding.progressBar.visibility = View.VISIBLE
        binding.statusText.text = "جاري الزحف..."
        
        val maxDepth = binding.maxDepthSlider.value.toInt()
        val maxPages = binding.maxPagesSlider.value.toInt()
        val useProxy = binding.useProxySwitch.isChecked
        val extractData = binding.extractDataSwitch.isChecked
        
        crawlJob = lifecycleScope.launch {
            try {
                val config = SpiderEngine.SpiderConfig(
                    maxDepth = maxDepth,
                    maxPages = maxPages,
                    useProxy = useProxy,
                    extractData = extractData,
                    onPageCrawled = { page ->
                        lifecycleScope.launch {
                            updateProgress(page.url)
                        }
                    },
                    onError = { url, error ->
                        lifecycleScope.launch {
                            binding.logText.append("خطأ في $url: $error\n")
                        }
                    }
                )
                
                val result = spiderEngine.crawl(url, config)
                
                binding.statusText.text = "اكتمل: ${result.totalVisited} صفحة"
                binding.logText.append("\n=== النتائج ===\n")
                binding.logText.append("الصفحات: ${result.pages.size}\n")
                binding.logText.append("الأخطاء: ${result.errors.size}\n")
                binding.logText.append("المدة: ${result.duration}ms\n")
                
                Snackbar.make(binding.root, "اكتمل الزحف بنجاح", Snackbar.LENGTH_LONG).show()
                
            } catch (e: Exception) {
                binding.statusText.text = "خطأ: ${e.message}"
                Snackbar.make(binding.root, "خطأ: ${e.message}", Snackbar.LENGTH_LONG).show()
            } finally {
                binding.startButton.isEnabled = true
                binding.stopButton.isEnabled = false
                binding.progressBar.visibility = View.GONE
            }
        }
    }

    private fun stopCrawling() {
        crawlJob?.cancel()
        binding.startButton.isEnabled = true
        binding.stopButton.isEnabled = false
        binding.progressBar.visibility = View.GONE
        binding.statusText.text = "تم الإيقاف"
    }

    private fun updateProgress(url: String) {
        binding.logText.append("✓ $url\n")
        binding.scrollView.post {
            binding.scrollView.fullScroll(View.FOCUS_DOWN)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        crawlJob?.cancel()
        _binding = null
    }
}
