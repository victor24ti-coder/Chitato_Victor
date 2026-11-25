package com.example.vtr_chitato

import android.app.ProgressDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.databinding.ActivityAuthBinding
import com.example.vtr_chitato.network.SupabaseHelper
import kotlinx.coroutines.launch

/**
 * AuthActivity — Login screen dengan dua metode autentikasi:
 * 1. Login manual (username + password) via SharedPreferences
 * 2. Login biometrik (sidik jari / wajah) via AndroidX BiometricPrompt
 *
 * Referensi Biometric:
 * - Android Developers: https://developer.android.com/training/sign-in/biometric-auth
 * - YouTube (Philipp Lackner): https://www.youtube.com/watch?v=_dCRQ9wta-I
 */
class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // --- Periksa apakah perangkat mendukung biometrik ---
        val biometricManager = BiometricManager.from(this)
        val canAuthenticate = biometricManager.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)

        // Tampilkan tombol biometrik hanya jika:
        // (1) Perangkat mendukung biometrik, DAN
        // (2) Sudah ada akun yang tersimpan (sudah pernah register)
        val sp = getSharedPreferences("user_pref", MODE_PRIVATE)
        val hasAccount = sp.getString("username", "").orEmpty().isNotEmpty()

        if (canAuthenticate == BiometricManager.BIOMETRIC_SUCCESS && hasAccount) {
            binding.btnBiometric.visibility = android.view.View.VISIBLE
        } else {
            binding.btnBiometric.visibility = android.view.View.GONE
        }

        // Auto-fill jika Remember Me aktif
        val isRemembered = sp.getBoolean("remember_me", false)
        if (isRemembered) {
            binding.cbRemember.isChecked = true
            binding.etUsername.setText(sp.getString("saved_username", ""))
        }

        // --- Toggle Show / Hide Password ---
        var isPasswordVisible = false
        binding.btnTogglePassword.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            if (isPasswordVisible) {
                binding.etPassword.transformationMethod =
                    android.text.method.HideReturnsTransformationMethod.getInstance()
                binding.btnTogglePassword.setColorFilter(
                    ContextCompat.getColor(this, R.color.brand_primary)
                )
            } else {
                binding.etPassword.transformationMethod =
                    android.text.method.PasswordTransformationMethod.getInstance()
                binding.btnTogglePassword.setColorFilter(
                    ContextCompat.getColor(this, R.color.text_secondary)
                )
            }
            binding.etPassword.setSelection(binding.etPassword.text.length)
        }

        // --- Lupa Kata Sandi ---
        binding.tvForgotPassword.setOnClickListener {
            Toast.makeText(
                this,
                "Silakan hubungi Administrator IT Disnaker Riau untuk reset kata sandi.",
                Toast.LENGTH_LONG
            ).show()
        }

        // --- Tombol Login Manual (Supabase Role-Based + Fallback Lokal) ---
        binding.btnLogin.setOnClickListener {
            val username = binding.etUsername.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()

            if (username.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Email/Username dan kata sandi harus diisi!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val progressDialog = ProgressDialog(this).apply {
                setMessage("Memverifikasi akun & role...")
                setCancelable(false)
                show()
            }

            lifecycleScope.launch {
                val encodedEmail = Uri.encode(username)
                val encodedPass = Uri.encode(password)
                val result = SupabaseHelper.get("users?email=eq.$encodedEmail&password=eq.$encodedPass&select=*")
                progressDialog.dismiss()

                var loginSuccess = false
                var userNama = username
                var userRole = "staf"
                var accountInactive = false

                result.onSuccess { jsonArray ->
                    if (jsonArray.length() > 0) {
                        val userObj = jsonArray.getJSONObject(0)
                        val status = userObj.optString("status", "aktif")
                        if (!status.equals("aktif", ignoreCase = true)) {
                            accountInactive = true
                        } else {
                            loginSuccess = true
                            userNama = userObj.optString("nama", username)
                            userRole = userObj.optString("role", "staf")
                        }
                    }
                }

                if (accountInactive) {
                    Toast.makeText(this@AuthActivity, "Akun Anda berstatus nonaktif. Hubungi Admin Disnaker.", Toast.LENGTH_LONG).show()
                    return@launch
                }

                // Fallback ke verifikasi lokal jika tidak ditemukan di Supabase / offline
                if (!loginSuccess) {
                    val spUsername = sp.getString("username", "") ?: ""
                    val spPassword = sp.getString("password", "") ?: ""
                    val spEmail = sp.getString("email", "") ?: ""

                    val rule1 = username == password
                    val rule2 = (username == spUsername || username == spEmail) && password == spPassword

                    if (rule1 || rule2) {
                        loginSuccess = true
                        userNama = sp.getString("nama", username)?.takeIf { it.isNotBlank() } ?: username
                        userRole = when {
                            username.contains("admin", ignoreCase = true) -> "admin"
                            username.contains("lpk", ignoreCase = true) -> "lpk"
                            else -> "staf"
                        }
                    }
                }

                if (loginSuccess) {
                    val editor = sp.edit()
                    editor.putBoolean("isLogin", true)
                    editor.putString("user_nama", userNama)
                    editor.putString("user_email", username)
                    editor.putString("user_role", userRole)
                    if (binding.cbRemember.isChecked) {
                        editor.putBoolean("remember_me", true)
                        editor.putString("saved_username", username)
                    } else {
                        editor.putBoolean("remember_me", false)
                        editor.remove("saved_username")
                    }
                    editor.apply()

                    val roleLabel = when (userRole.lowercase()) {
                        "admin" -> "Admin Disnaker"
                        "lpk" -> "Mitra LPK"
                        else -> "Staf Disnaker"
                    }
                    Toast.makeText(this@AuthActivity, "Selamat datang, $userNama ($roleLabel)", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this@AuthActivity, BaseActivity::class.java))
                    finish()
                } else {
                    Toast.makeText(this@AuthActivity, "Login gagal! Email/Username atau password salah.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        // --- Tombol Biometrik → tampilkan BiometricPrompt ---
        binding.btnBiometric.setOnClickListener {
            showBiometricPrompt()
        }

        // --- Teks "Daftar" → ke halaman Registrasi ---
        binding.tvDaftar.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    /**
     * Menampilkan BiometricPrompt untuk autentikasi sidik jari / wajah.
     * Menggunakan PromptInfo yang dikonfigurasi dengan judul dan subtitel
     * yang sesuai konteks aplikasi Disnaker.
     */
    private fun showBiometricPrompt() {
        // Executor untuk callback pada main thread
        val executor = ContextCompat.getMainExecutor(this)

        // Callback hasil autentikasi biometrik
        val biometricCallback = object : BiometricPrompt.AuthenticationCallback() {

            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                // Autentikasi berhasil → set isLogin = true dan masuk ke BaseActivity
                getSharedPreferences("user_pref", MODE_PRIVATE)
                    .edit().putBoolean("isLogin", true).apply()
                Toast.makeText(
                    this@AuthActivity,
                    "✅ Login biometrik berhasil!",
                    Toast.LENGTH_SHORT
                ).show()
                startActivity(Intent(this@AuthActivity, BaseActivity::class.java))
                finish()
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                // Sidik jari tidak dikenali (belum 5x gagal → belum lockout)
                Toast.makeText(
                    this@AuthActivity,
                    "Sidik jari tidak dikenali. Coba lagi.",
                    Toast.LENGTH_SHORT
                ).show()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                // Error fatal (mis. terlalu banyak percobaan gagal, pengguna membatalkan)
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                    Toast.makeText(
                        this@AuthActivity,
                        "Kesalahan biometrik: $errString",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        // Buat instance BiometricPrompt dengan executor dan callback
        val biometricPrompt = BiometricPrompt(this, executor, biometricCallback)

        // Konfigurasi tampilan dialog biometrik
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Login SIMANDAT Disnaker")
            .setSubtitle("Gunakan sidik jari atau pengenalan wajah untuk masuk")
            .setDescription("Letakkan jari Anda pada sensor untuk memverifikasi identitas.")
            .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
            .build()

        biometricPrompt.authenticate(promptInfo)
    }
}