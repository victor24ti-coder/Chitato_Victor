package com.example.vtr_chitato

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.vtr_chitato.adapter.PelatihanRvAdapter
import com.example.vtr_chitato.databinding.ActivityDaftarPelatihanBinding
import com.example.vtr_chitato.model.PelatihanItem

/**
 * DaftarPelatihanActivity — Daftar semua program pelatihan Disnaker.
 *
 * Implementasi:
 * - RecyclerView dengan PelatihanRvAdapter (ViewHolder pattern)
 * - Data dari list PelatihanItem (data class)
 * - Ghost back button: warna semi-transparent di toolbar maroon
 *
 * Referensi: Materi Pertemuan 11 - RecyclerView
 */
class DaftarPelatihanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDaftarPelatihanBinding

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

        // Setup Toolbar dengan ghost back button
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = getString(R.string.title_daftar_pelatihan)
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
        }
        // Ghost back button: semi-transparent white (#80FFFFFF) agar tidak terlalu kontras
        binding.toolbar.navigationIcon?.setTint(
            ContextCompat.getColor(this, R.color.nav_icon_ghost)
        )
        binding.toolbar.setNavigationOnClickListener { finish() }

        // Setup RecyclerView
        setupRecyclerView()
    }

    private fun setupRecyclerView() {
        val pelatihanList = getDummyData()

        val adapter = PelatihanRvAdapter(this, pelatihanList) { item ->
            val intent = Intent(this, DetailPelatihanActivity::class.java)
            intent.putExtra("pelatihan_nama", item.nama)
            startActivity(intent)
        }

        binding.rvPelatihan.apply {
            layoutManager = LinearLayoutManager(this@DaftarPelatihanActivity)
            this.adapter = adapter
        }
    }

    private fun getDummyData(): List<PelatihanItem> {
        return listOf(
            PelatihanItem(
                id = 1,
                nama = "Pelatihan Las Karbit",
                lpk = "LPK Mitra Karya — Batch 3",
                peserta = 32,
                tanggal = "Okt – Des 2025",
                status = "Berjalan",
                iconResId = R.drawable.ic_briefcase
            ),
            PelatihanItem(
                id = 2,
                nama = "Pelatihan Digital Marketing",
                lpk = "LPK Cahaya Teknologi — Batch 1",
                peserta = 24,
                tanggal = "Jul – Sep 2025",
                status = "Selesai",
                iconResId = R.drawable.ic_book
            ),
            PelatihanItem(
                id = 3,
                nama = "Pelatihan Menjahit Dasar",
                lpk = "LPK Karya Wanita — Batch 5",
                peserta = 28,
                tanggal = "Nov 2025 – Jan 2026",
                status = "Berjalan",
                iconResId = R.drawable.ic_cert
            ),
            PelatihanItem(
                id = 4,
                nama = "Pelatihan Teknisi AC & Refrigerasi",
                lpk = "LPK Dingin Riau — Batch 2",
                peserta = 20,
                tanggal = "Agu – Okt 2025",
                status = "Selesai",
                iconResId = R.drawable.ic_briefcase
            ),
            PelatihanItem(
                id = 5,
                nama = "Pelatihan Barista & F&B",
                lpk = "LPK Kuliner Nusantara — Batch 1",
                peserta = 18,
                tanggal = "Des 2025 – Feb 2026",
                status = "Berjalan",
                iconResId = R.drawable.ic_book
            ),
            PelatihanItem(
                id = 6,
                nama = "Pelatihan Teknisi Komputer",
                lpk = "LPK IT Riau — Batch 4",
                peserta = 22,
                tanggal = "Sep – Nov 2025",
                status = "Selesai",
                iconResId = R.drawable.ic_cert
            )
        )
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
