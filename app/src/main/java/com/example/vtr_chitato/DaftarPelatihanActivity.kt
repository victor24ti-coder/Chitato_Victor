package com.example.vtr_chitato

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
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
import com.example.vtr_chitato.adapter.PelatihanRvAdapter
import com.example.vtr_chitato.databinding.ActivityDaftarPelatihanBinding
import com.example.vtr_chitato.databinding.BottomSheetFilterPelatihanBinding
import com.example.vtr_chitato.model.PelatihanItem
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.util.FormDialog
import com.example.vtr_chitato.util.FormDialog.Field
import com.example.vtr_chitato.util.Fmt
import com.example.vtr_chitato.viewmodel.PelatihanViewModel
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * DaftarPelatihanActivity — Daftar program pelatihan (READ & CREATE ke Supabase).
 *
 * - Pencarian langsung (nama pelatihan, jurusan, LPK)
 * - Chip filter tahun + Bottom Sheet filter lengkap (Tahun, Status, Jenis, LPK)
 * - State (data & filter) disimpan di [PelatihanViewModel]
 * - Admin/Staf menambah pelatihan langsung; LPK mengajukan (menunggu verifikasi)
 */
class DaftarPelatihanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDaftarPelatihanBinding
    private lateinit var session: SessionManager
    private val viewModel: PelatihanViewModel by viewModels()

    private val pelatihanList = mutableListOf<PelatihanItem>()
    private lateinit var adapter: PelatihanRvAdapter
    private var chipTahunDibuat = emptyList<String>()

    private val jenisList = listOf("APBD", "APBN", "Mandiri")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDaftarPelatihanBinding.inflate(layoutInflater)
        setContentView(binding.root)
        session = SessionManager(this)

        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = getString(R.string.title_daftar_pelatihan)
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
        }
        binding.toolbar.navigationIcon?.setTint(ContextCompat.getColor(this, R.color.nav_icon_ghost))
        binding.toolbar.setNavigationOnClickListener { finish() }

        // RecyclerView (Pertemuan 11) — klik item membuka detail
        adapter = PelatihanRvAdapter(this, pelatihanList) { item ->
            startActivity(Intent(this, DetailPelatihanActivity::class.java).putExtra("pelatihan_id", item.id))
        }
        binding.rvPelatihan.layoutManager = LinearLayoutManager(this)
        binding.rvPelatihan.adapter = adapter

        binding.etSearch.doAfterTextChanged { viewModel.setQuery(it.toString().trim()) }
        binding.btnFilter.setOnClickListener { showFilterBottomSheet() }

        // Semua role boleh input; data dari LPK akan berstatus "menunggu"
        binding.fabAdd.setOnClickListener { showFormTambah() }

        // Navigasi bawah → kembali ke BaseActivity pada tab terkait
        binding.navBeranda.setOnClickListener { finish() }
        binding.navArsip.setOnClickListener { openBaseTab(R.id.nav_arsip) }
        binding.navProfil.setOnClickListener { openBaseTab(R.id.nav_profile) }

        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        // Ambil data terbaru setiap kali halaman aktif (misal setelah edit di halaman detail)
        viewModel.load(endpoint())
    }

    /** LPK hanya melihat pelatihan yang sudah disetujui + pengajuannya sendiri */
    private fun endpoint(): String {
        val scope = if (session.isLpk) "&or=(status_verifikasi.eq.disetujui,created_by.eq.${session.userId})" else ""
        return "pelatihan?select=*&order=id.desc$scope"
    }

    private fun observeViewModel() {
        viewModel.loading.observe(this) { loading ->
            binding.progressBar.visibility = if (loading && pelatihanList.isEmpty()) View.VISIBLE else View.GONE
        }
        viewModel.items.observe(this) { items ->
            binding.tvSubtitle.text = "${items.size} program pelatihan"
            buildChipTahun()
        }
        viewModel.error.observe(this) { err ->
            if (err != null) Toast.makeText(this, "Gagal memuat data. Periksa koneksi internet.", Toast.LENGTH_SHORT).show()
        }
        viewModel.filter.observe(this) { f ->
            binding.tvFilterCount.visibility = if (f.activeCount > 0) View.VISIBLE else View.GONE
            binding.tvFilterCount.text = f.activeCount.toString()
        }
        viewModel.visible.observe(this) { list ->
            val lpkMap = viewModel.lpk.value.orEmpty()
            pelatihanList.clear()
            pelatihanList.addAll(list.map { toItem(it, lpkMap) })
            adapter.notifyDataSetChanged()
            binding.tvResultInfo.text = "Menampilkan ${list.size} pelatihan"
            binding.tvEmpty.visibility =
                if (list.isEmpty() && viewModel.loading.value != true) View.VISIBLE else View.GONE
        }
    }

    private fun toItem(o: JSONObject, lpkMap: Map<Int, String>): PelatihanItem {
        val verif = o.optString("status_verifikasi", "disetujui")
        val status = when {
            verif == "menunggu" -> "Menunggu"
            verif == "ditolak" -> "Ditolak"
            o.optString("status").equals("selesai", ignoreCase = true) -> "Selesai"
            else -> "Berjalan"
        }
        val lpkNama = lpkMap[o.optInt("lpk_id")] ?: o.optString("jenis_pelatihan")
        return PelatihanItem(
            id = o.optInt("id"),
            nama = Fmt.str(o, "nama_pelatihan"),
            lpk = "$lpkNama • ${Fmt.str(o, "jurusan")}",
            peserta = o.optInt("kuota"),
            tanggal = Fmt.periode(Fmt.str(o, "tanggal_mulai"), Fmt.str(o, "tanggal_selesai")),
            status = status,
            iconResId = R.drawable.ic_book
        )
    }

    /** Chip: "Semua" + tahun-tahun yang ada di data */
    private fun buildChipTahun() {
        val tahun = viewModel.tahunTersedia().take(4)
        if (tahun == chipTahunDibuat) return
        chipTahunDibuat = tahun
        binding.chipGroupTahun.removeAllViews()
        val aktif = viewModel.filter.value?.tahun
        (listOf<String?>(null) + tahun).forEach { t ->
            val chip = layoutInflater.inflate(R.layout.view_filter_chip, binding.chipGroupTahun, false) as Chip
            chip.id = View.generateViewId()
            chip.text = t ?: "Semua"
            chip.isChecked = t == aktif
            chip.setOnCheckedChangeListener { _, checked -> if (checked) viewModel.setTahun(t) }
            binding.chipGroupTahun.addView(chip)
        }
    }

    /** Bottom Sheet filter lengkap (desain Figma "Filter Pelatihan") */
    private fun showFilterBottomSheet() {
        val sheet = BottomSheetDialog(this)
        val b = BottomSheetFilterPelatihanBinding.inflate(layoutInflater)
        sheet.setContentView(b.root)

        val current = viewModel.filter.value ?: PelatihanViewModel.Filter()
        val tahunOpt = listOf<String?>(null) + viewModel.tahunTersedia()
        val statusOpt = listOf<String?>(null, "aktif", "selesai")
        val jenisOpt = listOf<String?>(null) + jenisList
        val lpkEntries = viewModel.lpk.value.orEmpty().entries.toList()
        val lpkOpt = listOf<Int?>(null) + lpkEntries.map { it.key }

        fun <T> Spinner.setup(options: List<T?>, labels: List<String>, selected: T?) {
            adapter = ArrayAdapter(this@DaftarPelatihanActivity, android.R.layout.simple_spinner_dropdown_item, labels)
            setSelection(options.indexOf(selected).coerceAtLeast(0))
        }
        b.spTahun.setup(tahunOpt, listOf("Semua") + viewModel.tahunTersedia(), current.tahun)
        b.spStatus.setup(statusOpt, listOf("Semua", "Berjalan", "Selesai"), current.status)
        b.spJenis.setup(jenisOpt, listOf("Semua jenis pelatihan") + jenisList, current.jenis)
        b.spLpk.setup(lpkOpt, listOf("Semua lembaga pelatihan") + lpkEntries.map { it.value }, current.lpkId)

        fun selectedFilter() = PelatihanViewModel.Filter(
            query = current.query,
            tahun = tahunOpt[b.spTahun.selectedItemPosition],
            status = statusOpt[b.spStatus.selectedItemPosition],
            jenis = jenisOpt[b.spJenis.selectedItemPosition],
            lpkId = lpkOpt[b.spLpk.selectedItemPosition]
        )

        // Jumlah hasil diperbarui langsung setiap pilihan berubah
        val updateCount = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                b.tvMatchCount.text = "${viewModel.countFor(selectedFilter())} pelatihan sesuai dengan filter ini"
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        listOf(b.spTahun, b.spStatus, b.spJenis, b.spLpk).forEach { it.onItemSelectedListener = updateCount }

        b.btnClose.setOnClickListener { sheet.dismiss() }
        b.btnReset.setOnClickListener {
            viewModel.resetFilter()
            chipTahunDibuat = emptyList()
            buildChipTahun()
            sheet.dismiss()
        }
        b.btnTerapkan.setOnClickListener {
            viewModel.applyFilter(selectedFilter())
            chipTahunDibuat = emptyList()
            buildChipTahun()
            sheet.dismiss()
        }
        sheet.show()
    }

    /** CREATE: form tambah pelatihan (komponen FormDialog) */
    private fun showFormTambah() {
        val lpkEntries = viewModel.lpk.value.orEmpty().entries.toList()
        val ownLpk = viewModel.lpkIdOfUser(session.userId)
        if (session.isLpk && ownLpk == null) {
            Toast.makeText(this, "Akun Anda belum terhubung ke data LPK. Hubungi Admin.", Toast.LENGTH_LONG).show()
            return
        }

        val fields = mutableListOf(
            Field.text("nama_pelatihan", "Nama Pelatihan", hint = "Contoh: Pelatihan Teknisi Las", required = true),
            Field.select("jenis_pelatihan", "Jenis Pelatihan", jenisList, "APBD"),
            Field.text("jurusan", "Jurusan / Kejuruan", hint = "Contoh: Teknik Las"),
            Field.number("kuota", "Kuota Peserta", "20", required = true),
            Field.date("tanggal_mulai", "Tanggal Mulai", required = true),
            Field.date("tanggal_selesai", "Tanggal Selesai"),
            Field.multiline("deskripsi", "Deskripsi", hint = "Tujuan & materi pelatihan")
        )
        // Admin/Staf memilih LPK pelaksana; LPK otomatis memakai lembaganya sendiri
        if (!session.isLpk && lpkEntries.isNotEmpty()) {
            fields.add(2, Field.select("lpk", "LPK Pelaksana", lpkEntries.map { it.value }, lpkEntries.first().value))
        }

        FormDialog.show(this, if (session.isLpk) "Ajukan Pelatihan" else "Tambah Program Pelatihan", fields) { v ->
            val lpkId = if (session.isLpk) ownLpk else lpkEntries.firstOrNull { it.value == v["lpk"] }?.key
            val json = JSONObject().apply {
                put("nama_pelatihan", v["nama_pelatihan"])
                put("jenis_pelatihan", v["jenis_pelatihan"])
                put("jurusan", v["jurusan"]!!.ifBlank { "Umum" })
                put("kuota", v["kuota"]?.toIntOrNull() ?: 20)
                put("tanggal_mulai", v["tanggal_mulai"])
                put("tanggal_selesai", v["tanggal_selesai"].takeUnless { it.isNullOrBlank() } ?: JSONObject.NULL)
                put("deskripsi", v["deskripsi"]!!.ifBlank { "Pelatihan resmi Disnaker Provinsi Riau" })
                put("status", "aktif")
                put("lpk_id", lpkId ?: JSONObject.NULL)
                put("status_verifikasi", if (session.isLpk) "menunggu" else "disetujui")
                put("created_by", session.userId)
            }
            lifecycleScope.launch {
                SupabaseHelper.post("pelatihan", json)
                    .onSuccess {
                        val pesan = if (session.isLpk) "Pengajuan terkirim, menunggu verifikasi Disnaker" else "Pelatihan berhasil ditambahkan"
                        Toast.makeText(this@DaftarPelatihanActivity, pesan, Toast.LENGTH_SHORT).show()
                        AktivitasLogger.log(this@DaftarPelatihanActivity, AktivitasLogger.TAMBAH, "Pelatihan", "Menambah pelatihan: ${v["nama_pelatihan"]}")
                        viewModel.load(endpoint())
                    }
                    .onFailure { err ->
                        Toast.makeText(this@DaftarPelatihanActivity, "Gagal: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
            }
        }
    }

    private fun openBaseTab(menuId: Int) {
        startActivity(
            Intent(this, BaseActivity::class.java)
                .putExtra(BaseActivity.EXTRA_TAB, menuId)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
        finish()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
