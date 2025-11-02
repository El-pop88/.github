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
import com.secure.phantom.databinding.FragmentSettingsBinding
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Fragment الإعدادات
 */
class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var app: PhantomApplication

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        app = requireActivity().application as PhantomApplication
        
        loadSettings()
        setupListeners()
        updateStorageInfo()
    }

    private fun loadSettings() {
        // تحميل الإعدادات من SharedPreferences
        binding.autoCleanSwitch.isChecked = app.securityManager.getSecure("auto_clean", "true") == "true"
        binding.useProxySwitch.isChecked = app.securityManager.getSecure("use_proxy", "false") == "true"
        binding.autoRotateSwitch.isChecked = app.securityManager.getSecure("auto_rotate", "true") == "true"
        binding.knightEnabledSwitch.isChecked = app.securityManager.getSecure("knight_enabled", "true") == "true"
        binding.enableLoggingSwitch.isChecked = app.securityManager.getSecure("enable_logging", "true") == "true"
        binding.autoDeleteLogsSwitch.isChecked = app.securityManager.getSecure("auto_delete_logs", "true") == "true"
    }

    private fun setupListeners() {
        binding.autoCleanSwitch.setOnCheckedChangeListener { _, isChecked ->
            app.securityManager.saveSecure("auto_clean", isChecked.toString())
        }
        
        binding.useProxySwitch.setOnCheckedChangeListener { _, isChecked ->
            app.securityManager.saveSecure("use_proxy", isChecked.toString())
        }
        
        binding.autoRotateSwitch.setOnCheckedChangeListener { _, isChecked ->
            app.securityManager.saveSecure("auto_rotate", isChecked.toString())
        }
        
        binding.knightEnabledSwitch.setOnCheckedChangeListener { _, isChecked ->
            app.securityManager.saveSecure("knight_enabled", isChecked.toString())
        }
        
        binding.enableLoggingSwitch.setOnCheckedChangeListener { _, isChecked ->
            app.securityManager.saveSecure("enable_logging", isChecked.toString())
        }
        
        binding.autoDeleteLogsSwitch.setOnCheckedChangeListener { _, isChecked ->
            app.securityManager.saveSecure("auto_delete_logs", isChecked.toString())
        }
        
        binding.clearAllButton.setOnClickListener {
            clearAllData()
        }
    }

    private fun updateStorageInfo() {
        lifecycleScope.launch {
            try {
                val size = app.localStorageManager.getStorageSize()
                val sizeInMB = (size / 1024.0 / 1024.0).roundToInt()
                binding.storageUsedText.text = getString(R.string.settings_storage_used, "$sizeInMB MB")
            } catch (e: Exception) {
                binding.storageUsedText.text = getString(R.string.settings_storage_used, "0 MB")
            }
        }
    }

    private fun clearAllData() {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle(R.string.warning)
            .setMessage("هل أنت متأكد من حذف جميع البيانات؟")
            .setPositiveButton(R.string.delete) { _, _ ->
                performClearAll()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun performClearAll() {
        binding.progressBar.visibility = View.VISIBLE
        
        lifecycleScope.launch {
            try {
                app.localStorageManager.clearAll()
                app.securityManager.clearSensitiveData()
                
                updateStorageInfo()
                
                Snackbar.make(binding.root, "تم حذف جميع البيانات", Snackbar.LENGTH_SHORT).show()
                
            } catch (e: Exception) {
                Snackbar.make(binding.root, "خطأ: ${e.message}", Snackbar.LENGTH_LONG).show()
            } finally {
                binding.progressBar.visibility = View.GONE
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
