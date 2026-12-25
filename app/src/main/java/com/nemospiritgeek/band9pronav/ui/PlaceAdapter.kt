package com.nemospiritgeek.band9pronav.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.nemospiritgeek.band9pronav.databinding.ItemPlaceBinding
import com.nemospiritgeek.band9pronav.model.SearchPlace

class PlaceAdapter(
    private val onClick: (SearchPlace) -> Unit
) : RecyclerView.Adapter<PlaceAdapter.VH>() {

    private val items = ArrayList<SearchPlace>()

    fun submit(list: List<SearchPlace>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemPlaceBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.binding.tvPlaceTitle.text = item.title
        holder.binding.tvPlaceSubtitle.text = item.subtitle
        holder.binding.root.setOnClickListener { onClick(item) }
    }

    override fun getItemCount(): Int = items.size

    class VH(val binding: ItemPlaceBinding) : RecyclerView.ViewHolder(binding.root)
}
