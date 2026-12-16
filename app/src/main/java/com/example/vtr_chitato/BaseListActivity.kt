package com.example.vtr_chitato

import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.vtr_chitato.adapter.CardRowAdapter
import com.example.vtr_chitato.databinding.ActivityListCrudBinding
import com.example.vtr_chitato.model.CardRow
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.session.requireRole
import com.example.vtr_chitato.viewmodel.DataListViewModel
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * BaseListActivity — kerangka halaman daftar + CRUD yang dipakai ulang.
 *
 * Subclass cukup menentukan:
 *  - [endpoint]  : query Supabase untuk mengambil data
 *  - [toRow]     : cara menampilkan satu JSON menjadi kartu
 *  - [onRowClick]/[onAddClick] : aksi sesuai role (lihat/ubah/hapus/tambah)
 *
 * Pencarian, chip filter, loading, empty state, dan state saat rotasi layar
 * (lewat [DataListViewModel]) sudah ditangani di sini.
 */
abstract class BaseListActivity : AppCompatActivity() {

    protected lateinit var binding: ActivityListCrudBinding
    protected lateinit var session: SessionManager
    protected val viewModel: DataListViewModel by viewModels()
    private val adapter = CardRowAdapter { onRowClick(it) }

    abstract val pageTitle: String
    abstract val pageSubtitle: String
    abstract val searchHint: String
    /** Nama modul untuk riwayat aktivitas, misal "Pemagangan" */
    abstract val modul: String
    abstract fun endpoint(): String
    abstract fun toRow(o: JSONObject): CardRow
    abstract fun onRowClick(row: CardRow)

    /** Chip filter: label → nilai filter (null = "Semua") */
    open val filterOptions: List<Pair<String, String?>> = emptyList()
    open fun matchesFilter(o: JSONObject, filter: String): Boolean =
        o.optString("status").equals(filter, ignoreCase = true)

    open val canAdd: Boolean get() = session.isInternal
    open fun onAddClick() {}
    open val emptyText: String = "Belum ada data"

    /** Role yang boleh membuka halaman ini (null = semua role) */
    open val allowedRoles: Set<String>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!requireRole(this, session, allowedRoles)) return

        binding = ActivityListCrudBinding.inflate(layoutInflater)
        setContentView(binding.root)

        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = pageTitle
            setDisplayHomeAsUpEnabled(true)
        }
        binding.toolbar.navigationIcon?.setTint(ContextCompat.getColor(this, R.color.nav_icon_ghost))
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.tvPageTitle.text = pageTitle
        binding.tvPageSubtitle.text = pageSubtitle
        binding.etSearch.hint = searchHint
        binding.tvEmpty.text = emptyText

        binding.rvList.layoutManager = LinearLayoutManager(this)
        binding.rvList.adapter = adapter

        binding.etSearch.doAfterTextChanged { viewModel.setQuery(it.toString().trim()) }
        setupChips()

        binding.fabAdd.visibility = if (canAdd) View.VISIBLE else View.GONE
        binding.fabAdd.setOnClickListener { onAddClick() }

        viewModel.state.observe(this) { render(it) }
        viewModel.load(endpoint())
    }

    private fun setupChips() {
        if (filterOptions.isEmpty()) {
            binding.chipScroll.visibility = View.GONE
            return
        }
        val selected = viewModel.state.value?.filter
        filterOptions.forEach { (label, value) ->
            val chip = layoutInflater.inflate(R.layout.view_filter_chip, binding.chipGroupFilter, false) as Chip
            chip.text = label
            chip.id = View.generateViewId()
            chip.isChecked = value == selected
            chip.setOnCheckedChangeListener { _, checked -> if (checked) viewModel.setFilter(value) }
            binding.chipGroupFilter.addView(chip)
        }
    }

    private fun render(state: DataListViewModel.ListState) {
        binding.progressBar.visibility = if (state.loading && !state.loaded) View.VISIBLE else View.GONE

        val rows = state.items
            .filter { o -> state.filter == null || matchesFilter(o, state.filter) }
            .map { toRow(it) }
            .filter { r ->
                state.query.isEmpty() || listOf(r.title, r.subtitle, r.meta1, r.meta2, r.status)
                    .any { it.contains(state.query, ignoreCase = true) }
            }
        adapter.submitList(rows)

        binding.tvResultInfo.text = when {
            state.loading && !state.loaded -> "Memuat data..."
            state.error != null -> "Gagal memuat data. Periksa koneksi internet."
            else -> "Menampilkan ${rows.size} dari ${state.items.size} data"
        }
        binding.emptyState.visibility =
            if (state.loaded && rows.isEmpty()) View.VISIBLE else View.GONE
        if (state.error != null && state.items.isEmpty()) {
            binding.tvEmpty.text = "Data belum bisa dimuat.\nPastikan tabel sudah dibuat di Supabase."
        } else {
            binding.tvEmpty.text = emptyText
        }
    }

    /** Muat ulang data dari Supabase (setelah tambah/ubah/hapus) */
    protected fun reload() = viewModel.load(endpoint(), force = true)

    // ── Helper untuk subclass ────────────────────────────────────────────────

    /** Status verifikasi awal: data dari LPK harus diverifikasi Admin dulu */
    protected fun verifikasiAwal(): String = if (session.isLpk) "menunggu" else "disetujui"

    /** LPK hanya melihat data yang sudah disetujui + data miliknya sendiri */
    protected fun lpkScope(): String =
        if (session.isLpk) "&or=(status_verifikasi.eq.disetujui,created_by.eq.${session.userId})" else ""

    /** Data milik LPK ini sendiri yang belum disetujui (masih boleh diubah/dihapus olehnya) */
    protected fun isOwnPending(o: JSONObject): Boolean =
        session.isLpk && o.optInt("created_by") == session.userId &&
            !o.optString("status_verifikasi", "disetujui").equals("disetujui", ignoreCase = true)

    /** Hak akses (RBAC): Admin & Staf boleh ubah; LPK hanya data miliknya yang belum disetujui */
    protected fun canEdit(o: JSONObject): Boolean = session.isInternal || isOwnPending(o)

    /** Hak akses (RBAC): hanya Admin boleh hapus; LPK boleh menarik data miliknya yang belum disetujui */
    protected fun canDelete(o: JSONObject): Boolean = session.isAdmin || isOwnPending(o)

    /** Hanya Admin yang memverifikasi data kiriman LPK berstatus "menunggu" (SKPL UC11) */
    protected fun canVerify(o: JSONObject): Boolean =
        session.isAdmin && o.optString("status_verifikasi", "disetujui").equals("menunggu", ignoreCase = true)

    /** Menambahkan aksi Setujui / Tolak ke daftar opsi jika user boleh memverifikasi */
    protected fun MutableList<Pair<String, () -> Unit>>.addVerifyOptions(table: String, o: JSONObject, nama: String) {
        if (!canVerify(o)) return
        val id = o.optInt("id")
        add("Setujui data" to {
            runAction(AktivitasLogger.VERIFIKASI, "Menyetujui: $nama", "Data disetujui") {
                com.example.vtr_chitato.network.SupabaseHelper.patch("$table?id=eq.$id", JSONObject().put("status_verifikasi", "disetujui"))
            }
        })
        add("Tolak data" to {
            runAction(AktivitasLogger.VERIFIKASI, "Menolak: $nama", "Data ditolak") {
                com.example.vtr_chitato.network.SupabaseHelper.patch("$table?id=eq.$id", JSONObject().put("status_verifikasi", "ditolak"))
            }
        })
    }

    protected fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    /** Menjalankan aksi ke Supabase lalu menampilkan pesan, mencatat aktivitas, dan refresh. */
    protected fun runAction(
        aksi: String,
        keterangan: String,
        successMessage: String,
        call: suspend () -> Result<*>
    ) {
        lifecycleScope.launch {
            call().onSuccess {
                toast(successMessage)
                AktivitasLogger.log(this@BaseListActivity, aksi, modul, keterangan)
                reload()
            }.onFailure { err ->
                Toast.makeText(this@BaseListActivity, "Gagal: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    /** Dialog pilihan aksi. Hanya aksi yang diizinkan role yang dikirim oleh subclass. */
    protected fun showOptions(title: String, options: List<Pair<String, () -> Unit>>) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(options.map { it.first }.toTypedArray()) { _, which -> options[which].second() }
            .show()
    }

    protected fun confirmDelete(nama: String, onConfirm: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Data")
            .setMessage("Yakin ingin menghapus \"$nama\"? Data yang dihapus tidak dapat dikembalikan.")
            .setPositiveButton("Hapus") { _, _ -> onConfirm() }
            .setNegativeButton("Batal", null)
            .show()
    }

    /** Dialog detail sederhana: daftar label → nilai */
    protected fun showDetail(title: String, rows: List<Pair<String, String>>) {
        val text = rows.joinToString("\n\n") { (k, v) -> "$k\n${v.ifBlank { "-" }}" }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(text)
            .setPositiveButton("Tutup", null)
            .show()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
