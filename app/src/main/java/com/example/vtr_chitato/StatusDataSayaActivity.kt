package com.example.vtr_chitato

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import com.example.vtr_chitato.model.CardRow
import com.example.vtr_chitato.session.SessionManager

/**
 * StatusDataSayaActivity — KHUSUS LPK.
 * Menampilkan semua data yang pernah diinput LPK beserta status verifikasinya
 * (Menunggu / Disetujui / Ditolak). Pengajuan yang belum disetujui boleh ditarik.
 */
class StatusDataSayaActivity : BasePengajuanActivity() {

    override val pageTitle = "Status Data Saya"
    override val pageSubtitle = "Pantau verifikasi data yang Anda kirim ke Disnaker"
    override val allowedRoles = setOf(SessionManager.ROLE_LPK)
    override val emptyText = "Belum ada data yang Anda input.\nTekan tombol + untuk mengajukan data."

    override fun filterQuery() = "created_by=eq.${session.userId}"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!isReady) return
        binding.fabAdd.visibility = View.VISIBLE
        binding.fabAdd.setOnClickListener { pilihJenisInput() }
    }

    /** Arahkan LPK ke modul input sesuai jenis data */
    private fun pilihJenisInput() {
        val tujuan = listOf(
            "Pelatihan" to DaftarPelatihanActivity::class.java,
            "Pemagangan" to PemaganganActivity::class.java,
            "Sertifikasi" to SertifikasiActivity::class.java
        )
        AlertDialog.Builder(this)
            .setTitle("Input data baru")
            .setItems(tujuan.map { it.first }.toTypedArray()) { _, i ->
                startActivity(Intent(this, tujuan[i].second))
            }
            .show()
    }

    override fun onRowClick(row: CardRow) {
        val disetujui = row.status.equals("disetujui", ignoreCase = true)
        showDetail(row) { dialog ->
            if (!disetujui) dialog.setNegativeButton("Tarik Pengajuan") { _, _ -> deletePengajuan(row) }
        }
    }
}
