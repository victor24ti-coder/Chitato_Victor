package com.example.vtr_chitato

import android.app.ProgressDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.databinding.ActivityAuthBinding
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.network.SupabaseHelper.enc
import com.example.vtr_chitato.session.SessionManager
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * AuthActivity — Login dengan hak akses per peran (Admin, Staf, LPK).
 *
 * Akun & role HANYA diverifikasi dari tabel `users` di Supabase, sehingga
 * role tidak bisa "ditebak" dari username. Akun berstatus nonaktif
 * (misal hasil registrasi yang belum diaktifkan Admin) ditolak.
 */
class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding
    private lateinit var session: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        session = SessionManager(this)
        val sp = getSharedPreferences(SessionManager.PREF_NAME, MODE_PRIVATE)

        // Tombol biometrik hanya muncul jika perangkat mendukung & pernah login dengan akun Supabase
        val canAuthenticate = BiometricManager.from(this)
            .canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
        binding.btnBiometric.visibility =
            if (canAuthenticate == BiometricManager.BIOMETRIC_SUCCESS && session.hasSavedAccount) View.VISIBLE else View.GONE

        // Auto-fill jika Remember Me aktif
        if (sp.getBoolean("remember_me", false)) {
            binding.cbRemember.isChecked = true
            binding.etUsername.setText(sp.getString("saved_username", ""))
        }

        // Toggle Show / Hide Password
        var isPasswordVisible = false
        binding.btnTogglePassword.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            binding.etPassword.transformationMethod = if (isPasswordVisible)
                android.text.method.HideReturnsTransformationMethod.getInstance()
            else
                android.text.method.PasswordTransformationMethod.getInstance()
            binding.btnTogglePassword.setColorFilter(
                ContextCompat.getColor(this, if (isPasswordVisible) R.color.brand_primary else R.color.text_secondary)
            )
            binding.etPassword.setSelection(binding.etPassword.text.length)
        }

        binding.tvForgotPassword.setOnClickListener {
            Toast.makeText(
                this,
                "Silakan hubungi Administrator IT Disnaker Riau untuk reset kata sandi.",
                Toast.LENGTH_LONG
            ).show()
        }

        binding.btnLogin.setOnClickListener { attemptLogin() }
        binding.btnBiometric.setOnClickListener { showBiometricPrompt() }
        binding.tvDaftar.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun attemptLogin() {
        val usernameInput = binding.etUsername.text.toString().trim()
        val passwordInput = binding.etPassword.text.toString().trim()

        if (usernameInput.isEmpty() || passwordInput.isEmpty()) {
            Toast.makeText(this, "Email/Username dan kata sandi harus diisi!", Toast.LENGTH_SHORT).show()
            return
        }

        val progressDialog = ProgressDialog(this).apply {
            setMessage("Memverifikasi akun...")
            setCancelable(false)
            show()
        }

        // "admin" boleh dipakai sebagai singkatan dari "admin@..." (username = bagian depan email)
        val emailFilter = if (usernameInput.contains("@"))
            "email=eq.${enc(usernameInput)}"
        else
            "email=ilike.${enc(usernameInput)}%40*"

        lifecycleScope.launch {
            val result = SupabaseHelper.get("users?$emailFilter&password=eq.${enc(passwordInput)}&select=*&limit=1")
            progressDialog.dismiss()

            result.onFailure {
                Toast.makeText(
                    this@AuthActivity,
                    "Tidak dapat terhubung ke server. Periksa koneksi internet Anda.",
                    Toast.LENGTH_LONG
                ).show()
            }.onSuccess { users ->
                if (users.length() == 0) {
                    Toast.makeText(this@AuthActivity, "Login gagal! Email/Username atau password salah.", Toast.LENGTH_SHORT).show()
                    return@onSuccess
                }
                val user = users.getJSONObject(0)
                if (!user.optString("status", "aktif").equals("aktif", ignoreCase = true)) {
                    Toast.makeText(
                        this@AuthActivity,
                        "Akun Anda belum aktif. Hubungi Admin Disnaker untuk aktivasi.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@onSuccess
                }
                processSuccessfulLogin(user, usernameInput)
            }
        }
    }

    private fun processSuccessfulLogin(user: JSONObject, usernameInput: String) {
        val id = user.optInt("id")
        val nama = user.optString("nama", usernameInput)
        val role = user.optString("role", SessionManager.ROLE_STAF)

        session.saveLogin(id, nama, user.optString("email", usernameInput), role)
        session.setFoto(if (user.isNull("foto_path")) null else user.optString("foto_path"))

        getSharedPreferences(SessionManager.PREF_NAME, MODE_PRIVATE).edit().apply {
            if (binding.cbRemember.isChecked) {
                putBoolean("remember_me", true)
                putString("saved_username", usernameInput)
            } else {
                putBoolean("remember_me", false)
                remove("saved_username")
            }
        }.apply()

        // Catat waktu login terakhir & riwayat aktivitas
        lifecycleScope.launch {
            SupabaseHelper.patch("users?id=eq.$id", JSONObject().put("last_login", java.time.Instant.now().toString()))
        }
        AktivitasLogger.log(this, AktivitasLogger.LOGIN, "Autentikasi", "Login sebagai ${session.roleLabel}")

        Toast.makeText(this, "Selamat datang, $nama (${session.roleLabel})", Toast.LENGTH_SHORT).show()
        startActivity(Intent(this, BaseActivity::class.java))
        finish()
    }

    private fun showBiometricPrompt() {
        val executor = ContextCompat.getMainExecutor(this)
        val biometricCallback = object : BiometricPrompt.AuthenticationCallback() {

            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                session.resumeSession()
                AktivitasLogger.log(this@AuthActivity, AktivitasLogger.LOGIN, "Autentikasi", "Login biometrik")
                Toast.makeText(this@AuthActivity, "Login biometrik berhasil!", Toast.LENGTH_SHORT).show()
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

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Login SIMANDAT Disnaker")
            .setSubtitle("Masuk sebagai ${session.nama}")
            .setDescription("Gunakan sidik jari, wajah, atau PIN perangkat untuk memverifikasi identitas.")
            .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
            .build()

        BiometricPrompt(this, executor, biometricCallback).authenticate(promptInfo)
    }
}
