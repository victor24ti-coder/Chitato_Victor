package com.example.vtr_chitato.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.vtr_chitato.R
import com.example.vtr_chitato.model.OnBoardingItem

/**
 * OnBoardingAdapter — RecyclerView Adapter untuk ViewPager2
 * Menampilkan slide onboarding dengan background dan konten berbeda per slide.
 * Referensi: Materi Pertemuan 11 - RecyclerView + ViewPager2
 */
class OnBoardingAdapter(
    private val items: List<OnBoardingItem>
) : RecyclerView.Adapter<OnBoardingAdapter.OnBoardingViewHolder>() {

    inner class OnBoardingViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val container: View = itemView.findViewById(R.id.slideContainer)
        val ivIcon: ImageView = itemView.findViewById(R.id.ivSlideIcon)
        val tvTitle: TextView = itemView.findViewById(R.id.tvSlideTitle)
        val tvDesc: TextView = itemView.findViewById(R.id.tvSlideDesc)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OnBoardingViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_onboarding_slide, parent, false)
        return OnBoardingViewHolder(view)
    }

    override fun onBindViewHolder(holder: OnBoardingViewHolder, position: Int) {
        val item = items[position]
        holder.container.setBackgroundResource(item.backgroundRes)
        holder.ivIcon.setImageResource(item.iconRes)
        holder.tvTitle.text = item.title
        holder.tvDesc.text = item.description
    }

    override fun getItemCount(): Int = items.size
}
