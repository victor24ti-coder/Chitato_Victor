package com.example.vtr_chitato.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView
import com.example.vtr_chitato.R
import com.example.vtr_chitato.model.Modul

/**
 * ModulGridAdapter — adapter GridView untuk menu "Modul Layanan" di Beranda.
 * Seperti desain Figma, awalnya hanya [JUMLAH_RINGKAS] menu yang tampil;
 * "Lihat semua" mengubah [expanded] agar seluruh menu ditampilkan.
 * Memakai pola ViewHolder agar view yang sudah ada dipakai ulang.
 */
class ModulGridAdapter(
    private val context: Context,
    private val items: List<Modul>
) : BaseAdapter() {

    private class Holder(view: View) {
        val icon: ImageView = view.findViewById(R.id.ivModul)
        val label: TextView = view.findViewById(R.id.tvModul)
        val badge: TextView = view.findViewById(R.id.tvBadge)
    }

    var expanded = false
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    /** true jika ada menu yang tersembunyi (tombol "Lihat semua" perlu ditampilkan) */
    val bisaDiperluas: Boolean get() = items.size > JUMLAH_RINGKAS

    override fun getCount() = if (expanded) items.size else minOf(items.size, JUMLAH_RINGKAS)
    override fun getItem(position: Int): Modul = items[position]
    override fun getItemId(position: Int) = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: LayoutInflater.from(context).inflate(R.layout.item_modul_grid, parent, false)
            .also { it.tag = Holder(it) }
        val h = view.tag as Holder
        val m = items[position]
        h.icon.setImageResource(m.iconRes)
        h.label.text = m.label
        h.badge.visibility = if (m.badge > 0) View.VISIBLE else View.GONE
        h.badge.text = if (m.badge > 99) "99+" else m.badge.toString()
        return view
    }

    /** Perbarui badge satu modul (misal jumlah data menunggu verifikasi) */
    fun setBadge(key: String, count: Int) {
        items.firstOrNull { it.key == key }?.badge = count
        notifyDataSetChanged()
    }

    companion object {
        const val JUMLAH_RINGKAS = 6
    }
}
