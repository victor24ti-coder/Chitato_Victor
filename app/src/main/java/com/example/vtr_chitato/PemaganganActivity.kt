package com.example.vtr_chitato

import com.example.vtr_chitato.model.CardRow
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.util.FormDialog
import com.example.vtr_chitato.util.FormDialog.Field
import com.example.vtr_chitato.util.Fmt
import org.json.JSONObject

/**
 * PemaganganActivity — Kelola program pemagangan (CRUD Supabase tabel `pemagangan`).
 *  - Admin : tambah, ubah, hapus, verifikasi
 *  - Staf  : tambah, ubah, verifikasi
 *  - LPK   : ajukan program (status "menunggu"), ubah/tarik pengajuan sendiri
 */
class PemaganganActivity : BaseListActivity() {

    override val pageTitle = "Program Pemagangan"
    override val pageSubtitle = "Pemagangan di perusahaan mitra Disnaker Riau"
    override val searchHint = "Cari program atau perusahaan"
    override val modul = "Pemagangan"
    override val canAdd get() = true // semua role boleh input (LPK → menunggu verifikasi)

    override val filterOptions = listOf(
        "Semua" to null,
        "Pendaftaran" to "pendaftaran",
        "Berjalan" to "berjalan",
        "Selesai" to "selesai"
    )

    private val statusList = listOf("pendaftaran", "berjalan", "selesai")

    override fun endpoint() = "pemagangan?select=*&order=id.desc" + lpkScope()

    override fun toRow(o: JSONObject) = CardRow(
        id = o.optInt("id"),
        title = Fmt.str(o, "judul"),
        subtitle = "${Fmt.str(o, "perusahaan")} • ${Fmt.str(o, "lokasi").ifBlank { "Riau" }}",
        status = o.optString("status", "pendaftaran"),
        meta1 = "Kuota ${o.optInt("kuota")} orang",
        meta2 = Fmt.periode(Fmt.str(o, "periode_mulai"), Fmt.str(o, "periode_selesai")),
        iconRes = R.drawable.ic_briefcase,
        verifikasi = o.optString("status_verifikasi", "disetujui"),
        source = o
    )

    override fun onAddClick() = showForm(null)

    override fun onRowClick(row: CardRow) {
        val o = row.source
        val options = mutableListOf<Pair<String, () -> Unit>>(
            "Lihat detail" to { showDetailPemagangan(o) }
        )
        options.addVerifyOptions("pemagangan", o, row.title)
        if (canEdit(o)) options.add("Ubah data" to { showForm(o) })
        if (canDelete(o)) options.add("Hapus data" to {
            confirmDelete(row.title) {
                runAction(AktivitasLogger.HAPUS, "Menghapus pemagangan: ${row.title}", "Program pemagangan dihapus") {
                    SupabaseHelper.delete("pemagangan?id=eq.${row.id}")
                }
            }
        })
        showOptions(row.title, options)
    }

    private fun showDetailPemagangan(o: JSONObject) = showDetail(
        Fmt.str(o, "judul"), listOf(
            "Perusahaan Mitra" to Fmt.str(o, "perusahaan"),
            "Lokasi" to Fmt.str(o, "lokasi"),
            "Kuota Peserta" to "${o.optInt("kuota")} orang",
            "Periode" to Fmt.periode(Fmt.str(o, "periode_mulai"), Fmt.str(o, "periode_selesai")),
            "Status Program" to o.optString("status"),
            "Status Verifikasi" to o.optString("status_verifikasi", "disetujui")
        )
    )

    /** CREATE jika [o] null, UPDATE jika [o] berisi data lama */
    private fun showForm(o: JSONObject?) {
        val isEdit = o != null
        FormDialog.show(
            this,
            if (isEdit) "Ubah Program Pemagangan" else "Tambah Program Pemagangan",
            listOf(
                Field.text("judul", "Judul Program", o?.let { Fmt.str(it, "judul") } ?: "", "Contoh: Teknisi Pabrik Sawit", required = true),
                Field.text("perusahaan", "Perusahaan Mitra", o?.let { Fmt.str(it, "perusahaan") } ?: "", "Contoh: PT. Riau Sawit Perkasa", required = true),
                Field.text("lokasi", "Lokasi", o?.let { Fmt.str(it, "lokasi") } ?: "", "Contoh: Pekanbaru, Riau"),
                Field.number("kuota", "Kuota Peserta", o?.optInt("kuota")?.toString() ?: "10", required = true),
                Field.date("periode_mulai", "Tanggal Mulai", o?.let { Fmt.str(it, "periode_mulai") } ?: ""),
                Field.date("periode_selesai", "Tanggal Selesai", o?.let { Fmt.str(it, "periode_selesai") } ?: ""),
                Field.select("status", "Status Program", statusList, o?.optString("status") ?: "pendaftaran")
            )
        ) { v ->
            val json = JSONObject().apply {
                put("judul", v["judul"])
                put("perusahaan", v["perusahaan"])
                put("lokasi", v["lokasi"])
                put("kuota", v["kuota"]?.toIntOrNull() ?: 0)
                put("periode_mulai", v["periode_mulai"].takeUnless { it.isNullOrBlank() } ?: JSONObject.NULL)
                put("periode_selesai", v["periode_selesai"].takeUnless { it.isNullOrBlank() } ?: JSONObject.NULL)
                put("status", v["status"])
                // LPK mengajukan / mengajukan ulang → perlu diverifikasi lagi
                if (session.isLpk) put("status_verifikasi", "menunggu")
            }
            if (isEdit) {
                runAction(AktivitasLogger.UBAH, "Mengubah pemagangan: ${v["judul"]}", "Data pemagangan diperbarui") {
                    SupabaseHelper.patch("pemagangan?id=eq.${o!!.optInt("id")}", json)
                }
            } else {
                json.put("status_verifikasi", verifikasiAwal())
                json.put("created_by", session.userId)
                val pesan = if (session.isLpk) "Pengajuan terkirim, menunggu verifikasi Disnaker" else "Program pemagangan ditambahkan"
                runAction(AktivitasLogger.TAMBAH, "Menambah pemagangan: ${v["judul"]}", pesan) {
                    SupabaseHelper.post("pemagangan", json)
                }
            }
        }
    }
}
