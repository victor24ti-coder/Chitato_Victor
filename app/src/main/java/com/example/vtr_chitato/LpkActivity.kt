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
 * LpkActivity — Data Lembaga Pelatihan Kerja (CRUD Supabase tabel `lpk`).
 *  - Admin : tambah, ubah, hapus
 *  - Staf  : tambah, ubah
 */
class LpkActivity : BaseListActivity() {

    override val pageTitle = "Data Lembaga Pelatihan Kerja"
    override val pageSubtitle = "LPK mitra Disnaker Provinsi Riau"
    override val searchHint = "Cari nama LPK, kejuruan, atau alamat"
    override val modul = "LPK"
    override val allowedRoles = setOf(SessionManager.ROLE_ADMIN, SessionManager.ROLE_STAF) // SKPL UC06

    override val filterOptions = listOf(
        "Semua" to null,
        "Aktif" to "1",
        "Nonaktif" to "0"
    )

    override fun matchesFilter(o: JSONObject, filter: String) =
        o.optInt("status_aktif", 1).toString() == filter

    override fun endpoint() = "lpk?select=*&order=nama_lpk.asc"

    private fun isMilikSaya(o: JSONObject) = session.isLpk && o.optInt("user_id") == session.userId

    override fun toRow(o: JSONObject) = CardRow(
        id = o.optInt("id"),
        title = Fmt.str(o, "nama_lpk") + if (isMilikSaya(o)) " (Lembaga Anda)" else "",
        subtitle = "Kejuruan: ${Fmt.str(o, "bidang_keahlian").ifBlank { "-" }}",
        status = if (o.optInt("status_aktif", 1) == 1) "aktif" else "nonaktif",
        meta1 = Fmt.str(o, "kontak"),
        meta2 = Fmt.str(o, "alamat"),
        iconRes = R.drawable.ic_lpk,
        source = o
    )

    override fun onAddClick() = showForm(null)

    override fun onRowClick(row: CardRow) {
        val o = row.source
        val options = mutableListOf<Pair<String, () -> Unit>>(
            "Lihat detail" to {
                showDetail(
                    Fmt.str(o, "nama_lpk"), listOf(
                        "Bidang Keahlian" to Fmt.str(o, "bidang_keahlian"),
                        "Alamat" to Fmt.str(o, "alamat"),
                        "Kontak" to Fmt.str(o, "kontak"),
                        "Email" to Fmt.str(o, "email"),
                        "Status" to row.status
                    )
                )
            }
        )
        val kontak = Fmt.str(o, "kontak")
        if (kontak.isNotBlank()) options.add("Hubungi ($kontak)" to {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$kontak")))
        })
        if (session.isInternal || isMilikSaya(o)) options.add("Ubah data LPK" to { showForm(o) })
        if (session.isAdmin) options.add("Hapus LPK" to {
            confirmDelete(Fmt.str(o, "nama_lpk")) {
                runAction(AktivitasLogger.HAPUS, "Menghapus LPK: ${Fmt.str(o, "nama_lpk")}", "LPK dihapus") {
                    SupabaseHelper.delete("lpk?id=eq.${row.id}")
                }
            }
        })
        showOptions(Fmt.str(o, "nama_lpk"), options)
    }

    private fun showForm(o: JSONObject?) {
        val isEdit = o != null
        val fields = mutableListOf(
            Field.text("nama_lpk", "Nama Lembaga (LPK)", o?.let { Fmt.str(it, "nama_lpk") } ?: "", "Contoh: LPK Riau Mandiri", required = true),
            Field.text("bidang_keahlian", "Bidang Keahlian / Kejuruan", o?.let { Fmt.str(it, "bidang_keahlian") } ?: "", "Contoh: Teknik Otomotif"),
            Field.text("alamat", "Alamat Kantor LPK", o?.let { Fmt.str(it, "alamat") } ?: ""),
            Field.phone("kontak", "Kontak / No. Telepon", o?.let { Fmt.str(it, "kontak") } ?: ""),
            Field.email("email", "Email LPK", o?.let { Fmt.str(it, "email") } ?: "")
        )
        // Status aktif hanya diatur oleh pegawai Disnaker
        if (session.isInternal) {
            fields.add(Field.select("status_aktif", "Status", listOf("aktif", "nonaktif"),
                if ((o?.optInt("status_aktif", 1) ?: 1) == 1) "aktif" else "nonaktif"))
        }
        FormDialog.show(this, if (isEdit) "Edit Data LPK" else "Tambah LPK Mitra Baru", fields) { v ->
            val json = JSONObject().apply {
                put("nama_lpk", v["nama_lpk"])
                put("bidang_keahlian", v["bidang_keahlian"]!!.ifBlank { "Teknik Umum" })
                put("alamat", v["alamat"])
                put("kontak", v["kontak"])
                put("email", v["email"])
                v["status_aktif"]?.let { put("status_aktif", if (it == "aktif") 1 else 0) }
            }
            if (isEdit) {
                runAction(AktivitasLogger.UBAH, "Mengubah LPK: ${v["nama_lpk"]}", "Data LPK diperbarui") {
                    SupabaseHelper.patch("lpk?id=eq.${o!!.optInt("id")}", json)
                }
            } else {
                runAction(AktivitasLogger.TAMBAH, "Menambah LPK: ${v["nama_lpk"]}", "LPK mitra ditambahkan") {
                    SupabaseHelper.post("lpk", json)
                }
            }
        }
    }
}
