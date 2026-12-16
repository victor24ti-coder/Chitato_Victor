package com.example.vtr_chitato.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.network.SupabaseHelper.enc
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.util.Fmt
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

/**
 * DashboardViewModel — ringkasan Beranda yang berbeda untuk setiap role:
 *  - Admin : pengawasan sistem (pengguna, akun menunggu aktivasi, data perlu verifikasi,
 *            aktivitas hari ini) + grafik pengguna per role
 *  - Staf  : tugas harian (data perlu diverifikasi, input hari ini, pelatihan aktif,
 *            lowongan dibuka) + daftar "Perlu Ditindaklanjuti" + grafik tracer study
 *  - LPK   : status data yang diinput lembaganya + grafik status verifikasi
 * Data disimpan di LiveData sehingga tidak di-request ulang saat rotasi layar.
 */
class DashboardViewModel : ViewModel() {

    data class Stat(val value: String, val label: String)

    /** Satu data LPK yang menunggu verifikasi */
    data class TindakLanjut(val judul: String, val modul: String, val waktu: String)

    data class DashboardData(
        val stats: List<Stat>,
        val aktivitas: List<JSONObject>,
        /** label → nilai untuk pie chart */
        val chart: List<Pair<String, Float>>,
        val chartTitle: String,
        val chartSubtitle: String,
        val chartCenter: String,
        /** angka di lonceng & menu Verifikasi / Status Data */
        val pending: Int,
        /** angka di menu Pengguna (akun menunggu aktivasi, khusus Admin) */
        val akunMenunggu: Int = 0,
        /** null = bagian "Perlu Ditindaklanjuti" tidak ditampilkan */
        val tindakLanjut: List<TindakLanjut>? = null
    )

    private val _data = MutableLiveData<DashboardData?>(null)
    val data: LiveData<DashboardData?> = _data

    private var loadedFor: Int? = null

    fun load(userId: Int, role: String, force: Boolean = false) {
        if (!force && loadedFor == userId && _data.value != null) return
        loadedFor = userId
        viewModelScope.launch {
            val aktivitasScope = if (role == SessionManager.ROLE_ADMIN) "" else "&user_id=eq.$userId"
            val aktivitasJob = async { SupabaseHelper.get("aktivitas?select=*&order=created_at.desc&limit=3$aktivitasScope") }
            val result = when (role) {
                SessionManager.ROLE_ADMIN -> loadAdmin()
                SessionManager.ROLE_LPK -> loadLpk(userId)
                else -> loadStaf(userId)
            }
            _data.value = result.copy(aktivitas = aktivitasJob.await().getOrNull().toList())
        }
    }

    /** Awal hari ini (waktu HP) dalam format filter PostgREST, contoh: gte.2026-12-16T00%3A00%2B07%3A00 */
    private fun sejakHariIni(): String =
        "gte." + enc(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toOffsetDateTime().toString())

    private suspend fun jumlahMenunggu(): Int = coroutineScope {
        TABEL_PENGAJUAN.map { t -> async { SupabaseHelper.count(t, "status_verifikasi=eq.menunggu") } }.sumOf { it.await() }
    }

    private suspend fun loadAdmin(): DashboardData = coroutineScope {
        val users = async { SupabaseHelper.get("users?select=role,status") }
        val menunggu = async { jumlahMenunggu() }
        val aktivitasHariIni = async { SupabaseHelper.count("aktivitas", "created_at=${sejakHariIni()}") }

        val semua = users.await().getOrNull().toList()
        val nonaktif = semua.count { it.optString("status") != "aktif" }
        fun jumlahRole(r: String) = semua.count { it.optString("role").equals(r, ignoreCase = true) }.toFloat()

        DashboardData(
            stats = listOf(
                Stat(Fmt.angka(semua.size), "Total Pengguna"),
                Stat(Fmt.angka(nonaktif), "Akun Menunggu Aktivasi"),
                Stat(Fmt.angka(menunggu.await()), "Data Perlu Verifikasi"),
                Stat(Fmt.angka(aktivitasHariIni.await()), "Aktivitas Hari Ini")
            ),
            aktivitas = emptyList(),
            chart = listOf(
                "Admin" to jumlahRole(SessionManager.ROLE_ADMIN),
                "Staf" to jumlahRole(SessionManager.ROLE_STAF),
                "LPK" to jumlahRole(SessionManager.ROLE_LPK)
            ),
            chartTitle = "Pengguna per Role",
            chartSubtitle = "Komposisi ${Fmt.angka(semua.size)} akun SIMANDAT",
            chartCenter = "${semua.size}\nAkun",
            pending = menunggu.await(),
            akunMenunggu = nonaktif
        )
    }

    private suspend fun loadStaf(userId: Int): DashboardData = coroutineScope {
        val menunggu = async { jumlahMenunggu() }
        val inputHariIni = async {
            SupabaseHelper.count("aktivitas", "user_id=eq.$userId&aksi=eq.TAMBAH&created_at=${sejakHariIni()}")
        }
        val pelatihanAktif = async { SupabaseHelper.count("pelatihan", "status=eq.aktif&status_verifikasi=eq.disetujui") }
        val lowonganDibuka = async { SupabaseHelper.count("lowongan", "status=eq.dibuka") }
        val alumni = async { SupabaseHelper.get("alumni?select=status") }
        val antrian = TABEL_PENGAJUAN.map { t ->
            async { t to SupabaseHelper.get("$t?select=*&status_verifikasi=eq.menunggu&order=id.desc&limit=5").getOrNull().toList() }
        }

        val alumniList = alumni.await().getOrNull().toList()
        val bekerja = alumniList.count { it.optString("status") == "bekerja" }
        val wirausaha = alumniList.count { it.optString("status") == "wirausaha" }
        val belum = alumniList.size - bekerja - wirausaha
        val serapan = if (alumniList.isEmpty()) 0 else (bekerja + wirausaha) * 100 / alumniList.size

        val tindakLanjut = antrian.flatMap { job ->
            val (tabel, list) = job.await()
            list.map { o ->
                val judul = when (tabel) {
                    "pelatihan" -> Fmt.str(o, "nama_pelatihan")
                    "pemagangan" -> Fmt.str(o, "judul")
                    else -> "Sertifikat ${Fmt.str(o, "nama_peserta")}"
                }
                TindakLanjut(judul, tabel.replaceFirstChar { it.uppercase() }, Fmt.str(o, "created_at"))
            }
        }.sortedByDescending { it.waktu }.take(5)

        DashboardData(
            stats = listOf(
                Stat(Fmt.angka(menunggu.await()), "Perlu Diverifikasi"),
                Stat(Fmt.angka(inputHariIni.await()), "Input Saya Hari Ini"),
                Stat(Fmt.angka(pelatihanAktif.await()), "Pelatihan Aktif"),
                Stat(Fmt.angka(lowonganDibuka.await()), "Lowongan Dibuka")
            ),
            aktivitas = emptyList(),
            chart = listOf("Bekerja" to bekerja.toFloat(), "Wirausaha" to wirausaha.toFloat(), "Belum Bekerja" to belum.toFloat()),
            chartTitle = "Statistik Tracer Study Alumni",
            chartSubtitle = "Status penyerapan ${Fmt.angka(alumniList.size)} alumni pelatihan",
            chartCenter = "$serapan%\nTerserap",
            pending = menunggu.await(),
            tindakLanjut = tindakLanjut
        )
    }

    private suspend fun loadLpk(userId: Int): DashboardData = coroutineScope {
        val jobs = TABEL_PENGAJUAN.map { t ->
            async { SupabaseHelper.get("$t?select=status_verifikasi&created_by=eq.$userId") }
        }
        val semua = jobs.flatMap { it.await().getOrNull().toList() }
        val menunggu = semua.count { it.optString("status_verifikasi") == "menunggu" }
        val disetujui = semua.count { it.optString("status_verifikasi") == "disetujui" }
        val ditolak = semua.count { it.optString("status_verifikasi") == "ditolak" }

        DashboardData(
            stats = listOf(
                Stat(Fmt.angka(semua.size), "Data Diinput"),
                Stat(Fmt.angka(menunggu), "Menunggu Verifikasi"),
                Stat(Fmt.angka(disetujui), "Disetujui"),
                Stat(Fmt.angka(ditolak), "Ditolak")
            ),
            aktivitas = emptyList(),
            chart = listOf("Disetujui" to disetujui.toFloat(), "Menunggu" to menunggu.toFloat(), "Ditolak" to ditolak.toFloat()),
            chartTitle = "Status Data Lembaga Anda",
            chartSubtitle = "Hasil verifikasi data pelatihan, pemagangan & sertifikasi",
            chartCenter = "Status\nData",
            pending = menunggu
        )
    }

    private fun JSONArray?.toList(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

    private companion object {
        val TABEL_PENGAJUAN = listOf("pelatihan", "pemagangan", "sertifikasi")
    }
}
