package com.secure.phantom.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.secure.phantom.data.model.KnightPath
import com.secure.phantom.databinding.ItemKnightPathBinding

/**
 * محول مسارات Knight
 */
class KnightPathsAdapter : ListAdapter<KnightPath, KnightPathsAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemKnightPathBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(
        private val binding: ItemKnightPathBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(path: KnightPath) {
            binding.nameText.text = path.name
            binding.hopsText.text = "القفزات: ${path.totalHops}"
            binding.latencyText.text = "الكمون: ${path.estimatedLatency}ms"
            binding.successRateText.text = "معدل النجاح: ${path.successRate.toInt()}%"
            binding.hopsListText.text = path.hops.joinToString("\n")
        }
    }

    private class DiffCallback : DiffUtil.ItemCallback<KnightPath>() {
        override fun areItemsTheSame(oldItem: KnightPath, newItem: KnightPath): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: KnightPath, newItem: KnightPath): Boolean {
            return oldItem == newItem
        }
    }
}
