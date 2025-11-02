package com.secure.phantom.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.secure.phantom.PhantomApplication
import com.secure.phantom.R
import com.secure.phantom.core.knight.KnightJumpManager
import com.secure.phantom.databinding.FragmentKnightBinding
import com.secure.phantom.ui.adapter.KnightPathsAdapter
import kotlinx.coroutines.launch

/**
 * Fragment Knight Jump
 */
class KnightFragment : Fragment() {

    private var _binding: FragmentKnightBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var app: PhantomApplication
    private lateinit var knightManager: KnightJumpManager
    private lateinit var adapter: KnightPathsAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentKnightBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        app = requireActivity().application as PhantomApplication
        knightManager = KnightJumpManager(
            app.localStorageManager.database,
            app.networkManager,
            app.securityManager
        )
        
        setupRecyclerView()
        setupListeners()
        loadPaths()
    }

    private fun setupRecyclerView() {
        adapter = KnightPathsAdapter()
        binding.pathsRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.pathsRecyclerView.adapter = adapter
    }

    private fun setupListeners() {
        binding.createPathButton.setOnClickListener {
            createPath()
        }
        
        binding.executeButton.setOnClickListener {
            executeRequest()
        }
    }

    private fun createPath() {
        val url = binding.urlInput.text.toString().trim()
        
        if (url.isEmpty()) {
            Snackbar.make(binding.root, "الرجاء إدخال URL", Snackbar.LENGTH_SHORT).show()
            return
        }
        
        binding.progressBar.visibility = View.VISIBLE
        binding.createPathButton.isEnabled = false
        
        lifecycleScope.launch {
            try {
                val minHops = binding.minHopsSlider.value.toInt()
                val maxHops = binding.maxHopsSlider.value.toInt()
                
                val path = knightManager.createKnightPath(url, minHops, maxHops)
                
                if (path != null) {
                    Snackbar.make(binding.root, "تم إنشاء المسار بنجاح", Snackbar.LENGTH_SHORT).show()
                    loadPaths()
                } else {
                    Snackbar.make(binding.root, "فشل إنشاء المسار", Snackbar.LENGTH_SHORT).show()
                }
                
            } catch (e: Exception) {
                Snackbar.make(binding.root, "خطأ: ${e.message}", Snackbar.LENGTH_LONG).show()
            } finally {
                binding.progressBar.visibility = View.GONE
                binding.createPathButton.isEnabled = true
            }
        }
    }

    private fun executeRequest() {
        val url = binding.urlInput.text.toString().trim()
        
        if (url.isEmpty()) {
            Snackbar.make(binding.root, "الرجاء إدخال URL", Snackbar.LENGTH_SHORT).show()
            return
        }
        
        binding.progressBar.visibility = View.VISIBLE
        binding.executeButton.isEnabled = false
        binding.logText.text = "جاري التنفيذ...\n"
        
        lifecycleScope.launch {
            try {
                val result = knightManager.executeWithKnightJump(url)
                
                when (result) {
                    is KnightJumpManager.KnightJumpResult.Success -> {
                        binding.logText.append("\n=== نجح ===\n")
                        binding.logText.append("المسار: ${result.path.name}\n")
                        binding.logText.append("القفزات: ${result.jumps.size}\n")
                        binding.logText.append("المدة: ${result.totalDuration}ms\n\n")
                        
                        result.jumps.forEachIndexed { index, jump ->
                            binding.logText.append("${index + 1}. ${jump.host}:${jump.port} - ${jump.duration}ms\n")
                        }
                        
                        binding.logText.append("\n=== البيانات ===\n")
                        binding.logText.append(result.data.take(500))
                        if (result.data.length > 500) {
                            binding.logText.append("\n... (${result.data.length} حرف)")
                        }
                        
                        Snackbar.make(binding.root, "نجح الطلب", Snackbar.LENGTH_SHORT).show()
                    }
                    
                    is KnightJumpManager.KnightJumpResult.Error -> {
                        binding.logText.append("\n=== خطأ ===\n")
                        binding.logText.append(result.message)
                        
                        if (result.completedJumps.isNotEmpty()) {
                            binding.logText.append("\n\nالقفزات المكتملة:\n")
                            result.completedJumps.forEach { jump ->
                                binding.logText.append("${jump.hopIndex + 1}. ${jump.host}:${jump.port}\n")
                            }
                        }
                        
                        Snackbar.make(binding.root, "فشل الطلب", Snackbar.LENGTH_LONG).show()
                    }
                }
                
            } catch (e: Exception) {
                binding.logText.append("\nخطأ: ${e.message}")
                Snackbar.make(binding.root, "خطأ: ${e.message}", Snackbar.LENGTH_LONG).show()
            } finally {
                binding.progressBar.visibility = View.GONE
                binding.executeButton.isEnabled = true
            }
        }
    }

    private fun loadPaths() {
        lifecycleScope.launch {
            try {
                val paths = knightManager.getBestPaths(10)
                adapter.submitList(paths)
                
                if (paths.isEmpty()) {
                    binding.noPathsText.visibility = View.VISIBLE
                } else {
                    binding.noPathsText.visibility = View.GONE
                }
                
            } catch (e: Exception) {
                // تجاهل الأخطاء
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
