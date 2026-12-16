package com.example.vtr_chitato

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.example.vtr_chitato.databinding.ActivityBaseBinding
import com.example.vtr_chitato.fragments.ArsipFragment
import com.example.vtr_chitato.fragments.DashboardFragment
import com.example.vtr_chitato.fragments.ProfileFragment

/**
 * BaseActivity — wadah utama setelah login: BottomNavigationView + Fragment.
 * Menu bawah sesuai desain Figma: Beranda · Pelatihan · Arsip · Profil.
 * Tab Pelatihan membuka [DaftarPelatihanActivity] (halaman daftar dengan filter bottom sheet).
 * Bisa dibuka langsung ke tab tertentu lewat extra [EXTRA_TAB] (id menu).
 */
class BaseActivity : AppCompatActivity() {
    internal lateinit var binding: ActivityBaseBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBaseBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Fix WindowInsets: set bottom=0 agar BottomNav tidak terlalu ke bawah
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }

        binding.bottomNavView.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_dashboard -> { replaceFragment(DashboardFragment()); true }
                R.id.nav_arsip    -> { replaceFragment(ArsipFragment());    true }
                R.id.nav_pelatihan -> {
                    // Halaman Pelatihan berupa Activity; tab aktif tetap tab sebelumnya
                    startActivity(Intent(this, DaftarPelatihanActivity::class.java))
                    false
                }
                R.id.nav_profile  -> { replaceFragment(ProfileFragment());  true }
                else -> false
            }
        }

        // Tampilkan tab yang diminta (default: Dashboard) saat pertama kali dibuka
        if (savedInstanceState == null) {
            binding.bottomNavView.selectedItemId = intent.getIntExtra(EXTRA_TAB, R.id.nav_dashboard)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val tab = intent.getIntExtra(EXTRA_TAB, 0)
        if (tab != 0) binding.bottomNavView.selectedItemId = tab
    }

    fun replaceFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, fragment)
            // addToBackStack dinonaktifkan agar tombol back langsung keluar aplikasi
            .commit()
    }

    companion object {
        const val EXTRA_TAB = "open_tab"
    }
}
