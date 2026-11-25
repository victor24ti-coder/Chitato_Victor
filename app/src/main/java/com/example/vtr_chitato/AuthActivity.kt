package com.example.vtr_chitato

import android.app.ProgressDialog
import android.content.Intent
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
import org.json.JSONArray

/**
 * AuthActivity — Login screen dengan dua metode autentikasi:
 * 1. Autentikasi Supabase REST API ke tabel `users`
 * 2. Fallback Rule 1 (username = password) & Rule 2 (username/password di SharedPreferences)
 */
class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val sp = getSharedPreferences("user_pref", MODE_PRIVATE)

        // Periksa apakah perangkat mendukung biometrik
        val biometricManager = BiometricManager.from(this)
        val canAuthenticate = biometricManager.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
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

        // Toggle Show / Hide Password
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

        // Lupa Kata Sandi
        binding.tvForgotPassword.setOnClickListener {
            Toast.makeText(
                this,
                "Silakan hubungi Administrator IT Disnaker Riau untuk reset kata sandi.",
                Toast.LENGTH_LONG
            ).show()
        }

        // Tombol Login Utama (Verifikasi Supabase + Fallback Rule 1 & Rule 2)
        binding.btnLogin.setOnClickListener {
            val usernameInput = binding.etUsername.text.toString().trim()
            val passwordInput = binding.etPassword.text.toString().trim()

            if (usernameInput.isEmpty() || passwordInput.isEmpty()) {
                Toast.makeText(this, "Email/Username dan kata sandi harus diisi!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val progressDialog = ProgressDialog(this).apply {
                setMessage("Memverifikasi akun dari database Supabase...")
                setCancelable(false)
                show()
            }

            lifecycleScope.launch {
                // 1. Cek langsung persis email
                var result = SupabaseHelper.get("users?email=eq.$usernameInput&password=eq.$passwordInput&select=*")

                // 2. Jika tidak ketemu, cek email dengan ilike (misal 'admin' -> admin@example.com)
                var jsonArray = result.getOrNull()
                if (jsonArray == null || jsonArray.length() == 0) {
                    val searchPattern = if (usernameInput.contains("@")) usernameInput else "$usernameInput%"
                    result = SupabaseHelper.get("users?email=ilike.$searchPattern&password=eq.$passwordInput&select=*")
                    jsonArray = result.getOrNull()
                }

                // 3. Jika masih tidak ketemu, cek kolom nama
                if (jsonArray == null || jsonArray.length() == 0) {
                    result = SupabaseHelper.get("users?nama=ilike.%25$usernameInput%25&password=eq.$passwordInput&select=*")
                    jsonArray = result.getOrNull()
                }

                progressDialog.dismiss()

                var supabaseSuccess = false
                var userNama = usernameInput
                var userRole = "staf"

                if (jsonArray != null && jsonArray.length() > 0) {
                    val userObj = jsonArray.getJSONObject(0)
                    val status = userObj.optString("status", "aktif")
                    if (status.equals("aktif", ignoreCase = true)) {
                        supabaseSuccess = true
                        userNama = userObj.optString("nama", usernameInput)
                        userRole = userObj.optString("role", "staf")
                    } else {
                        Toast.makeText(this@AuthActivity, "Akun Anda berstatus nonaktif. Hubungi Admin Disnaker.", Toast.LENGTH_LONG).show()
                        return@launch
                    }
                }

                if (supabaseSuccess) {
                    processSuccessfulLogin(userNama, usernameInput, userRole)
                } else {
                    // Jika Supabase tidak menemukan cocok, periksa Rule 1 & Rule 2 lokal
                    val handledLocally = checkLocalRules(usernameInput, passwordInput)
                    if (!handledLocally) {
                        Toast.makeText(this@AuthActivity, "Login gagal! Email/Username atau password salah.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        // Tombol Biometrik
        binding.btnBiometric.setOnClickListener {
            showBiometricPrompt()
        }

        // Teks "Daftar" → ke halaman Registrasi
        binding.tvDaftar.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    /**
     * Memeriksa Rule 1 (username = password) dan Rule 2 (SharedPreferences)
     */
    private fun checkLocalRules(usernameInput: String, passwordInput: String): Boolean {
        val sp = getSharedPreferences("user_pref", MODE_PRIVATE)
        val spUsername = sp.getString("username", "") ?: ""
        val spPassword = sp.getString("password", "") ?: ""
        val spEmail    = sp.getString("email", "") ?: ""

        val rule1 = usernameInput == passwordInput
        val rule2 = (usernameInput == spUsername || usernameInput == spEmail) && passwordInput == spPassword && spUsername.isNotEmpty()

        if (rule1 || rule2) {
            val userNama = sp.getString("nama", usernameInput)?.takeIf { it.isNotBlank() } ?: usernameInput
            val userRole = when {
                usernameInput.contains("admin", ignoreCase = true) -> "admin"
                usernameInput.contains("lpk", ignoreCase = true) -> "lpk"
                else -> "staf"
            }
            processSuccessfulLogin(userNama, usernameInput, userRole)
            return true
        }
        return false
    }

    private fun processSuccessfulLogin(userNama: String, username: String, userRole: String) {
        val sp = getSharedPreferences("user_pref", MODE_PRIVATE)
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
            "lpk"   -> "Mitra LPK"
            else    -> "Staf Disnaker"
        }
        Toast.makeText(this, "Selamat datang, $userNama ($roleLabel)", Toast.LENGTH_SHORT).show()
        startActivity(Intent(this, BaseActivity::class.java))
        finish()
    }

    private fun showBiometricPrompt() {
        val executor = ContextCompat.getMainExecutor(this)
        val biometricCallback = object : BiometricPrompt.AuthenticationCallback() {

            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                getSharedPreferences("user_pref", MODE_PRIVATE)
                    .edit().putBoolean("isLogin", true).apply()
                Toast.makeText(this@AuthActivity, "✅ Login biometrik berhasil!", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this@AuthActivity, BaseActivity::class.java))
                finish()
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                Toast.makeText(this@AuthActivity, "Sidik jari tidak dikenali. Coba lagi.", Toast.LENGTH_SHORT).show()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED && errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                    Toast.makeText(this@AuthActivity, "Kesalahan biometrik: $errString", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val biometricPrompt = BiometricPrompt(this, executor, biometricCallback)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Login SIMANDAT Disnaker")
            .setSubtitle("Gunakan sidik jari atau pengenalan wajah untuk masuk")
            .setDescription("Letakkan jari Anda pada sensor untuk memverifikasi identitas.")
            .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
            .build()

        biometricPrompt.authenticate(promptInfo)
    }
}