package com.example.vtr_chitato.util

import android.widget.TextView
import com.example.vtr_chitato.R

/**
 * StatusBadge — memberi warna badge status secara konsisten di seluruh aplikasi.
 *  Hijau  : positif (disetujui, aktif, bekerja, kompeten, dibuka, lulus)
 *  Amber  : sedang berjalan / menunggu (menunggu, berjalan, pendaftaran, wirausaha, seleksi)
 *  Biru   : selesai
 *  Maroon : negatif (ditolak, nonaktif, ditutup, belum kompeten, belum bekerja)
 */
object StatusBadge {

    private val hijau = setOf("disetujui", "aktif", "bekerja", "kompeten", "dibuka", "lulus", "terverifikasi", "tambah", "admin")
    private val amber = setOf("menunggu", "berjalan", "pendaftaran", "wirausaha", "seleksi", "proses seleksi", "terdaftar", "ubah", "verifikasi", "lpk")
    private val biru = setOf("selesai", "login", "logout", "ekspor", "staf")

    fun apply(tv: TextView, status: String) {
        tv.text = label(status)
        val key = status.trim().lowercase()
        val (bg, color) = when (key) {
            in hijau -> R.drawable.bg_badge_working to R.color.badge_working_text
            in amber -> R.drawable.bg_badge_running to R.color.badge_running_text
            in biru -> R.drawable.bg_badge_completed to R.color.badge_completed_text
            else -> R.drawable.bg_badge_rejected to R.color.badge_rejected_text
        }
        tv.setBackgroundResource(bg)
        tv.setTextColor(tv.context.getColor(color))
    }

    /** "belum bekerja" → "Belum Bekerja" */
    fun label(status: String): String =
        status.trim().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
}
