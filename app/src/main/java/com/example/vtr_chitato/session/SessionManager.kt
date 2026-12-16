package com.example.vtr_chitato.session

import android.content.Context

/**
 * SessionManager — satu pintu untuk membaca/menulis sesi login di SharedPreferences.
 * Menyimpan id, nama, email, dan role user yang didapat dari tabel `users` Supabase.
 *
 * Role yang dikenal:
 *  - admin : akses penuh + manajemen pengguna & statistik
 *  - staf  : input/edit data, verifikasi, ekspor laporan, riwayat aktivitas
 *  - lpk   : input data pelatihan/pemagangan/sertifikasi & pantau status verifikasi
 */
class SessionManager(context: Context) {

    private val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    val isLogin: Boolean get() = sp.getBoolean(KEY_IS_LOGIN, false)
    val userId: Int get() = sp.getInt(KEY_USER_ID, 0)
    val nama: String get() = sp.getString(KEY_NAMA, "Pengguna") ?: "Pengguna"
    val email: String get() = sp.getString(KEY_EMAIL, "") ?: ""
    val role: String get() = (sp.getString(KEY_ROLE, ROLE_STAF) ?: ROLE_STAF).lowercase()

    /** Lokasi foto profil di Supabase Storage (bucket `avatar`); null = belum ada foto */
    val fotoPath: String? get() = sp.getString(KEY_FOTO, null)

    fun setFoto(path: String?) {
        sp.edit().putString(KEY_FOTO, path?.takeIf { it.isNotBlank() && it != "null" }).apply()
    }

    val isAdmin: Boolean get() = role == ROLE_ADMIN
    val isStaf: Boolean get() = role == ROLE_STAF
    val isLpk: Boolean get() = role == ROLE_LPK

    /** Admin & Staf adalah pegawai internal Disnaker */
    val isInternal: Boolean get() = isAdmin || isStaf

    /** Apakah pernah login dengan akun Supabase (syarat login biometrik) */
    val hasSavedAccount: Boolean get() = userId > 0

    val roleLabel: String get() = labelOf(role)

    fun saveLogin(id: Int, nama: String, email: String, role: String) {
        sp.edit()
            .putBoolean(KEY_IS_LOGIN, true)
            .putInt(KEY_USER_ID, id)
            .putString(KEY_NAMA, nama)
            .putString(KEY_EMAIL, email)
            .putString(KEY_ROLE, role.lowercase())
            .apply()
    }

    fun updateNama(nama: String) {
        sp.edit().putString(KEY_NAMA, nama).apply()
    }

    /** Biometrik: aktifkan kembali sesi dari akun yang tersimpan */
    fun resumeSession() {
        sp.edit().putBoolean(KEY_IS_LOGIN, true).apply()
    }

    /**
     * Logout hanya mematikan flag sesi. Data akun tetap disimpan agar
     * login biometrik masih bisa dipakai pada login berikutnya.
     */
    fun logout() {
        sp.edit().putBoolean(KEY_IS_LOGIN, false).apply()
    }

    companion object {
        const val PREF_NAME = "user_pref"
        private const val KEY_IS_LOGIN = "isLogin"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_NAMA = "user_nama"
        private const val KEY_EMAIL = "user_email"
        private const val KEY_ROLE = "user_role"
        private const val KEY_FOTO = "user_foto"

        const val ROLE_ADMIN = "admin"
        const val ROLE_STAF = "staf"
        const val ROLE_LPK = "lpk"

        fun labelOf(role: String): String = when (role.lowercase()) {
            ROLE_ADMIN -> "Admin Disnaker"
            ROLE_LPK -> "Mitra LPK"
            else -> "Staf Disnaker"
        }
    }
}
