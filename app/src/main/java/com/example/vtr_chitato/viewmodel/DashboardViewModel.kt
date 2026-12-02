package com.example.vtr_chitato.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.util.Fmt
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * DashboardViewModel — mengambil ringkasan monitoring untuk Dashboard sesuai role.
 *  - Admin/Staf : total pelatihan, peserta, penempatan kerja, serapan alumni,
 *                 jumlah data LPK yang menunggu verifikasi
 *  - LPK        : jumlah data miliknya per status verifikasi
 * Data disimpan di LiveData sehingga tidak di-request ulang saat rotasi layar.
 */
class DashboardViewModel : ViewModel() {

    data class Stat(val value: String, val label: String)

    data class DashboardData(
        val stats: List<Stat>,
        val aktivitas: List<JSONObject>,
        /** label → nilai untuk pie chart */
        val chart: List<Pair<String, Float>>,
        val chartTitle: String,
        val chartSubtitle: String,
        val pending: Int
    )

    private val _data = MutableLiveData<DashboardData?>(null)
    val data: LiveData<DashboardData?> = _data

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private var loadedFor: Int? = null

    fun load(userId: Int, isInternal: Boolean, isAdmin: Boolean, force: Boolean = false) {
        if (!force && loadedFor == userId && _data.value != null) return
        loadedFor = userId
        _loading.value = true
        viewModelScope.launch {
            val aktivitasScope = if (isAdmin) "" else "&user_id=eq.$userId"
            val aktivitasJob = async { SupabaseHelper.get("aktivitas?select=*&order=created_at.desc&limit=3$aktivitasScope") }

            val result = if (isInternal) loadInternal() else loadLpk(userId)
            val aktivitas = aktivitasJob.await().getOrNull().toList()
            _data.value = result.copy(aktivitas = aktivitas)
            _loading.value = false
        }
    }

    private suspend fun loadInternal(): DashboardData = kotlinx.coroutines.coroutineScope {
        val pelatihan = async { SupabaseHelper.count("pelatihan", "status_verifikasi=eq.disetujui") }
        val peserta = async { SupabaseHelper.count("peserta") }
        val lowongan = async { SupabaseHelper.get("lowongan?select=terisi") }
        val alumni = async { SupabaseHelper.get("alumni?select=status") }
        val pending = listOf("pelatihan", "pemagangan", "sertifikasi").map { t ->
            async { SupabaseHelper.count(t, "status_verifikasi=eq.menunggu") }
        }

        val penempatan = lowongan.await().getOrNull().toList().sumOf { it.optInt("terisi") }
        val alumniList = alumni.await().getOrNull().toList()
        val bekerja = alumniList.count { it.optString("status") == "bekerja" }
        val wirausaha = alumniList.count { it.optString("status") == "wirausaha" }
        val belum = alumniList.size - bekerja - wirausaha
        val serapan = if (alumniList.isEmpty()) 0 else (bekerja + wirausaha) * 100 / alumniList.size

        DashboardData(
            stats = listOf(
                Stat(Fmt.angka(pelatihan.await()), "Total Pelatihan"),
                Stat(Fmt.angka(peserta.await()), "Total Peserta"),
                Stat(Fmt.angka(penempatan), "Penempatan Kerja"),
                Stat("$serapan%", "Serapan Alumni")
            ),
            aktivitas = emptyList(),
            chart = listOf("Bekerja" to bekerja.toFloat(), "Wirausaha" to wirausaha.toFloat(), "Belum Bekerja" to belum.toFloat()),
            chartTitle = "Statistik Tracer Study Alumni",
            chartSubtitle = "Status penyerapan ${Fmt.angka(alumniList.size)} alumni pelatihan",
            pending = pending.sumOf { it.await() }
        )
    }

    private suspend fun loadLpk(userId: Int): DashboardData = kotlinx.coroutines.coroutineScope {
        val jobs = listOf("pelatihan", "pemagangan", "sertifikasi").map { t ->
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
            pending = menunggu
        )
    }

    private fun JSONArray?.toList(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
}
