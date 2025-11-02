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
import com.secure.phantom.databinding.FragmentSearchBinding
import com.secure.phantom.ui.adapter.SearchResultsAdapter
import kotlinx.coroutines.launch

/**
 * Fragment البحث
 */
class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var app: PhantomApplication
    private lateinit var adapter: SearchResultsAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        app = requireActivity().application as PhantomApplication
        
        setupRecyclerView()
        setupListeners()
        loadRecentSearches()
    }

    private fun setupRecyclerView() {
        adapter = SearchResultsAdapter()
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter
    }

    private fun setupListeners() {
        binding.searchButton.setOnClickListener {
            performSearch()
        }
        
        binding.searchLocalButton.setOnClickListener {
            searchLocal()
        }
    }

    private fun performSearch() {
        val query = binding.searchInput.text.toString().trim()
        
        if (query.isEmpty()) {
            Snackbar.make(binding.root, "الرجاء إدخال نص البحث", Snackbar.LENGTH_SHORT).show()
            return
        }
        
        binding.progressBar.visibility = View.VISIBLE
        binding.searchButton.isEnabled = false
        
        lifecycleScope.launch {
            try {
                // البحث المحلي أولاً
                val localResults = app.localStorageManager.searchLocal(query)
                
                if (localResults.isNotEmpty()) {
                    adapter.submitList(localResults)
                    binding.noResultsText.visibility = View.GONE
                } else {
                    binding.noResultsText.visibility = View.VISIBLE
                    binding.noResultsText.text = getString(R.string.no_results)
                }
                
            } catch (e: Exception) {
                Snackbar.make(binding.root, "خطأ: ${e.message}", Snackbar.LENGTH_LONG).show()
            } finally {
                binding.progressBar.visibility = View.GONE
                binding.searchButton.isEnabled = true
            }
        }
    }

    private fun searchLocal() {
        val query = binding.searchInput.text.toString().trim()
        
        if (query.isEmpty()) {
            Snackbar.make(binding.root, "الرجاء إدخال نص البحث", Snackbar.LENGTH_SHORT).show()
            return
        }
        
        binding.progressBar.visibility = View.VISIBLE
        
        lifecycleScope.launch {
            try {
                val results = app.localStorageManager.searchLocal(query)
                adapter.submitList(results)
                
                if (results.isEmpty()) {
                    binding.noResultsText.visibility = View.VISIBLE
                } else {
                    binding.noResultsText.visibility = View.GONE
                }
                
            } catch (e: Exception) {
                Snackbar.make(binding.root, "خطأ: ${e.message}", Snackbar.LENGTH_LONG).show()
            } finally {
                binding.progressBar.visibility = View.GONE
            }
        }
    }

    private fun loadRecentSearches() {
        lifecycleScope.launch {
            try {
                val recent = app.localStorageManager.searchLocal("")
                if (recent.isNotEmpty()) {
                    adapter.submitList(recent.take(10))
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
