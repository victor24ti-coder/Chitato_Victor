package com.example.vtr_chitato.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vtr_chitato.network.SupabaseHelper
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * PelatihanViewModel — State Management halaman Daftar Pelatihan.
 *
 * Sumber data (pelatihan + daftar LPK) dan kondisi filter disimpan terpisah,
 * lalu digabung oleh MediatorLiveData [visible]. Setiap kali data ATAU filter
 * berubah, daftar yang tampil dihitung ulang secara otomatis.
 */
class PelatihanViewModel : ViewModel() {

    data class Filter(
        val query: String = "",
        val tahun: String? = null,      // "2026"
        val status: String? = null,     // "aktif" | "selesai"
        val jenis: String? = null,      // "APBD" | "APBN" | "Mandiri"
        val lpkId: Int? = null
    ) {
        val activeCount: Int get() = listOfNotNull(tahun, status, jenis, lpkId).size
    }

    private val _items = MutableLiveData<List<JSONObject>>(emptyList())
    val items: LiveData<List<JSONObject>> = _items

    private val _lpk = MutableLiveData<Map<Int, String>>(emptyMap())
    /** id LPK → nama LPK */
    val lpk: LiveData<Map<Int, String>> = _lpk

    /** id LPK → id user pemilik akun LPK (untuk mengetahui LPK milik user yang login) */
    private var lpkOwner: Map<Int, Int> = emptyMap()

    /** id LPK milik user tertentu, null jika user bukan pengelola LPK */
    fun lpkIdOfUser(userId: Int): Int? = lpkOwner.entries.firstOrNull { it.value == userId }?.key

    private val _filter = MutableLiveData(Filter())
    val filter: LiveData<Filter> = _filter

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _error = MutableLiveData<String?>(null)
    val error: LiveData<String?> = _error

    /** Daftar yang tampil = items yang lolos filter */
    val visible = MediatorLiveData<List<JSONObject>>().apply {
        val recompute = { value = apply(_items.value.orEmpty(), _filter.value ?: Filter()) }
        addSource(_items) { recompute() }
        addSource(_filter) { recompute() }
        addSource(_lpk) { recompute() }
    }

    fun load(endpoint: String) {
        _loading.value = true
        viewModelScope.launch {
            val lpkJob = async { SupabaseHelper.get("lpk?select=id,nama_lpk,user_id&order=nama_lpk.asc") }
            val pelatihanResult = SupabaseHelper.get(endpoint)

            lpkJob.await().onSuccess { arr ->
                val rows = (0 until arr.length()).map { arr.getJSONObject(it) }
                lpkOwner = rows.filter { !it.isNull("user_id") }.associate { it.optInt("id") to it.optInt("user_id") }
                _lpk.value = rows.associate { it.optInt("id") to it.optString("nama_lpk") }
            }
            pelatihanResult
                .onSuccess { arr ->
                    _items.value = (0 until arr.length()).map { arr.getJSONObject(it) }
                    _error.value = null
                }
                .onFailure { _error.value = it.message }
            _loading.value = false
        }
    }

    fun setQuery(q: String) = update { it.copy(query = q) }
    fun setTahun(t: String?) = update { it.copy(tahun = t) }
    fun applyFilter(f: Filter) = update { f.copy(query = it.query) }
    fun resetFilter() = update { Filter(query = it.query) }

    /** Hitung berapa data yang cocok dengan filter (untuk teks di Bottom Sheet) */
    fun countFor(f: Filter): Int = apply(_items.value.orEmpty(), f).size

    /** Daftar tahun yang tersedia dari tanggal_mulai, terbaru di depan */
    fun tahunTersedia(): List<String> =
        _items.value.orEmpty().mapNotNull { it.optString("tanggal_mulai").take(4).takeIf { y -> y.length == 4 && y != "null" } }
            .distinct().sortedDescending()

    private fun update(block: (Filter) -> Filter) {
        _filter.value = block(_filter.value ?: Filter())
    }

    private fun apply(list: List<JSONObject>, f: Filter): List<JSONObject> = list.filter { o ->
        val lpkNama = _lpk.value?.get(o.optInt("lpk_id")).orEmpty()
        (f.tahun == null || o.optString("tanggal_mulai").startsWith(f.tahun)) &&
            (f.status == null || o.optString("status").equals(f.status, ignoreCase = true)) &&
            (f.jenis == null || o.optString("jenis_pelatihan").equals(f.jenis, ignoreCase = true)) &&
            (f.lpkId == null || o.optInt("lpk_id") == f.lpkId) &&
            (f.query.isBlank() || listOf(o.optString("nama_pelatihan"), o.optString("jurusan"), lpkNama)
                .any { it.contains(f.query, ignoreCase = true) })
    }
}
