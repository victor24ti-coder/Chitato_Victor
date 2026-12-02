package com.example.vtr_chitato

import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.vtr_chitato.adapter.CardRowAdapter
import com.example.vtr_chitato.databinding.ActivityTabListBinding
import com.example.vtr_chitato.model.CardRow
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.session.requireRole
import com.example.vtr_chitato.util.Fmt
import com.example.vtr_chitato.util.StatusBadge
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * BasePengajuanActivity — kerangka halaman bertab (TabLayout) untuk data yang
 * melalui proses verifikasi: Pelatihan, Pemagangan, dan Sertifikasi.
 * Dipakai oleh [VerifikasiDataActivity] (Admin/Staf) & [StatusDataSayaActivity] (LPK).
 */
abstract class BasePengajuanActivity : AppCompatActivity() {

    /** Konfigurasi satu tab */
    data class TabConfig(
        val label: String,
        val table: String,
        val modul: String,
        val titleKey: String,
        val iconRes: Int,
        val subtitle: (JSONObject) -> String
    )

    protected lateinit var binding: ActivityTabListBinding
    protected lateinit var session: SessionManager
    /** false jika halaman ditutup oleh RoleGuard sebelum layout dibuat */
    protected val isReady: Boolean get() = ::binding.isInitialized
    private val adapter = CardRowAdapter { onRowClick(it) }
    private val data = mutableMapOf<String, List<JSONObject>>()
    private var selectedTab = 0

    protected val tabs = listOf(
        TabConfig("Pelatihan", "pelatihan", "Pelatihan", "nama_pelatihan", R.drawable.ic_book) {
            "${Fmt.str(it, "jenis_pelatihan")} • ${Fmt.str(it, "jurusan")} • Kuota ${it.optInt("kuota")}"
        },
        TabConfig("Pemagangan", "pemagangan", "Pemagangan", "judul", R.drawable.ic_briefcase) {
            "${Fmt.str(it, "perusahaan")} • Kuota ${it.optInt("kuota")}"
        },
        TabConfig("Sertifikasi", "sertifikasi", "Sertifikasi", "nama_peserta", R.drawable.ic_cert) {
            "${Fmt.str(it, "nama_pelatihan")} • ${StatusBadge.label(it.optString("hasil"))}"
        }
    )

    abstract val pageTitle: String
    abstract val pageSubtitle: String
    abstract val allowedRoles: Set<String>
    abstract val emptyText: String
    /** Filter PostgREST untuk setiap tab, misal "status_verifikasi=eq.menunggu" */
    abstract fun filterQuery(): String
    abstract fun onRowClick(row: CardRow)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!requireRole(this, session, allowedRoles)) return

        binding = ActivityTabListBinding.inflate(layoutInflater)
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
        binding.tvEmpty.text = emptyText
        binding.rvList.layoutManager = LinearLayoutManager(this)
        binding.rvList.adapter = adapter

        selectedTab = savedInstanceState?.getInt(KEY_TAB) ?: 0
        tabs.forEach { binding.tabLayout.addTab(binding.tabLayout.newTab().setText(it.label)) }
        binding.tabLayout.getTabAt(selectedTab)?.select()
        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                selectedTab = tab.position
                render()
            }
            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized) loadAll()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, selectedTab)
    }

    /** Memuat ketiga tabel secara paralel (async) agar jumlah di tiap tab langsung tampil */
    protected fun loadAll() {
        binding.progressBar.visibility = View.VISIBLE
        lifecycleScope.launch {
            val jobs = tabs.associate { t ->
                t.table to async { SupabaseHelper.get("${t.table}?select=*&${filterQuery()}&order=id.desc") }
            }
            var gagal = false
            jobs.forEach { (table, job) ->
                val result = job.await()
                data[table] = result.getOrNull()?.let { arr -> (0 until arr.length()).map { arr.getJSONObject(it) } } ?: emptyList()
                if (result.isFailure) gagal = true
            }
            binding.progressBar.visibility = View.GONE
            tabs.forEachIndexed { i, t ->
                binding.tabLayout.getTabAt(i)?.text = "${t.label} (${data[t.table]?.size ?: 0})"
            }
            if (gagal) Toast.makeText(this@BasePengajuanActivity, "Sebagian data gagal dimuat. Periksa koneksi.", Toast.LENGTH_SHORT).show()
            render()
        }
    }

    private fun render() {
        val tab = tabs[selectedTab]
        val rows = (data[tab.table] ?: emptyList()).map { o ->
            CardRow(
                id = o.optInt("id"),
                title = Fmt.str(o, tab.titleKey),
                subtitle = tab.subtitle(o),
                status = o.optString("status_verifikasi", "disetujui"),
                meta1 = tab.label,
                meta2 = "Diajukan ${Fmt.waktu(Fmt.str(o, "created_at"))}",
                iconRes = tab.iconRes,
                source = o.put("_table", tab.table).put("_modul", tab.modul)
            )
        }
        adapter.submitList(rows)
        binding.tvResultInfo.text = "${rows.size} data ${tab.label.lowercase()}"
        binding.emptyState.visibility = if (rows.isEmpty() && binding.progressBar.visibility != View.VISIBLE) View.VISIBLE else View.GONE
    }

    // ── Helper untuk subclass ────────────────────────────────────────────────

    protected fun showDetail(row: CardRow, extraButtons: (AlertDialog.Builder) -> Unit = {}) {
        val hidden = setOf("id", "created_by", "lpk_id", "_table", "_modul")
        val text = row.source.keys().asSequence()
            .filter { it !in hidden && !row.source.isNull(it) }
            .joinToString("\n") { key ->
                val label = key.replace("_", " ").replaceFirstChar { it.uppercase() }
                val raw = row.source.optString(key)
                val value = if (key == "created_at") Fmt.waktu(raw) else if (key.startsWith("tanggal") || key.startsWith("periode")) Fmt.tanggal(raw) else raw
                "• $label: $value"
            }
        val builder = AlertDialog.Builder(this).setTitle(row.title).setMessage(text)
        extraButtons(builder)
        builder.setNeutralButton("Tutup", null).show()
    }

    protected fun updateVerifikasi(row: CardRow, status: String) {
        val table = row.source.optString("_table")
        val modul = row.source.optString("_modul")
        lifecycleScope.launch {
            SupabaseHelper.patch("$table?id=eq.${row.id}", JSONObject().put("status_verifikasi", status))
                .onSuccess {
                    val aksi = if (status == "disetujui") "Menyetujui" else "Menolak"
                    AktivitasLogger.log(this@BasePengajuanActivity, AktivitasLogger.VERIFIKASI, modul, "$aksi $modul: ${row.title}")
                    Toast.makeText(this@BasePengajuanActivity, "Data ${row.title} $status", Toast.LENGTH_SHORT).show()
                    loadAll()
                }
                .onFailure { Toast.makeText(this@BasePengajuanActivity, "Gagal: ${it.localizedMessage}", Toast.LENGTH_LONG).show() }
        }
    }

    protected fun deletePengajuan(row: CardRow) {
        val table = row.source.optString("_table")
        val modul = row.source.optString("_modul")
        AlertDialog.Builder(this)
            .setTitle("Tarik Pengajuan")
            .setMessage("Hapus pengajuan \"${row.title}\"?")
            .setPositiveButton("Hapus") { _, _ ->
                lifecycleScope.launch {
                    SupabaseHelper.delete("$table?id=eq.${row.id}").onSuccess {
                        AktivitasLogger.log(this@BasePengajuanActivity, AktivitasLogger.HAPUS, modul, "Menarik pengajuan: ${row.title}")
                        Toast.makeText(this@BasePengajuanActivity, "Pengajuan ditarik", Toast.LENGTH_SHORT).show()
                        loadAll()
                    }.onFailure { Toast.makeText(this@BasePengajuanActivity, "Gagal: ${it.localizedMessage}", Toast.LENGTH_LONG).show() }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        private const val KEY_TAB = "selected_tab"
    }
}
