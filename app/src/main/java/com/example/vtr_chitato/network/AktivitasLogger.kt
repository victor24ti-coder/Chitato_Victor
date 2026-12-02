package com.example.vtr_chitato.network

import android.content.Context
import com.example.vtr_chitato.session.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * AktivitasLogger — mencatat setiap aksi penting pengguna ke tabel `aktivitas`
 * (fitur "Riwayat Aktivitas Pengguna" pada grand design).
 *
 * Dijalankan di scope tersendiri agar pencatatan tetap selesai walaupun
 * Activity yang memanggilnya sudah ditutup (misal setelah hapus data → finish()).
 */
object AktivitasLogger {

    const val LOGIN = "LOGIN"
    const val LOGOUT = "LOGOUT"
    const val TAMBAH = "TAMBAH"
    const val UBAH = "UBAH"
    const val HAPUS = "HAPUS"
    const val EKSPOR = "EKSPOR"
    const val VERIFIKASI = "VERIFIKASI"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun log(context: Context, aksi: String, modul: String, keterangan: String) {
        val session = SessionManager(context.applicationContext)
        val json = JSONObject().apply {
            put("user_id", session.userId)
            put("user_nama", session.nama)
            put("user_role", session.role)
            put("aksi", aksi)
            put("modul", modul)
            put("keterangan", keterangan)
        }
        scope.launch { SupabaseHelper.post("aktivitas", json) }
    }
}
