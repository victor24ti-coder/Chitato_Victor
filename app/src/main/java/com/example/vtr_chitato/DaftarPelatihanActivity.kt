package com.example.vtr_chitato

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.vtr_chitato.databinding.ActivityDaftarPelatihanBinding
import com.example.vtr_chitato.fragments.PelatihanFragment

/**
 * DaftarPelatihanActivity — wadah [PelatihanFragment] saat Daftar Pelatihan dibuka dari
 * halaman lain (misal "Input data baru" di Status Data LPK). Di menu utama, Pelatihan
 * tampil langsung sebagai tab bottom nav di [BaseActivity].
 */
class DaftarPelatihanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDaftarPelatihanBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDaftarPelatihanBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(binding.pelatihanContainer.id, PelatihanFragment())
                .commit()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
