package com.example.vtr_chitato

import android.content.Intent
import android.net.Uri
import com.example.vtr_chitato.model.CardRow
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.util.FormDialog
import com.example.vtr_chitato.util.FormDialog.Field
import com.example.vtr_chitato.util.Fmt
import org.json.JSONObject

/**
 * PerusahaanMitraActivity — Data perusahaan mitra (tempat pemagangan & penempatan kerja).
 * CRUD Supabase tabel `perusahaan`. Hanya Admin & Staf (UC07); Admin juga boleh menghapus.
 */
class PerusahaanMitraActivity : BaseListActivity() {

    override val pageTitle = "Perusahaan Mitra"
    override val pageSubtitle = "Mitra pemagangan & penempatan tenaga kerja"
    override val searchHint = "Cari nama perusahaan atau bidang usaha"
    override val modul = "Perusahaan Mitra"
    override val allowedRoles = setOf(SessionManager.ROLE_ADMIN, SessionManager.ROLE_STAF) // SKPL UC07

    override val filterOptions = listOf(
        "Semua" to null,
        "MoU Aktif" to "aktif",
        "MoU Berakhir" to "berakhir"
    )

    override fun matchesFilter(o: JSONObject, filter: String) =
        o.optString("status_mou").equals(filter, ignoreCase = true)

    override fun endpoint() = "perusahaan?select=*&order=nama.asc"

    override fun toRow(o: JSONObject) = CardRow(
        id = o.optInt("id"),
        title = Fmt.str(o, "nama"),
        subtitle = Fmt.str(o, "bidang_usaha").ifBlank { "Bidang usaha belum diisi" },
        status = o.optString("status_mou", "aktif"),
        meta1 = Fmt.str(o, "kontak"),
        meta2 = Fmt.str(o, "alamat"),
        iconRes = R.drawable.ic_briefcase,
        source = o
    )

    override fun onAddClick() = showForm(null)

    override fun onRowClick(row: CardRow) {
        val o = row.source
        val options = mutableListOf<Pair<String, () -> Unit>>(
            "Lihat detail" to {
                showDetail(
                    row.title, listOf(
                        "Bidang Usaha" to Fmt.str(o, "bidang_usaha"),
                        "Alamat" to Fmt.str(o, "alamat"),
                        "Kontak" to Fmt.str(o, "kontak"),
                        "Email" to Fmt.str(o, "email"),
                        "Status MoU" to o.optString("status_mou", "aktif")
                    )
                )
            }
        )
        val kontak = Fmt.str(o, "kontak")
        if (kontak.isNotBlank()) options.add("Hubungi ($kontak)" to {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$kontak")))
        })
        if (session.isInternal) options.add("Ubah data" to { showForm(o) })
        if (session.isAdmin) options.add("Hapus data" to {
            confirmDelete(row.title) {
                runAction(AktivitasLogger.HAPUS, "Menghapus perusahaan: ${row.title}", "Perusahaan dihapus") {
                    SupabaseHelper.delete("perusahaan?id=eq.${row.id}")
                }
            }
        })
        showOptions(row.title, options)
    }

    private fun showForm(o: JSONObject?) {
        val isEdit = o != null
        FormDialog.show(
            this,
            if (isEdit) "Ubah Perusahaan Mitra" else "Tambah Perusahaan Mitra",
            listOf(
                Field.text("nama", "Nama Perusahaan", o?.let { Fmt.str(it, "nama") } ?: "", "Contoh: PT. Riau Sawit Perkasa", required = true),
                Field.text("bidang_usaha", "Bidang Usaha", o?.let { Fmt.str(it, "bidang_usaha") } ?: "", "Contoh: Perkebunan"),
                Field.text("alamat", "Alamat", o?.let { Fmt.str(it, "alamat") } ?: ""),
                Field.phone("kontak", "No. Telepon", o?.let { Fmt.str(it, "kontak") } ?: ""),
                Field.email("email", "Email HRD", o?.let { Fmt.str(it, "email") } ?: ""),
                Field.select("status_mou", "Status MoU", listOf("aktif", "berakhir"), o?.optString("status_mou") ?: "aktif")
            )
        ) { v ->
            val json = JSONObject()
            v.forEach { (k, value) -> json.put(k, value) }
            if (isEdit) {
                runAction(AktivitasLogger.UBAH, "Mengubah perusahaan: ${v["nama"]}", "Data perusahaan diperbarui") {
                    SupabaseHelper.patch("perusahaan?id=eq.${o!!.optInt("id")}", json)
                }
            } else {
                runAction(AktivitasLogger.TAMBAH, "Menambah perusahaan: ${v["nama"]}", "Perusahaan mitra ditambahkan") {
                    SupabaseHelper.post("perusahaan", json)
                }
            }
        }
    }
}
