package com.example.vtr_chitato.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.vtr_chitato.R
import com.example.vtr_chitato.model.CardRow
import com.example.vtr_chitato.util.StatusBadge

/**
 * CardRowAdapter — RecyclerView adapter generik untuk semua modul data.
 * Memakai ListAdapter + DiffUtil sehingga hanya item yang berubah yang digambar ulang
 * saat data dicari/difilter.
 */
class CardRowAdapter(
    private val onClick: (CardRow) -> Unit
) : ListAdapter<CardRow, CardRowAdapter.Holder>(DIFF) {

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.ivIcon)
        val tvInitials: TextView = view.findViewById(R.id.tvInitials)
        val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        val tvSubtitle: TextView = view.findViewById(R.id.tvSubtitle)
        val tvStatus: TextView = view.findViewById(R.id.tvStatus)
        val tvStatus2: TextView = view.findViewById(R.id.tvStatus2)
        val metaRow: View = view.findViewById(R.id.metaRow)
        val ivMeta1: View = view.findViewById(R.id.ivMeta1)
        val tvMeta1: TextView = view.findViewById(R.id.tvMeta1)
        val ivMeta2: View = view.findViewById(R.id.ivMeta2)
        val tvMeta2: TextView = view.findViewById(R.id.tvMeta2)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_data_card, parent, false)
    )

    override fun onBindViewHolder(h: Holder, position: Int) {
        val row = getItem(position)
        h.tvTitle.text = row.title
        h.tvSubtitle.text = row.subtitle
        h.tvSubtitle.visibility = if (row.subtitle.isBlank()) View.GONE else View.VISIBLE

        if (row.initials != null) {
            h.tvInitials.text = row.initials
            h.tvInitials.visibility = View.VISIBLE
            h.ivIcon.visibility = View.GONE
        } else {
            h.ivIcon.setImageResource(row.iconRes)
            h.ivIcon.visibility = View.VISIBLE
            h.tvInitials.visibility = View.GONE
        }

        if (row.status.isBlank()) {
            h.tvStatus.visibility = View.GONE
        } else {
            h.tvStatus.visibility = View.VISIBLE
            StatusBadge.apply(h.tvStatus, row.status)
        }

        val verif = row.verifikasi
        if (verif != null && !verif.equals("disetujui", ignoreCase = true)) {
            h.tvStatus2.visibility = View.VISIBLE
            StatusBadge.apply(h.tvStatus2, verif)
        } else {
            h.tvStatus2.visibility = View.GONE
        }

        h.tvMeta1.text = row.meta1
        h.tvMeta2.text = row.meta2
        h.ivMeta1.visibility = if (row.meta1.isBlank()) View.GONE else View.VISIBLE
        h.tvMeta1.visibility = h.ivMeta1.visibility
        h.ivMeta2.visibility = if (row.meta2.isBlank()) View.GONE else View.VISIBLE
        h.metaRow.visibility = if (row.meta1.isBlank() && row.meta2.isBlank()) View.GONE else View.VISIBLE

        h.itemView.setOnClickListener { onClick(row) }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<CardRow>() {
            override fun areItemsTheSame(a: CardRow, b: CardRow) = a.id == b.id
            override fun areContentsTheSame(a: CardRow, b: CardRow) =
                a.copy(source = b.source) == b // bandingkan tanpa objek JSON
        }

        /** "Ahmad Pratama" → "AP" */
        fun initialsOf(nama: String): String =
            nama.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
    }
}
