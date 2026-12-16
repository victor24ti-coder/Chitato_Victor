package com.example.vtr_chitato

import com.example.vtr_chitato.model.CardRow
import com.example.vtr_chitato.session.SessionManager

/**
 * VerifikasiDataActivity — khusus ADMIN (SKPL UC11: data LPK ditinjau Admin Disnaker).
 * Antrean data kiriman LPK (pelatihan, pemagangan, sertifikasi) yang masih
 * berstatus "menunggu". Petugas dapat menyetujui atau menolak setiap data.
 */
class VerifikasiDataActivity : BasePengajuanActivity() {

    override val pageTitle = "Verifikasi Data LPK"
    override val pageSubtitle = "Data kiriman LPK yang menunggu persetujuan"
    override val allowedRoles = setOf(SessionManager.ROLE_ADMIN)
    override val emptyText = "Tidak ada data yang menunggu verifikasi"

    override fun filterQuery() = "status_verifikasi=eq.menunggu"

    override fun onRowClick(row: CardRow) {
        showDetail(row) { dialog ->
            dialog.setPositiveButton("Setujui") { _, _ -> updateVerifikasi(row, "disetujui") }
            dialog.setNegativeButton("Tolak") { _, _ -> updateVerifikasi(row, "ditolak") }
        }
    }
}
