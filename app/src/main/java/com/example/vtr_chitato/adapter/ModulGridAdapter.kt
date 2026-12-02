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
 * ModulGridAdapter — adapter GridView untuk menu "Modul Layanan" di Dashboard.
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

    override fun getCount() = items.size
    override fun getItem(position: Int): Modul = items[position]
    override fun getItemId(position: Int) = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: LayoutInflater.from(context).inflate(R.layout.item_modul_grid, parent, false)
            .also { it.tag = Holder(it) }
        val h = view.tag as Holder
        val m = items[position]
        h.icon.setImageResource(m.iconRes)
        h.icon.setColorFilter(context.getColor(m.tintRes))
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
}
