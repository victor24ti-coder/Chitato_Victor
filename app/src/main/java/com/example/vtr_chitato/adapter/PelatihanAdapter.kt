package com.example.vtr_chitato.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView
import com.example.vtr_chitato.R
import com.example.vtr_chitato.model.PelatihanItem

/**
 * PelatihanAdapter — Custom Adapter (extends BaseAdapter)
 * Menampilkan daftar pelatihan dengan layout custom item_pelatihan_custom.xml
 * Referensi: Materi Pertemuan 11 - Custom Adapter
 */
class PelatihanAdapter(
    private val context: Context,
    private val data: List<PelatihanItem>
) : BaseAdapter() {

    override fun getCount(): Int = data.size
    override fun getItem(position: Int): PelatihanItem = data[position]
    override fun getItemId(position: Int): Long = data[position].id.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val holder: ViewHolder
        val view: View

        if (convertView == null) {
            view = LayoutInflater.from(context).inflate(R.layout.item_pelatihan_custom, parent, false)
            holder = ViewHolder(
                icon = view.findViewById(R.id.ivIcon),
                nama = view.findViewById(R.id.tvNamaPelatihan),
                lpk = view.findViewById(R.id.tvLpk),
                peserta = view.findViewById(R.id.tvPeserta),
                tanggal = view.findViewById(R.id.tvTanggal),
                status = view.findViewById(R.id.tvStatus)
            )
            view.tag = holder
        } else {
            view = convertView
            holder = view.tag as ViewHolder
        }

        val item = data[position]
        holder.icon.setImageResource(item.iconResId)
        holder.nama.text = item.nama
        holder.lpk.text = item.lpk
        holder.peserta.text = "${item.peserta} Peserta"
        holder.tanggal.text = item.tanggal
        holder.status.text = item.status

        // Warna badge status dinamis
        if (item.status == "Berjalan") {
            holder.status.setBackgroundResource(R.drawable.bg_badge_running)
            holder.status.setTextColor(context.getColor(R.color.badge_running_text))
        } else {
            holder.status.setBackgroundResource(R.drawable.bg_badge_completed)
            holder.status.setTextColor(context.getColor(R.color.badge_completed_text))
        }

        return view
    }

    private data class ViewHolder(
        val icon: ImageView,
        val nama: TextView,
        val lpk: TextView,
        val peserta: TextView,
        val tanggal: TextView,
        val status: TextView
    )
}
