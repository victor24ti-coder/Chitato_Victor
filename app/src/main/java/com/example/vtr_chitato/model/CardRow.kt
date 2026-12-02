package com.example.vtr_chitato.model

import com.example.vtr_chitato.R
import org.json.JSONObject

/**
 * CardRow — satu baris data yang ditampilkan di item_data_card.xml.
 * [source] menyimpan JSON asli dari Supabase agar bisa dipakai untuk edit/hapus.
 */
data class CardRow(
    val id: Int,
    val title: String,
    val subtitle: String,
    val status: String,
    val meta1: String = "",
    val meta2: String = "",
    val iconRes: Int = R.drawable.ic_book,
    /** Jika diisi, kotak ikon menampilkan inisial nama (misal "AP") */
    val initials: String? = null,
    /** Status verifikasi; badge kedua hanya muncul jika bukan "disetujui" */
    val verifikasi: String? = null,
    val source: JSONObject = JSONObject()
)
