package com.example.vtr_chitato

import com.example.vtr_chitato.adapter.CardRowAdapter
import com.example.vtr_chitato.model.CardRow
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.util.FormDialog
import com.example.vtr_chitato.util.FormDialog.Field
import com.example.vtr_chitato.util.Fmt
import com.example.vtr_chitato.util.QrSertifikat
import org.json.JSONObject

/**
 * SertifikasiActivity — Data sertifikasi kompetensi peserta pelatihan
 * (CRUD Supabase tabel `sertifikasi`). LPK dapat menginput hasil uji kompetensi
 * pesertanya, lalu diverifikasi oleh Admin/Staf Disnaker.
 */
class SertifikasiActivity : BaseListActivity() {

    override val pageTitle = "Sertifikasi Kompetensi"
    override val pageSubtitle = "Hasil uji kompetensi peserta pelatihan"
    override val searchHint = "Cari nama peserta, pelatihan, atau nomor"
    override val modul = "Sertifikasi"
    override val canAdd: Boolean get() = true

    override val filterOptions = listOf(
        "Semua" to null,
        "Kompeten" to "kompeten",
        "Belum Kompeten" to "belum kompeten",
        "Menunggu Verifikasi" to "menunggu"
    )

    override fun matchesFilter(o: JSONObject, filter: String): Boolean =
        if (filter == "menunggu") o.optString("status_verifikasi") == "menunggu"
        else o.optString("hasil").equals(filter, ignoreCase = true)

    override fun endpoint() = "sertifikasi?select=*&order=id.desc" + lpkScope()

    override fun toRow(o: JSONObject): CardRow {
        val nama = Fmt.str(o, "nama_peserta")
        return CardRow(
            id = o.optInt("id"),
            title = nama,
            subtitle = Fmt.str(o, "nama_pelatihan"),
            status = o.optString("hasil", "kompeten"),
            meta1 = Fmt.str(o, "nomor_sertifikat").ifBlank { "No. belum terbit" },
            meta2 = Fmt.tanggal(Fmt.str(o, "tanggal_terbit")),
            initials = CardRowAdapter.initialsOf(nama),
            verifikasi = o.optString("status_verifikasi", "disetujui"),
            source = o
        )
    }

    override fun onAddClick() = showForm(null)

    override fun onRowClick(row: CardRow) {
        val o = row.source
        val options = mutableListOf<Pair<String, () -> Unit>>(
            "Lihat detail" to {
                showDetail(
                    "Sertifikat ${row.title}", listOf(
                        "Nama Peserta" to Fmt.str(o, "nama_peserta"),
                        "Pelatihan" to Fmt.str(o, "nama_pelatihan"),
                        "Skema Sertifikasi" to Fmt.str(o, "skema"),
                        "Nomor Sertifikat" to Fmt.str(o, "nomor_sertifikat"),
                        "Tanggal Terbit" to Fmt.tanggal(Fmt.str(o, "tanggal_terbit")),
                        "Hasil Uji" to o.optString("hasil"),
                        "Status Verifikasi" to o.optString("status_verifikasi", "disetujui")
                    )
                )
            }
        )
        if (QrSertifikat.sah(o.optString("status_verifikasi"), o.optString("hasil"))) {
            options.add("Tampilkan QR" to { startActivity(QrSertifikatActivity.intent(this, row.id)) })
        }
        options.addVerifyOptions("sertifikasi", o, row.title)
        if (canEdit(o)) options.add("Ubah data" to { showForm(o) })
        if (canDelete(o)) options.add("Hapus data" to {
            confirmDelete(row.title) {
                runAction(AktivitasLogger.HAPUS, "Menghapus sertifikasi: ${row.title}", "Data sertifikasi dihapus") {
                    SupabaseHelper.delete("sertifikasi?id=eq.${row.id}")
                }
            }
        })
        showOptions(row.title, options)
    }

    private fun showForm(o: JSONObject?) {
        val isEdit = o != null
        FormDialog.show(
            this,
            if (isEdit) "Ubah Data Sertifikasi" else "Input Sertifikasi",
            listOf(
                Field.text("nama_peserta", "Nama Peserta", o?.let { Fmt.str(it, "nama_peserta") } ?: "", required = true),
                Field.text("nama_pelatihan", "Nama Pelatihan", o?.let { Fmt.str(it, "nama_pelatihan") } ?: "", required = true),
                Field.text("skema", "Skema Sertifikasi", o?.let { Fmt.str(it, "skema") } ?: "", "Contoh: Junior Web Programmer"),
                Field.text("nomor_sertifikat", "Nomor Sertifikat", o?.let { Fmt.str(it, "nomor_sertifikat") } ?: "", "Contoh: BNSP-62090-2026-0001"),
                Field.date("tanggal_terbit", "Tanggal Terbit", o?.let { Fmt.str(it, "tanggal_terbit") } ?: ""),
                Field.select("hasil", "Hasil Uji Kompetensi", listOf("kompeten", "belum kompeten"), o?.optString("hasil") ?: "kompeten")
            )
        ) { v ->
            val json = JSONObject().apply {
                put("nama_peserta", v["nama_peserta"])
                put("nama_pelatihan", v["nama_pelatihan"])
                put("skema", v["skema"])
                put("nomor_sertifikat", v["nomor_sertifikat"])
                put("tanggal_terbit", v["tanggal_terbit"].takeUnless { it.isNullOrBlank() } ?: JSONObject.NULL)
                put("hasil", v["hasil"])
                if (session.isLpk) put("status_verifikasi", "menunggu")
            }
            if (isEdit) {
                runAction(AktivitasLogger.UBAH, "Mengubah sertifikasi: ${v["nama_peserta"]}", "Data sertifikasi diperbarui") {
                    SupabaseHelper.patch("sertifikasi?id=eq.${o!!.optInt("id")}", json)
                }
            } else {
                json.put("status_verifikasi", verifikasiAwal())
                json.put("created_by", session.userId)
                val pesan = if (session.isLpk) "Data terkirim, menunggu verifikasi Disnaker" else "Data sertifikasi ditambahkan"
                runAction(AktivitasLogger.TAMBAH, "Input sertifikasi: ${v["nama_peserta"]}", pesan) {
                    SupabaseHelper.post("sertifikasi", json)
                }
            }
        }
    }
}
