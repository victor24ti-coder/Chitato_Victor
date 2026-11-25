package com.example.vtr_chitato

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.databinding.ActivityDetailPelatihanBinding
import com.example.vtr_chitato.network.SupabaseHelper
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * DetailPelatihanActivity — Menampilkan detail pelatihan serta aksi UPDATE & DELETE ke Supabase.
 */
class DetailPelatihanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailPelatihanBinding
    private var pelatihanId: Int = 1
    private var pelatihanNama: String = "Pelatihan"
    private var pelatihanLpk: String = ""
    private var pelatihanPeserta: Int = 20
    private var pelatihanStatus: String = "Berjalan"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailPelatihanBinding.inflate(layoutInflater)
        setContentView(binding.root)

        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Ambil data dari Intent
        pelatihanId = intent.getIntExtra("pelatihan_id", 1)
        pelatihanNama = intent.getStringExtra("pelatihan_nama") ?: "Pelatihan Las Karbit"
        pelatihanLpk = intent.getStringExtra("pelatihan_lpk") ?: "LPK Mitra Karya"
        pelatihanPeserta = intent.getIntExtra("pelatihan_peserta", 20)
        pelatihanStatus = intent.getStringExtra("pelatihan_status") ?: "Berjalan"

        // Setup Toolbar
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = getString(R.string.title_detail_pelatihan)
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
        }
        binding.toolbar.navigationIcon?.setTint(
            ContextCompat.getColor(this, R.color.nav_icon_ghost)
        )
        binding.toolbar.setNavigationOnClickListener { finish() }

        updateUI()
        applyRolePermissions()

        // ══════════════════════════════════════════════════════════════════
        // DELETE: Hapus Data Pelatihan dari Supabase
        // ══════════════════════════════════════════════════════════════════
        binding.btnHapus.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Konfirmasi Hapus")
                .setMessage("Apakah Anda yakin ingin menghapus data '$pelatihanNama' dari database Supabase?")
                .setPositiveButton("Hapus") { _, _ ->
                    lifecycleScope.launch {
                        val result = SupabaseHelper.delete("pelatihan?id=eq.$pelatihanId")
                        result.onSuccess {
                            Toast.makeText(this@DetailPelatihanActivity, "Data pelatihan berhasil dihapus dari Supabase!", Toast.LENGTH_SHORT).show()
                            finish()
                        }.onFailure { err ->
                            Toast.makeText(this@DetailPelatihanActivity, "Gagal menghapus: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                            finish()
                        }
                    }
                }
                .setNegativeButton("Batal", null)
                .show()
        }

        // ══════════════════════════════════════════════════════════════════
        // UPDATE: Edit Data Pelatihan ke Supabase
        // ══════════════════════════════════════════════════════════════════
        binding.btnEdit.setOnClickListener {
            showDialogEditPelatihan()
        }
    }

    private fun updateUI() {
        binding.tvDetailTitle.text = pelatihanNama
    }

    private fun applyRolePermissions() {
        val sp = getSharedPreferences("user_pref", MODE_PRIVATE)
        val role = sp.getString("user_role", "staf")?.lowercase() ?: "staf"
        when (role) {
            "admin" -> {
                binding.btnEdit.visibility = android.view.View.VISIBLE
                binding.btnHapus.visibility = android.view.View.VISIBLE
            }
            "staf" -> {
                binding.btnEdit.visibility = android.view.View.VISIBLE
                binding.btnHapus.visibility = android.view.View.GONE
            }
            else -> { // lpk
                binding.bottomBar.visibility = android.view.View.GONE
            }
        }
    }

    private fun showDialogEditPelatihan() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_form_pelatihan, null)
        val etNama = dialogView.findViewById<EditText>(R.id.etNamaPelatihan)
        val etJurusan = dialogView.findViewById<EditText>(R.id.etJurusan)
        val etKuota = dialogView.findViewById<EditText>(R.id.etKuota)
        val rgStatus = dialogView.findViewById<RadioGroup>(R.id.rgStatus)
        val rbSelesai = dialogView.findViewById<RadioButton>(R.id.rbSelesai)
        val rbAktif = dialogView.findViewById<RadioButton>(R.id.rbAktif)

        etNama.setText(pelatihanNama)
        etJurusan.setText(pelatihanLpk)
        etKuota.setText(pelatihanPeserta.toString())
        if (pelatihanStatus.equals("Selesai", ignoreCase = true)) {
            rbSelesai.isChecked = true
        } else {
            rbAktif.isChecked = true
        }

        AlertDialog.Builder(this)
            .setTitle("Edit Program Pelatihan")
            .setView(dialogView)
            .setPositiveButton("Update Supabase") { _, _ ->
                val newNama = etNama.text.toString().trim()
                val newKuota = etKuota.text.toString().toIntOrNull() ?: pelatihanPeserta
                val newStatus = if (rgStatus.checkedRadioButtonId == R.id.rbSelesai) "selesai" else "aktif"

                if (newNama.isEmpty()) {
                    Toast.makeText(this, "Nama tidak boleh kosong!", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                lifecycleScope.launch {
                    val updateJson = JSONObject().apply {
                        put("nama_pelatihan", newNama)
                        put("kuota", newKuota)
                        put("status", newStatus)
                    }

                    val result = SupabaseHelper.patch("pelatihan?id=eq.$pelatihanId", updateJson)
                    result.onSuccess {
                        pelatihanNama = newNama
                        pelatihanPeserta = newKuota
                        pelatihanStatus = if (newStatus == "aktif") "Berjalan" else "Selesai"
                        updateUI()
                        Toast.makeText(this@DetailPelatihanActivity, "Data pelatihan berhasil diperbarui di Supabase!", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        Toast.makeText(this@DetailPelatihanActivity, "Info Update: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
