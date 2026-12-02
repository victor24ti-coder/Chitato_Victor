package com.example.vtr_chitato

import android.app.ProgressDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.databinding.ActivityVerificationBinding
import com.example.vtr_chitato.network.SupabaseHelper
import kotlinx.coroutines.launch
import org.json.JSONObject

class VerificationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVerificationBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVerificationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Baca SEMUA data dari SharedPreferences
        val sp              = getSharedPreferences("user_pref", MODE_PRIVATE)
        val nama            = sp.getString("nama", "") ?: ""
        val email           = sp.getString("email", "") ?: ""
        val dob             = sp.getString("tanggal_lahir", "") ?: ""
        val gender          = sp.getString("jenis_kelamin", "") ?: ""
        val username        = sp.getString("username", "") ?: ""
        val password        = sp.getString("password", "") ?: ""
        val confirmPassword = sp.getString("confirm_password", "") ?: ""

        // Tampilkan seluruh isian ke UI
        binding.tvNama.text            = if (nama.isNotEmpty()) nama else "-"
        binding.tvEmail.text           = if (email.isNotEmpty()) email else "-"
        binding.tvDob.text             = if (dob.isNotEmpty()) dob else "-"
        binding.tvGender.text          = if (gender.isNotEmpty()) gender else "-"
        binding.tvUsername.text        = if (username.isNotEmpty()) username else "-"
        binding.tvPassword.text        = if (password.isNotEmpty()) password else "-"
        binding.tvConfirmPassword.text = if (confirmPassword.isNotEmpty()) confirmPassword else "-"

        // 2. Tombol Submit – validasi data dari SP & insert ke Supabase tabel 'users'
        binding.btnSubmit.setOnClickListener {
            if (nama.isEmpty() || username.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Error: Data tidak lengkap!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (password != confirmPassword) {
                Toast.makeText(this, "Error: Password dan Konfirmasi Password tidak cocok!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            val progressDialog = ProgressDialog(this).apply {
                setMessage("Mendaftarkan akun ke Supabase database...")
                setCancelable(false)
                show()
            }

            // Pastikan email tidak kosong untuk constraint UNIQUE NOT NULL di Supabase
            val finalEmail = if (email.isNotBlank()) email else "$username@example.com"

            lifecycleScope.launch {
                // Akun baru selalu role "staf" & status "nonaktif".
                // Admin mengaktifkan / mengubah role-nya lewat halaman Manajemen Pengguna.
                val userJson = JSONObject().apply {
                    put("nama", nama)
                    put("email", finalEmail)
                    put("password", password)
                    put("role", "staf")
                    put("status", "nonaktif")
                }

                val result = SupabaseHelper.post("users", userJson)
                progressDialog.dismiss()

                result.onSuccess {
                    Toast.makeText(
                        this@VerificationActivity,
                        "Registrasi terkirim! Akun aktif setelah disetujui Admin Disnaker.",
                        Toast.LENGTH_LONG
                    ).show()
                    startActivity(Intent(this@VerificationActivity, RegistrasiSuksesActivity::class.java))
                    finish()
                }.onFailure { err ->
                    val pesan = if (err.message?.contains("23505") == true || err.message?.contains("duplicate") == true)
                        "Email $finalEmail sudah terdaftar. Gunakan email lain."
                    else
                        "Registrasi gagal: periksa koneksi internet lalu coba lagi."
                    Toast.makeText(this@VerificationActivity, pesan, Toast.LENGTH_LONG).show()
                }
            }
        }

        // 3. Tombol Kembali – kembali ke Halaman Registrasi (Data di SP tetap ada supaya form terisi ulang)
        binding.btnBack.setOnClickListener {
            val intent = Intent(this, RegisterActivity::class.java)
            startActivity(intent)
            finish()
        }
    }
}