package com.example.vtr_chitato.model

import com.example.vtr_chitato.R
import com.example.vtr_chitato.session.SessionManager

/**
 * Modul — satu menu layanan di Dashboard (ditampilkan dengan GridView).
 * Daftar modul berbeda untuk setiap role sesuai grand design.
 */
data class Modul(
    val key: String,
    val label: String,
    val iconRes: Int,
    val tintRes: Int,
    var badge: Int = 0
) {
    companion object {
        const val PELATIHAN = "pelatihan"
        const val PEMAGANGAN = "pemagangan"
        const val SERTIFIKASI = "sertifikasi"
        const val SCAN = "scan"
        const val JOBFAIR = "jobfair"
        const val TRACER = "tracer"
        const val LPK = "lpk"
        const val PERUSAHAAN = "perusahaan"
        const val VERIFIKASI = "verifikasi"
        const val STATUS_SAYA = "status_saya"
        const val PENGGUNA = "pengguna"
        const val STATISTIK = "statistik"
        const val LAPORAN = "laporan"
        const val RIWAYAT = "riwayat"

        private val maroon = R.color.brand_primary
        private val amber = R.color.brand_secondary

        private val semua = mapOf(
            PELATIHAN to Modul(PELATIHAN, "Pelatihan", R.drawable.ic_book, maroon),
            PEMAGANGAN to Modul(PEMAGANGAN, "Pemagangan", R.drawable.ic_briefcase, amber),
            SERTIFIKASI to Modul(SERTIFIKASI, "Sertifikasi", R.drawable.ic_cert, maroon),
            SCAN to Modul(SCAN, "Scan Sertifikat", R.drawable.ic_qr_scan, amber),
            JOBFAIR to Modul(JOBFAIR, "Job Fair", R.drawable.ic_jobfair, amber),
            TRACER to Modul(TRACER, "Tracer Study", R.drawable.ic_tracer, maroon),
            LPK to Modul(LPK, "LPK", R.drawable.ic_lpk, amber),
            PERUSAHAAN to Modul(PERUSAHAAN, "Perusahaan Mitra", R.drawable.ic_briefcase, maroon),
            VERIFIKASI to Modul(VERIFIKASI, "Verifikasi", R.drawable.ic_shield, amber),
            STATUS_SAYA to Modul(STATUS_SAYA, "Status Data", R.drawable.ic_shield, amber),
            PENGGUNA to Modul(PENGGUNA, "Pengguna", R.drawable.ic_people, maroon),
            STATISTIK to Modul(STATISTIK, "Statistik", R.drawable.ic_tracer, amber),
            LAPORAN to Modul(LAPORAN, "Ekspor Laporan", R.drawable.ic_folder, maroon),
            RIWAYAT to Modul(RIWAYAT, "Riwayat", R.drawable.ic_calendar, amber)
        )

        /** Menu modul sesuai role (Admin, Staf, LPK) */
        fun untukRole(role: String): List<Modul> {
            val keys = when (role) {
                // Urutan 6 menu pertama mengikuti desain Figma (Pelatihan … LPK)
                // Admin (SKPL UC12, UC14): + verifikasi data LPK, manajemen pengguna, statistik
                SessionManager.ROLE_ADMIN -> listOf(
                    PELATIHAN, PEMAGANGAN, SERTIFIKASI, JOBFAIR, TRACER, LPK,
                    VERIFIKASI, PENGGUNA, STATISTIK, PERUSAHAAN, LAPORAN, SCAN, RIWAYAT
                )
                // LPK (SKPL F11/UC11): input pelatihan, pemagangan, sertifikasi + status datanya.
                // Job Fair & Tracer Study khusus pegawai Disnaker, jadi tidak ditampilkan.
                SessionManager.ROLE_LPK -> listOf(
                    PELATIHAN, PEMAGANGAN, SERTIFIKASI, STATUS_SAYA, SCAN, RIWAYAT
                )
                // Staf (SKPL §3.1): pencarian, input & edit data, ekspor laporan, riwayat aktivitas
                else -> listOf(
                    PELATIHAN, PEMAGANGAN, SERTIFIKASI, JOBFAIR, TRACER, LPK,
                    PERUSAHAAN, LAPORAN, SCAN, RIWAYAT
                )
            }
            return keys.map { semua.getValue(it).copy() }
        }
    }
}
