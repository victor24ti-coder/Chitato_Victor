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
        binding.tvNama.text            = nama
        binding.tvEmail.text           = email
        binding.tvDob.text             = dob
        binding.tvGender.text          = gender
        binding.tvUsername.text        = username
        binding.tvPassword.text        = password
        binding.tvConfirmPassword.text = confirmPassword

        // Tombol Submit – validasi dan insert ke Supabase tabel users
        binding.btnSubmit.setOnClickListener {
            if (nama.isEmpty() || email.isEmpty() || username.isEmpty() || password.isEmpty()) {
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

            lifecycleScope.launch {
                val userJson = JSONObject().apply {
                    put("nama", nama)
                    put("email", email)
                    put("password", password)
                    put("role", "staf")
                    put("status", "aktif")
                }

                val result = SupabaseHelper.post("users", userJson)
                progressDialog.dismiss()

                result.onSuccess {
                    Toast.makeText(this@VerificationActivity, "Registrasi berhasil tersimpan di Supabase!", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this@VerificationActivity, RegistrasiSuksesActivity::class.java))
                    finish()
                }.onFailure { error ->
                    // Jika offline atau error, tetap izinkan fallback dengan notifikasi
                    Toast.makeText(this@VerificationActivity, "Info Supabase: ${error.localizedMessage}", Toast.LENGTH_LONG).show()
                    startActivity(Intent(this@VerificationActivity, RegistrasiSuksesActivity::class.java))
                    finish()
                }
            }
        }

        // Tombol Kembali
        binding.btnBack.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
            finish()
        }
    }
}
