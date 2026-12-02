package com.example.vtr_chitato.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vtr_chitato.network.SupabaseHelper
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * DataListViewModel — State Management untuk halaman daftar (MVVM).
 *
 * Menyimpan data hasil Supabase, kata kunci pencarian, dan filter aktif di dalam
 * ViewModel sehingga:
 *  - data tidak hilang & tidak di-request ulang saat layar diputar (rotasi),
 *  - UI cukup "mengamati" (observe) [state] lalu menggambar ulang.
 */
class DataListViewModel : ViewModel() {

    data class ListState(
        val items: List<JSONObject> = emptyList(),
        val query: String = "",
        val filter: String? = null,
        val loading: Boolean = false,
        val error: String? = null,
        val loaded: Boolean = false
    )

    private val _state = MutableLiveData(ListState())
    val state: LiveData<ListState> = _state

    private val current get() = _state.value ?: ListState()

    /** Muat data dari Supabase. [force] = true untuk refresh setelah tambah/ubah/hapus. */
    fun load(endpoint: String, force: Boolean = false) {
        if (current.loaded && !force) return
        _state.value = current.copy(loading = true, error = null)
        viewModelScope.launch {
            SupabaseHelper.get(endpoint)
                .onSuccess { arr ->
                    val list = (0 until arr.length()).map { arr.getJSONObject(it) }
                    _state.value = current.copy(items = list, loading = false, loaded = true)
                }
                .onFailure { err ->
                    _state.value = current.copy(loading = false, loaded = true, error = err.message ?: "Gagal memuat data")
                }
        }
    }

    fun setQuery(query: String) {
        if (query != current.query) _state.value = current.copy(query = query)
    }

    fun setFilter(filter: String?) {
        if (filter != current.filter) _state.value = current.copy(filter = filter)
    }
}
