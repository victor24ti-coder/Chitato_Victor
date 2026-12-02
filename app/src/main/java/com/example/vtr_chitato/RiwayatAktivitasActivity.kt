package com.example.vtr_chitato

import com.example.vtr_chitato.model.CardRow
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.util.Fmt
import org.json.JSONObject

/**
 * RiwayatAktivitasActivity — log aktivitas pengguna dari tabel `aktivitas`.
 *  - Admin : melihat aktivitas SEMUA pengguna (audit trail)
 *  - Staf / LPK : hanya melihat aktivitasnya sendiri
 */
class RiwayatAktivitasActivity : BaseListActivity() {

    override val pageTitle = "Riwayat Aktivitas"
    override val pageSubtitle: String
        get() = if (session.isAdmin) "Seluruh aktivitas pengguna aplikasi" else "Aktivitas akun Anda"
    override val searchHint = "Cari aktivitas, modul, atau nama"
    override val modul = "Riwayat Aktivitas"
    override val canAdd: Boolean get() = false
    override val emptyText = "Belum ada aktivitas tercatat"

    override val filterOptions = listOf(
        "Semua" to null,
        "Login" to AktivitasLogger.LOGIN,
        "Tambah" to AktivitasLogger.TAMBAH,
        "Ubah" to AktivitasLogger.UBAH,
        "Hapus" to AktivitasLogger.HAPUS,
        "Verifikasi" to AktivitasLogger.VERIFIKASI,
        "Ekspor" to AktivitasLogger.EKSPOR
    )

    override fun matchesFilter(o: JSONObject, filter: String) =
        o.optString("aksi").equals(filter, ignoreCase = true)

    override fun endpoint(): String {
        val scope = if (session.isAdmin) "" else "&user_id=eq.${session.userId}"
        return "aktivitas?select=*&order=created_at.desc&limit=300$scope"
    }

    override fun toRow(o: JSONObject) = CardRow(
        id = o.optInt("id"),
        title = Fmt.str(o, "keterangan").ifBlank { o.optString("aksi") },
        subtitle = if (session.isAdmin)
            "${Fmt.str(o, "user_nama")} (${SessionManager.labelOf(o.optString("user_role"))})"
        else Fmt.str(o, "modul"),
        status = o.optString("aksi").lowercase(),
        meta1 = Fmt.str(o, "modul"),
        meta2 = Fmt.waktu(Fmt.str(o, "created_at")),
        iconRes = R.drawable.ic_tracer,
        source = o
    )

    override fun onRowClick(row: CardRow) {
        val o = row.source
        showDetail(
            "Detail Aktivitas", listOf(
                "Aksi" to o.optString("aksi"),
                "Keterangan" to Fmt.str(o, "keterangan"),
                "Modul" to Fmt.str(o, "modul"),
                "Pengguna" to "${Fmt.str(o, "user_nama")} — ${SessionManager.labelOf(o.optString("user_role"))}",
                "Waktu" to Fmt.waktu(Fmt.str(o, "created_at"))
            )
        )
    }
}
