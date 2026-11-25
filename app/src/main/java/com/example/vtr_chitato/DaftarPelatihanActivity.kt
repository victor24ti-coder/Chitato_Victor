package com.example.vtr_chitato

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.vtr_chitato.adapter.PelatihanRvAdapter
import com.example.vtr_chitato.databinding.ActivityDaftarPelatihanBinding
import com.example.vtr_chitato.model.PelatihanItem
import com.example.vtr_chitato.network.SupabaseHelper
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * DaftarPelatihanActivity — Menampilkan data pelatihan dari Supabase (READ & CREATE).
 */
class DaftarPelatihanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDaftarPelatihanBinding
    private val pelatihanList = mutableListOf<PelatihanItem>()
    private lateinit var adapter: PelatihanRvAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDaftarPelatihanBinding.inflate(layoutInflater)
        setContentView(binding.root)

        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Setup Toolbar
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = getString(R.string.title_daftar_pelatihan)
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
        }
        binding.toolbar.navigationIcon?.setTint(
            ContextCompat.getColor(this, R.color.nav_icon_ghost)
        )
        binding.toolbar.setNavigationOnClickListener { finish() }

        // Setup RecyclerView
        adapter = PelatihanRvAdapter(this, pelatihanList) { item ->
            val intent = Intent(this, DetailPelatihanActivity::class.java).apply {
                putExtra("pelatihan_id", item.id)
                putExtra("pelatihan_nama", item.nama)
                putExtra("pelatihan_lpk", item.lpk)
                putExtra("pelatihan_peserta", item.peserta)
                putExtra("pelatihan_tanggal", item.tanggal)
                putExtra("pelatihan_status", item.status)
            }
            startActivity(intent)
        }

        binding.rvPelatihan.apply {
            layoutManager = LinearLayoutManager(this@DaftarPelatihanActivity)
            this.adapter = this@DaftarPelatihanActivity.adapter
        }

        // FAB Tambah Pelatihan (CREATE)
        binding.fabAdd.setOnClickListener {
            showDialogTambahPelatihan()
        }

        // Navigasi bawah
        binding.navBeranda.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        // Ambil data terbaru dari Supabase setiap kali halaman aktif (READ)
        fetchPelatihanFromSupabase()
    }

    /**
     * READ: Mengambil data pelatihan dari Supabase tabel 'pelatihan'
     */
    private fun fetchPelatihanFromSupabase() {
        lifecycleScope.launch {
            val result = SupabaseHelper.get("pelatihan?select=*&order=id.desc")
            result.onSuccess { jsonArray ->
                pelatihanList.clear()
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    val id = obj.optInt("id", i + 1)
                    val nama = obj.optString("nama_pelatihan", "Pelatihan Tanpa Nama")
                    val jenis = obj.optString("jenis_pelatihan", "APBD")
                    val jurusan = obj.optString("jurusan", "Teknik")
                    val kuota = obj.optInt("kuota", 20)
                    val statusDb = obj.optString("status", "aktif")
                    val statusUi = if (statusDb.equals("aktif", ignoreCase = true) || statusDb.equals("berjalan", ignoreCase = true)) "Berjalan" else "Selesai"
                    val tglMulai = obj.optString("tanggal_mulai", "2026-06-01")

                    pelatihanList.add(
                        PelatihanItem(
                            id = id,
                            nama = nama,
                            lpk = "$jenis • $jurusan",
                            peserta = kuota,
                            tanggal = "Mulai: $tglMulai",
                            status = statusUi,
                            iconResId = R.drawable.ic_book
                        )
                    )
                }
                adapter.notifyDataSetChanged()
            }.onFailure {
                // Fallback ke data dummy lokal jika offline
                if (pelatihanList.isEmpty()) {
                    loadFallbackDummyData()
                }
            }
        }
    }

    /**
     * CREATE: Dialog Form Tambah Pelatihan Baru ke Supabase
     */
    private fun showDialogTambahPelatihan() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_form_pelatihan, null)
        val etNama = dialogView.findViewById<EditText>(R.id.etNamaPelatihan)
        val etJurusan = dialogView.findViewById<EditText>(R.id.etJurusan)
        val etKuota = dialogView.findViewById<EditText>(R.id.etKuota)
        val etTanggal = dialogView.findViewById<EditText>(R.id.etTanggalMulai)
        val rgStatus = dialogView.findViewById<RadioGroup>(R.id.rgStatus)

        AlertDialog.Builder(this)
            .setTitle("Tambah Program Pelatihan")
            .setView(dialogView)
            .setPositiveButton("Simpan ke Supabase") { _, _ ->
                val nama = etNama.text.toString().trim()
                val jurusan = etJurusan.text.toString().trim().ifEmpty { "Teknik Umum" }
                val kuota = etKuota.text.toString().toIntOrNull() ?: 20
                val tanggal = etTanggal.text.toString().trim().ifEmpty { "2026-07-01" }
                val status = if (rgStatus.checkedRadioButtonId == R.id.rbSelesai) "selesai" else "aktif"

                if (nama.isEmpty()) {
                    Toast.makeText(this, "Nama pelatihan harus diisi!", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                lifecycleScope.launch {
                    val newPelatihan = JSONObject().apply {
                        put("nama_pelatihan", nama)
                        put("jenis_pelatihan", "APBD")
                        put("jurusan", jurusan)
                        put("kuota", kuota)
                        put("status", status)
                        put("tanggal_mulai", tanggal)
                        put("deskripsi", "Pelatihan resmi Disnaker Provinsi Riau")
                    }

                    val postResult = SupabaseHelper.post("pelatihan", newPelatihan)
                    postResult.onSuccess {
                        Toast.makeText(this@DaftarPelatihanActivity, "Berhasil menambah pelatihan ke Supabase!", Toast.LENGTH_SHORT).show()
                        fetchPelatihanFromSupabase()
                    }.onFailure { err ->
                        Toast.makeText(this@DaftarPelatihanActivity, "Gagal: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun loadFallbackDummyData() {
        pelatihanList.clear()
        pelatihanList.addAll(
            listOf(
                PelatihanItem(1, "Pelatihan Pemrograman Web Laravel", "APBD • Teknik Informasi", 20, "Mulai: 2026-06-01", "Berjalan", R.drawable.ic_book),
                PelatihanItem(2, "Pelatihan Montir Sepeda Motor", "APBN • Teknik Otomotif", 15, "Mulai: 2026-05-01", "Selesai", R.drawable.ic_briefcase),
                PelatihanItem(3, "Pelatihan Android Development", "APBD • Teknik Informatika", 25, "Mulai: 2026-07-01", "Berjalan", R.drawable.ic_cert)
            )
        )
        adapter.notifyDataSetChanged()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
