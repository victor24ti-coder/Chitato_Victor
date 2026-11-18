package com.example.vtr_chitato.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.vtr_chitato.R
import com.example.vtr_chitato.model.PelatihanItem

/**
 * PelatihanRvAdapter — RecyclerView Adapter
 * Menampilkan daftar pelatihan dengan ViewHolder pattern yang efisien.
 * Referensi: Materi Pertemuan 11 - RecyclerView
 */
class PelatihanRvAdapter(
    private val context: Context,
    private val data: List<PelatihanItem>,
    private val onItemClick: (PelatihanItem) -> Unit
) : RecyclerView.Adapter<PelatihanRvAdapter.PelatihanViewHolder>() {

    inner class PelatihanViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivIcon: ImageView = itemView.findViewById(R.id.ivIcon)
        val tvNama: TextView = itemView.findViewById(R.id.tvNamaPelatihan)
        val tvLpk: TextView = itemView.findViewById(R.id.tvLpk)
        val tvPeserta: TextView = itemView.findViewById(R.id.tvPeserta)
        val tvTanggal: TextView = itemView.findViewById(R.id.tvTanggal)
        val tvStatus: TextView = itemView.findViewById(R.id.tvStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PelatihanViewHolder {
        val view = LayoutInflater.from(context)
            .inflate(R.layout.item_pelatihan_rv, parent, false)
        return PelatihanViewHolder(view)
    }

    override fun onBindViewHolder(holder: PelatihanViewHolder, position: Int) {
        val item = data[position]
        holder.ivIcon.setImageResource(item.iconResId)
        holder.tvNama.text = item.nama
        holder.tvLpk.text = item.lpk
        holder.tvPeserta.text = "${item.peserta} Peserta"
        holder.tvTanggal.text = item.tanggal
        holder.tvStatus.text = item.status

        // Badge warna dinamis
        if (item.status == "Berjalan") {
            holder.tvStatus.setBackgroundResource(R.drawable.bg_badge_running)
            holder.tvStatus.setTextColor(context.getColor(R.color.badge_running_text))
        } else {
            holder.tvStatus.setBackgroundResource(R.drawable.bg_badge_completed)
            holder.tvStatus.setTextColor(context.getColor(R.color.badge_completed_text))
        }

        holder.itemView.setOnClickListener { onItemClick(item) }
    }

    override fun getItemCount(): Int = data.size
}
