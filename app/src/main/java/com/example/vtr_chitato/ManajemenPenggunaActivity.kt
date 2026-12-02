package com.example.vtr_chitato

import com.example.vtr_chitato.adapter.CardRowAdapter
import com.example.vtr_chitato.model.CardRow
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.util.FormDialog
import com.example.vtr_chitato.util.FormDialog.Field
import com.example.vtr_chitato.util.Fmt
import org.json.JSONObject

/**
 * ManajemenPenggunaActivity — KHUSUS ADMIN.
 * Kelola akun & hak akses (role) pengguna: tambah, ubah role, aktifkan akun
 * hasil registrasi, nonaktifkan, reset password, dan hapus akun.
 */
class ManajemenPenggunaActivity : BaseListActivity() {

    override val allowedRoles = setOf(SessionManager.ROLE_ADMIN)

    override val pageTitle = "Manajemen Pengguna"
    override val pageSubtitle = "Kelola akun & hak akses Admin, Staf, dan LPK"
    override val searchHint = "Cari nama atau email"
    override val modul = "Manajemen Pengguna"
    override val canAdd: Boolean get() = true

    private val roles = listOf(SessionManager.ROLE_ADMIN, SessionManager.ROLE_STAF, SessionManager.ROLE_LPK)

    override val filterOptions = listOf(
        "Semua" to null,
        "Admin" to "admin",
        "Staf" to "staf",
        "LPK" to "lpk",
        "Menunggu Aktivasi" to "nonaktif"
    )

    override fun matchesFilter(o: JSONObject, filter: String) =
        if (filter == "nonaktif") o.optString("status") == "nonaktif"
        else o.optString("role").equals(filter, ignoreCase = true)

    // Kolom password sengaja TIDAK diambil agar tidak tampil di aplikasi
    override fun endpoint() = "users?select=id,nama,email,role,status,last_login,created_at&order=id.asc"

    override fun toRow(o: JSONObject): CardRow {
        val nama = Fmt.str(o, "nama")
        val isSelf = o.optInt("id") == session.userId
        return CardRow(
            id = o.optInt("id"),
            title = if (isSelf) "$nama (Anda)" else nama,
            subtitle = Fmt.str(o, "email"),
            status = o.optString("role", "staf"),
            meta1 = SessionManager.labelOf(o.optString("role")),
            meta2 = "Login terakhir: ${Fmt.waktu(Fmt.str(o, "last_login")).let { if (it == "-") "belum pernah" else it }}",
            initials = CardRowAdapter.initialsOf(nama),
            verifikasi = o.optString("status", "aktif"),
            source = o
        )
    }

    override fun onAddClick() = showForm(null)

    override fun onRowClick(row: CardRow) {
        val o = row.source
        val nama = Fmt.str(o, "nama")
        val isSelf = row.id == session.userId
        val aktif = o.optString("status") == "aktif"
        val options = mutableListOf<Pair<String, () -> Unit>>()

        options.add("Ubah data & hak akses" to { showForm(o) })
        if (!isSelf) {
            if (aktif) {
                options.add("Nonaktifkan akun" to { setStatus(row.id, nama, "nonaktif") })
            } else {
                options.add("Aktifkan akun" to { setStatus(row.id, nama, "aktif") })
            }
            options.add("Hapus akun" to {
                confirmDelete(nama) {
                    runAction(AktivitasLogger.HAPUS, "Menghapus akun: $nama", "Akun dihapus") {
                        SupabaseHelper.delete("users?id=eq.${row.id}")
                    }
                }
            })
        }
        showOptions(nama, options)
    }

    private fun setStatus(id: Int, nama: String, status: String) {
        val label = if (status == "aktif") "Mengaktifkan" else "Menonaktifkan"
        runAction(AktivitasLogger.UBAH, "$label akun: $nama", "Akun $nama kini $status") {
            SupabaseHelper.patch("users?id=eq.$id", JSONObject().put("status", status))
        }
    }

    private fun showForm(o: JSONObject?) {
        val isEdit = o != null
        val isSelf = o?.optInt("id") == session.userId
        val fields = mutableListOf(
            Field.text("nama", "Nama Lengkap", o?.let { Fmt.str(it, "nama") } ?: "", required = true),
            Field.email("email", "Email", o?.let { Fmt.str(it, "email") } ?: "", required = true)
        )
        // Admin tidak boleh mengubah role/status dirinya sendiri (agar tidak terkunci)
        if (!isSelf) {
            fields.add(Field.select("role", "Role / Hak Akses", roles, o?.optString("role") ?: SessionManager.ROLE_STAF))
            fields.add(Field.select("status", "Status Akun", listOf("aktif", "nonaktif"), o?.optString("status") ?: "aktif"))
        }
        fields.add(
            if (isEdit) Field.password("password", "Password Baru (kosongkan jika tidak diubah)", required = false)
            else Field.password("password", "Password")
        )

        FormDialog.show(this, if (isEdit) "Ubah Pengguna" else "Tambah Pengguna", fields) { v ->
            val json = JSONObject().apply {
                put("nama", v["nama"])
                put("email", v["email"]!!.lowercase())
                v["role"]?.let { put("role", it) }
                v["status"]?.let { put("status", it) }
                if (!v["password"].isNullOrBlank()) put("password", v["password"])
            }
            if (isEdit) {
                runAction(AktivitasLogger.UBAH, "Mengubah akun: ${v["nama"]} (${v["role"] ?: "admin"})", "Data pengguna diperbarui") {
                    SupabaseHelper.patch("users?id=eq.${o!!.optInt("id")}", json)
                }
                if (isSelf) session.updateNama(v["nama"]!!)
            } else {
                runAction(AktivitasLogger.TAMBAH, "Membuat akun: ${v["nama"]} (${v["role"]})", "Pengguna baru ditambahkan") {
                    SupabaseHelper.post("users", json)
                }
            }
        }
    }
}
