package com.example.vtr_chitato

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.databinding.ActivityLpkBinding
import com.example.vtr_chitato.model.LpkItem
import com.example.vtr_chitato.network.SupabaseHelper
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * LpkActivity — Menampilkan data LPK serta operasi CRUD (Create, Read, Update, Delete) ke Supabase.
 */
class LpkActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLpkBinding
    private val lpkList = mutableListOf<LpkItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLpkBinding.inflate(layoutInflater)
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
            title = "Data Lembaga Pelatihan Kerja"
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
        }
        binding.toolbar.navigationIcon?.setTint(
            ContextCompat.getColor(this, R.color.nav_icon_ghost)
        )
        binding.toolbar.setNavigationOnClickListener { finish() }

        // CREATE: FAB Tambah LPK Baru (sembunyikan jika role LPK)
        val userRole = getSharedPreferences("user_pref", MODE_PRIVATE)
            .getString("user_role", "staf")?.lowercase() ?: "staf"
        if (userRole == "lpk") {
            binding.fabAddLpk.visibility = android.view.View.GONE
        }

        binding.fabAddLpk.setOnClickListener {
            showDialogTambahLpk()
        }

        fetchLpkFromSupabase()
    }

    /**
     * READ: Mengambil data LPK dari Supabase tabel 'lpk'
     */
    private fun fetchLpkFromSupabase() {
        lifecycleScope.launch {
            val result = SupabaseHelper.get("lpk?select=*&order=id.desc")
            result.onSuccess { jsonArray ->
                lpkList.clear()
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    val id = obj.optInt("id", i + 1)
                    val nama = obj.optString("nama_lpk", "LPK Tanpa Nama")
                    val kejuruan = obj.optString("bidang_keahlian", "Teknik Umum")
                    val alamat = obj.optString("alamat", "Pekanbaru, Riau")
                    val kontak = obj.optString("kontak", "-")
                    val statusAktif = obj.optInt("status_aktif", 1)

                    lpkList.add(
                        LpkItem(
                            id = id,
                            namaLpk = nama,
                            kejuruan = kejuruan,
                            akreditasi = if (statusAktif == 1) "Akreditasi A" else "Akreditasi B",
                            alamat = alamat,
                            jumlahSiswa = 60,
                            statusVerifikasi = "Terverifikasi"
                        )
                    )
                }
                renderLpkViews()
            }.onFailure {
                if (lpkList.isEmpty()) {
                    loadFallbackDummyData()
                }
            }
        }
    }

    private fun renderLpkViews() {
        binding.llLpkContainer.removeAllViews()

        for (item in lpkList) {
            val itemView = LayoutInflater.from(this).inflate(R.layout.item_pelatihan_rv, binding.llLpkContainer, false)

            val tvNama = itemView.findViewById<TextView>(R.id.tvNamaPelatihan)
            val tvLpk = itemView.findViewById<TextView>(R.id.tvLpk)
            val tvPeserta = itemView.findViewById<TextView>(R.id.tvPeserta)
            val tvTanggal = itemView.findViewById<TextView>(R.id.tvTanggal)
            val tvStatus = itemView.findViewById<TextView>(R.id.tvStatus)

            tvNama.text = item.namaLpk
            tvLpk.text = "Kejuruan: ${item.kejuruan}"
            tvPeserta.text = "${item.jumlahSiswa} Siswa Aktif"
            tvTanggal.text = item.alamat
            tvStatus.text = item.akreditasi

            if (item.akreditasi == "Akreditasi A") {
                tvStatus.setBackgroundResource(R.drawable.bg_badge_completed)
                tvStatus.setTextColor(getColor(R.color.badge_completed_text))
            } else {
                tvStatus.setBackgroundResource(R.drawable.bg_badge_running)
                tvStatus.setTextColor(getColor(R.color.badge_running_text))
            }

            // Klik item: opsi Detail, UPDATE, atau DELETE
            itemView.setOnClickListener {
                showDialogOptionLpk(item)
            }

            binding.llLpkContainer.addView(itemView)
        }
    }

    /**
     * Menu Pilihan Opsi untuk item LPK berdasarkan Role (RBAC)
     */
    private fun showDialogOptionLpk(item: LpkItem) {
        val userRole = getSharedPreferences("user_pref", MODE_PRIVATE)
            .getString("user_role", "staf")?.lowercase() ?: "staf"

        when (userRole) {
            "admin" -> {
                val options = arrayOf("Ubah Data LPK (Update)", "Hapus LPK (Delete)", "Lihat Detail")
                AlertDialog.Builder(this)
                    .setTitle(item.namaLpk)
                    .setItems(options) { _, which ->
                        when (which) {
                            0 -> showDialogEditLpk(item)
                            1 -> confirmDeleteLpk(item)
                            2 -> Toast.makeText(this, "${item.namaLpk}\n${item.kejuruan}\n${item.alamat}", Toast.LENGTH_LONG).show()
                        }
                    }
                    .show()
            }
            "staf" -> {
                val options = arrayOf("Ubah Data LPK (Update)", "Lihat Detail")
                AlertDialog.Builder(this)
                    .setTitle(item.namaLpk)
                    .setItems(options) { _, which ->
                        when (which) {
                            0 -> showDialogEditLpk(item)
                            1 -> Toast.makeText(this, "${item.namaLpk}\n${item.kejuruan}\n${item.alamat}", Toast.LENGTH_LONG).show()
                        }
                    }
                    .show()
            }
            else -> { // lpk
                Toast.makeText(this, "${item.namaLpk}\n${item.kejuruan}\n${item.alamat}", Toast.LENGTH_LONG).show()
            }
        }
    }

    /**
     * CREATE: Form Input Tambah LPK ke Supabase
     */
    private fun showDialogTambahLpk() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_form_lpk, null)
        val etNama = dialogView.findViewById<EditText>(R.id.etNamaLpk)
        val etKeahlian = dialogView.findViewById<EditText>(R.id.etBidangKeahlian)
        val etAlamat = dialogView.findViewById<EditText>(R.id.etAlamatLpk)
        val etKontak = dialogView.findViewById<EditText>(R.id.etKontakLpk)

        AlertDialog.Builder(this)
            .setTitle("Tambah LPK Mitra Baru")
            .setView(dialogView)
            .setPositiveButton("Simpan ke Supabase") { _, _ ->
                val nama = etNama.text.toString().trim()
                val keahlian = etKeahlian.text.toString().trim()
                val alamat = etAlamat.text.toString().trim()
                val kontak = etKontak.text.toString().trim()

                if (nama.isEmpty()) {
                    Toast.makeText(this, "Nama LPK harus diisi!", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                lifecycleScope.launch {
                    val lpkJson = JSONObject().apply {
                        put("nama_lpk", nama)
                        put("bidang_keahlian", keahlian.ifEmpty { "Teknik Umum" })
                        put("alamat", alamat.ifEmpty { "Pekanbaru, Riau" })
                        put("kontak", kontak.ifEmpty { "08123456789" })
                        put("email", "info@lpkriau.com")
                        put("status_aktif", 1)
                    }

                    val result = SupabaseHelper.post("lpk", lpkJson)
                    result.onSuccess {
                        Toast.makeText(this@LpkActivity, "Berhasil menambah LPK ke Supabase!", Toast.LENGTH_SHORT).show()
                        fetchLpkFromSupabase()
                    }.onFailure { err ->
                        Toast.makeText(this@LpkActivity, "Gagal: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    /**
     * UPDATE: Form Edit LPK ke Supabase
     */
    private fun showDialogEditLpk(item: LpkItem) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_form_lpk, null)
        val etNama = dialogView.findViewById<EditText>(R.id.etNamaLpk)
        val etKeahlian = dialogView.findViewById<EditText>(R.id.etBidangKeahlian)
        val etAlamat = dialogView.findViewById<EditText>(R.id.etAlamatLpk)
        val etKontak = dialogView.findViewById<EditText>(R.id.etKontakLpk)

        etNama.setText(item.namaLpk)
        etKeahlian.setText(item.kejuruan)
        etAlamat.setText(item.alamat)
        etKontak.setText("08123456789")

        AlertDialog.Builder(this)
            .setTitle("Edit Data LPK")
            .setView(dialogView)
            .setPositiveButton("Update Supabase") { _, _ ->
                val newNama = etNama.text.toString().trim()
                val newKeahlian = etKeahlian.text.toString().trim()
                val newAlamat = etAlamat.text.toString().trim()

                if (newNama.isEmpty()) return@setPositiveButton

                lifecycleScope.launch {
                    val updateJson = JSONObject().apply {
                        put("nama_lpk", newNama)
                        put("bidang_keahlian", newKeahlian)
                        put("alamat", newAlamat)
                    }

                    val result = SupabaseHelper.patch("lpk?id=eq.${item.id}", updateJson)
                    result.onSuccess {
                        Toast.makeText(this@LpkActivity, "LPK berhasil diperbarui di Supabase!", Toast.LENGTH_SHORT).show()
                        fetchLpkFromSupabase()
                    }.onFailure { err ->
                        Toast.makeText(this@LpkActivity, "Update: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    /**
     * DELETE: Konfirmasi Hapus LPK dari Supabase
     */
    private fun confirmDeleteLpk(item: LpkItem) {
        AlertDialog.Builder(this)
            .setTitle("Hapus LPK")
            .setMessage("Yakin ingin menghapus ${item.namaLpk} dari Supabase?")
            .setPositiveButton("Hapus") { _, _ ->
                lifecycleScope.launch {
                    val result = SupabaseHelper.delete("lpk?id=eq.${item.id}")
                    result.onSuccess {
                        Toast.makeText(this@LpkActivity, "LPK berhasil dihapus dari Supabase!", Toast.LENGTH_SHORT).show()
                        fetchLpkFromSupabase()
                    }.onFailure { err ->
                        Toast.makeText(this@LpkActivity, "Gagal: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun loadFallbackDummyData() {
        lpkList.clear()
        lpkList.addAll(
            listOf(
                LpkItem(1, "LPK Riau Tech Academy", "Teknik Informasi", "Akreditasi A", "Jl. Sudirman No. 120, Pekanbaru", 120, "Terverifikasi"),
                LpkItem(2, "LPK Otomotif Riau Sejahtera", "Teknik Otomotif", "Akreditasi A", "Jl. Soebrantas No. 45, Pekanbaru", 85, "Terverifikasi")
            )
        )
        renderLpkViews()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
