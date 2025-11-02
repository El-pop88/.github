package com.secure.phantom.ui

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.tabs.TabLayoutMediator
import com.secure.phantom.PhantomApplication
import com.secure.phantom.R
import com.secure.phantom.databinding.ActivityMainBinding
import com.secure.phantom.ui.adapter.MainPagerAdapter
import kotlinx.coroutines.launch

/**
 * النشاط الرئيسي
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var app: PhantomApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        app = application as PhantomApplication
        
        setupToolbar()
        setupViewPager()
        loadInitialData()
    }

    /**
     * إعداد شريط الأدوات
     */
    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = getString(R.string.app_name)
            setDisplayShowHomeEnabled(true)
        }
    }

    /**
     * إعداد ViewPager
     */
    private fun setupViewPager() {
        val adapter = MainPagerAdapter(this)
        binding.viewPager.adapter = adapter
        
        TabLayoutMediator(binding.tabLayout, binding.viewPager) { tab, position ->
            tab.text = when (position) {
                0 -> getString(R.string.tab_search)
                1 -> getString(R.string.tab_spider)
                2 -> getString(R.string.tab_knight)
                3 -> getString(R.string.tab_settings)
                else -> ""
            }
        }.attach()
    }

    /**
     * تحميل البيانات الأولية
     */
    private fun loadInitialData() {
        lifecycleScope.launch {
            // تنظيف البيانات القديمة
            app.localStorageManager.cleanOldData()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_clear_cache -> {
                clearCache()
                true
            }
            R.id.action_about -> {
                showAbout()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    /**
     * مسح الذاكرة المؤقتة
     */
    private fun clearCache() {
        lifecycleScope.launch {
            app.localStorageManager.clearAll()
            app.securityManager.clearSensitiveData()
            
            // إظهار رسالة
            com.google.android.material.snackbar.Snackbar.make(
                binding.root,
                getString(R.string.cache_cleared),
                com.google.android.material.snackbar.Snackbar.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * عرض معلومات التطبيق
     */
    private fun showAbout() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.about_title)
            .setMessage(R.string.about_message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    override fun onDestroy() {
        // مسح البيانات الحساسة عند الإغلاق
        lifecycleScope.launch {
            app.securityManager.clearSensitiveData()
        }
        super.onDestroy()
    }
}
