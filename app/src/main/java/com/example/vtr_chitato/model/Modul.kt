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

        private val semua = mapOf(
            PELATIHAN to Modul(PELATIHAN, "Pelatihan", R.drawable.ic_book),
            PEMAGANGAN to Modul(PEMAGANGAN, "Pemagangan", R.drawable.ic_briefcase),
            SERTIFIKASI to Modul(SERTIFIKASI, "Sertifikasi", R.drawable.ic_cert),
            SCAN to Modul(SCAN, "Scan Sertifikat", R.drawable.ic_qr_scan),
            JOBFAIR to Modul(JOBFAIR, "Job Fair", R.drawable.ic_jobfair),
            TRACER to Modul(TRACER, "Tracer Study", R.drawable.ic_tracer),
            LPK to Modul(LPK, "LPK", R.drawable.ic_lpk),
            PERUSAHAAN to Modul(PERUSAHAAN, "Perusahaan Mitra", R.drawable.ic_briefcase),
            VERIFIKASI to Modul(VERIFIKASI, "Verifikasi", R.drawable.ic_shield),
            STATUS_SAYA to Modul(STATUS_SAYA, "Status Data", R.drawable.ic_shield),
            PENGGUNA to Modul(PENGGUNA, "Pengguna", R.drawable.ic_people),
            STATISTIK to Modul(STATISTIK, "Statistik", R.drawable.ic_trending_up),
            LAPORAN to Modul(LAPORAN, "Ekspor Laporan", R.drawable.ic_folder),
            RIWAYAT to Modul(RIWAYAT, "Riwayat", R.drawable.ic_calendar)
        )

        /** Menu modul sesuai role (Admin, Staf, LPK) */
        fun untukRole(role: String): List<Modul> {
            val keys = when (role) {
                // Beranda menampilkan 6 menu pertama ("Lihat semua" untuk sisanya).
                // Admin (SKPL UC11, UC12, UC14): verifikasi data LPK, manajemen pengguna, statistik
                SessionManager.ROLE_ADMIN -> listOf(
                    PELATIHAN, PEMAGANGAN, SERTIFIKASI, VERIFIKASI, PENGGUNA, STATISTIK,
                    JOBFAIR, TRACER, LPK, PERUSAHAAN, LAPORAN, SCAN, RIWAYAT
                )
                // LPK (SKPL F11/UC11): input pelatihan, pemagangan, sertifikasi + status datanya.
                // Job Fair & Tracer Study khusus pegawai Disnaker, jadi tidak ditampilkan.
                SessionManager.ROLE_LPK -> listOf(
                    PELATIHAN, PEMAGANGAN, SERTIFIKASI, STATUS_SAYA, SCAN, RIWAYAT
                )
                // Staf (SKPL §3.1): pencarian, input & edit data, ekspor laporan, riwayat aktivitas.
                // 6 menu pertama sama persis dengan desain Figma (Pelatihan … LPK)
                else -> listOf(
                    PELATIHAN, PEMAGANGAN, SERTIFIKASI, JOBFAIR, TRACER, LPK,
                    PERUSAHAAN, LAPORAN, SCAN, RIWAYAT
                )
            }
            return keys.map { semua.getValue(it).copy() }
        }
    }
}
