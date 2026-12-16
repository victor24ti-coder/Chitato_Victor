package com.example.vtr_chitato.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView
import com.example.vtr_chitato.R
import com.example.vtr_chitato.util.Fmt
import org.json.JSONObject

/**
 * DokumenAdapter — Custom Adapter (BaseAdapter) untuk ListView arsip dokumen.
 * Menampilkan judul, nomor & tanggal surat, kategori, dan status lampiran PDF.
 */
class DokumenAdapter(context: Context) : BaseAdapter() {

    private val inflater = LayoutInflater.from(context)
    private var data: List<JSONObject> = emptyList()

    fun submit(list: List<JSONObject>) {
        data = list
        notifyDataSetChanged()
    }

    override fun getCount() = data.size
    override fun getItem(position: Int): JSONObject = data[position]
    override fun getItemId(position: Int) = data[position].optLong("id")

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: inflater.inflate(R.layout.item_dokumen, parent, false).also {
            it.tag = ViewHolder(
                it.findViewById(R.id.ivIcon), it.findViewById(R.id.tvJudul), it.findViewById(R.id.tvNomor),
                it.findViewById(R.id.tvKategori), it.findViewById(R.id.tvFile)
            )
        }
        val h = view.tag as ViewHolder
        val o = data[position]
        val adaFile = Fmt.str(o, "file_path").isNotBlank()

        h.judul.text = Fmt.str(o, "judul")
        h.nomor.text = listOf(Fmt.str(o, "nomor"), Fmt.tanggal(Fmt.str(o, "tanggal")))
            .filter { it.isNotBlank() && it != "-" }.joinToString(" • ").ifBlank { "-" }
        h.kategori.text = Fmt.str(o, "kategori").ifBlank { "Lainnya" }
        h.file.text = if (adaFile) "PDF • ${ukuran(o.optLong("file_ukuran"))}" else "Belum ada file"
        h.file.setTextColor(view.context.getColor(if (adaFile) R.color.badge_working_text else R.color.text_secondary))
        h.icon.setColorFilter(view.context.getColor(if (adaFile) R.color.brand_primary else R.color.text_secondary))
        return view
    }

    private class ViewHolder(
        val icon: ImageView,
        val judul: TextView,
        val nomor: TextView,
        val kategori: TextView,
        val file: TextView
    )

    companion object {
        /** 2_150_000 → "2,1 MB" */
        fun ukuran(byte: Long): String = when {
            byte <= 0 -> "-"
            byte < 1024 * 1024 -> "${(byte + 1023) / 1024} KB"
            else -> String.format(java.util.Locale("id", "ID"), "%.1f MB", byte / (1024.0 * 1024.0))
        }
    }
}
