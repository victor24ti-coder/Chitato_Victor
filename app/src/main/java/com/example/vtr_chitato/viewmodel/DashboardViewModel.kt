package com.example.vtr_chitato.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vtr_chitato.R
import com.example.vtr_chitato.model.Modul
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.util.Fmt
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * DashboardViewModel — ringkasan Beranda yang berbeda untuk setiap role (sesuai SKPL §3.1):
 *  - Admin : dashboard monitoring data ketenagakerjaan (pelatihan, peserta, penempatan,
 *            alumni bekerja) + monitoring LPK, sertifikasi, pemagangan, job fair
 *            + antrean verifikasi data LPK + grafik pengguna per role
 *  - Staf  : ringkasan data ketenagakerjaan seperti desain Figma + grafik tracer study
 *  - LPK   : status data yang diinput lembaganya + grafik status verifikasi
 * Data disimpan di LiveData sehingga tidak di-request ulang saat rotasi layar.
 */
class DashboardViewModel : ViewModel() {

    data class Stat(val value: String, val label: String, val iconRes: Int)

    /** Angka kecil di kartu "Monitoring Data" (khusus Admin); [modul] = menu yang dibuka saat diketuk */
    data class Monitor(val value: String, val label: String, val modul: String)

    /** Satu data LPK yang menunggu verifikasi */
    data class TindakLanjut(val judul: String, val modul: String, val waktu: String)

    data class DashboardData(
        /** 4 kartu statistik; kartu ke-4 ditampilkan menonjol (maroon) seperti desain Figma */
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
        /** null = kartu "Monitoring Data" tidak ditampilkan */
        val monitoring: List<Monitor>? = null,
        /** null = bagian "Perlu Ditindaklanjuti" tidak ditampilkan */
        val tindakLanjut: List<TindakLanjut>? = null
    )

    /** Ringkasan data ketenagakerjaan yang dipakai Admin & Staf */
    private data class Ringkasan(
        val stats: List<Stat>,
        val bekerja: Int,
        val wirausaha: Int,
        val belum: Int,
        val serapan: Int,
        val totalAlumni: Int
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
                else -> loadStaf()
            }
            _data.value = result.copy(aktivitas = aktivitasJob.await().getOrNull().toList())
        }
    }

    /** Total pelatihan, peserta, penempatan kerja (realisasi job fair), dan persentase alumni bekerja */
    private suspend fun loadRingkasan(): Ringkasan = coroutineScope {
        val pelatihan = async { SupabaseHelper.count("pelatihan", "status_verifikasi=eq.disetujui") }
        val peserta = async { SupabaseHelper.count("peserta") }
        val lowongan = async { SupabaseHelper.get("lowongan?select=terisi") }
        val alumni = async { SupabaseHelper.get("alumni?select=status") }

        val penempatan = lowongan.await().getOrNull().toList().sumOf { it.optInt("terisi") }
        val alumniList = alumni.await().getOrNull().toList()
        val bekerja = alumniList.count { it.optString("status") == "bekerja" }
        val wirausaha = alumniList.count { it.optString("status") == "wirausaha" }
        val belum = alumniList.size - bekerja - wirausaha
        val serapan = if (alumniList.isEmpty()) 0 else (bekerja + wirausaha) * 100 / alumniList.size

        Ringkasan(
            stats = listOf(
                Stat(Fmt.angka(pelatihan.await()), "Total Pelatihan", R.drawable.ic_book),
                Stat(Fmt.angka(peserta.await()), "Total Peserta", R.drawable.ic_people),
                Stat(Fmt.angka(penempatan), "Penempatan Kerja", R.drawable.ic_briefcase),
                Stat("$serapan%", "Alumni Bekerja", R.drawable.ic_trending_up)
            ),
            bekerja = bekerja, wirausaha = wirausaha, belum = belum,
            serapan = serapan, totalAlumni = alumniList.size
        )
    }

    private suspend fun loadAdmin(): DashboardData = coroutineScope {
        val ringkasan = async { loadRingkasan() }
        val users = async { SupabaseHelper.get("users?select=role,status") }
        val lpk = async { SupabaseHelper.count("lpk", "status_aktif=eq.1") }
        val sertifikat = async { SupabaseHelper.count("sertifikasi", "status_verifikasi=eq.disetujui") }
        val magang = async { SupabaseHelper.count("pemagangan", "status_verifikasi=eq.disetujui") }
        val lowongan = async { SupabaseHelper.count("lowongan") }
        val antrian = TABEL_PENGAJUAN.map { t ->
            async { t to SupabaseHelper.get("$t?select=*&status_verifikasi=eq.menunggu&order=id.desc").getOrNull().toList() }
        }

        val semua = users.await().getOrNull().toList()
        val nonaktif = semua.count { it.optString("status") != "aktif" }
        fun jumlahRole(r: String) = semua.count { it.optString("role").equals(r, ignoreCase = true) }.toFloat()

        val pengajuan = antrian.flatMap { job ->
            val (tabel, list) = job.await()
            list.map { o ->
                val judul = when (tabel) {
                    "pelatihan" -> Fmt.str(o, "nama_pelatihan")
                    "pemagangan" -> Fmt.str(o, "judul")
                    else -> "Sertifikat ${Fmt.str(o, "nama_peserta")}"
                }
                TindakLanjut(judul, tabel.replaceFirstChar { it.uppercase() }, Fmt.str(o, "created_at"))
            }
        }.sortedByDescending { it.waktu }

        DashboardData(
            stats = ringkasan.await().stats,
            aktivitas = emptyList(),
            chart = listOf(
                "Admin" to jumlahRole(SessionManager.ROLE_ADMIN),
                "Staf" to jumlahRole(SessionManager.ROLE_STAF),
                "LPK" to jumlahRole(SessionManager.ROLE_LPK)
            ),
            chartTitle = "Pengguna per Role",
            chartSubtitle = "Komposisi ${Fmt.angka(semua.size)} akun SIMANDAT",
            chartCenter = "${semua.size}\nAkun",
            pending = pengajuan.size,
            akunMenunggu = nonaktif,
            monitoring = listOf(
                Monitor(Fmt.angka(lpk.await()), "LPK Mitra", Modul.LPK),
                Monitor(Fmt.angka(sertifikat.await()), "Sertifikat", Modul.SERTIFIKASI),
                Monitor(Fmt.angka(magang.await()), "Pemagangan", Modul.PEMAGANGAN),
                Monitor(Fmt.angka(lowongan.await()), "Lowongan", Modul.JOBFAIR)
            ),
            tindakLanjut = pengajuan.take(3)
        )
    }

    private suspend fun loadStaf(): DashboardData {
        val r = loadRingkasan()
        return DashboardData(
            stats = r.stats,
            aktivitas = emptyList(),
            chart = listOf("Bekerja" to r.bekerja.toFloat(), "Wirausaha" to r.wirausaha.toFloat(), "Belum Bekerja" to r.belum.toFloat()),
            chartTitle = "Statistik Tracer Study Alumni",
            chartSubtitle = "Status penyerapan ${Fmt.angka(r.totalAlumni)} alumni pelatihan",
            chartCenter = "${r.serapan}%\nTerserap",
            pending = 0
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
                Stat(Fmt.angka(semua.size), "Data Diinput", R.drawable.ic_folder),
                Stat(Fmt.angka(menunggu), "Menunggu Verifikasi", R.drawable.ic_calendar),
                Stat(Fmt.angka(ditolak), "Ditolak", R.drawable.ic_shield),
                Stat(Fmt.angka(disetujui), "Disetujui", R.drawable.ic_cert)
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
