package com.nemospiritgeek.band9pronav.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.nemospiritgeek.band9pronav.databinding.ItemStepBinding
import com.nemospiritgeek.band9pronav.model.NavStep
import com.nemospiritgeek.band9pronav.util.ManeuverIconMapper
import com.nemospiritgeek.band9pronav.util.TimeDistanceFormatter

class StepAdapter(
    private val items: List<NavStep>,
    private val activeIndex: Int
) : RecyclerView.Adapter<StepAdapter.VH>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemStepBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val step = items[position]
        holder.binding.ivStepIcon.setImageResource(ManeuverIconMapper.drawableRes(step.maneuver))
        holder.binding.tvStepInstruction.text = step.instruction
        holder.binding.tvStepDistance.text = TimeDistanceFormatter.formatDistance(step.distanceMeters)
        holder.binding.root.alpha = if (position < activeIndex) 0.45f else 1.0f
    }

    override fun getItemCount(): Int = items.size

    class VH(val binding: ItemStepBinding) : RecyclerView.ViewHolder(binding.root)
}
