package com.example.vtr_chitato

import android.os.Bundle
import android.view.LayoutInflater
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.vtr_chitato.databinding.ActivityLpkBinding
import com.example.vtr_chitato.model.LpkItem

class LpkActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLpkBinding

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

        // Setup Toolbar dengan Ghost Back Button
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

        // Render List LPK
        populateLpkList()

        binding.fabAddLpk.setOnClickListener {
            Toast.makeText(this, "Membuka formulir pendaftaran LPK mitra baru", Toast.LENGTH_SHORT).show()
        }
    }

    private fun populateLpkList() {
        val lpkList = listOf(
            LpkItem(1, "LPK Mitra Karya Mandiri", "Teknik Pengelasan (Welding) & Fabrikasi", "Akreditasi A", "Jl. Sudirman No. 45, Pekanbaru", 120, "Terverifikasi"),
            LpkItem(2, "LPK Cahaya Teknologi Riau", "Digital Marketing, Desain Grafis & Pemrograman", "Akreditasi A", "Jl. Tuanku Tambusai No. 12, Pekanbaru", 85, "Terverifikasi"),
            LpkItem(3, "LPK Dingin Sejahtera", "Teknisi AC, Pendingin & Refrigerasi", "Akreditasi B", "Jl. HR Soebrantas Km 10, Panam", 60, "Terverifikasi"),
            LpkItem(4, "LPK Karya Wanita Riau", "Tata Busana, Menjahit & Bordir Modern", "Akreditasi A", "Jl. Riau No. 88, Pekanbaru", 95, "Terverifikasi"),
            LpkItem(5, "LPK Kuliner Nusantara", "Tata Boga, Barista & Bakery Industri", "Akreditasi B", "Jl. Arifin Achmad No. 23, Pekanbaru", 50, "Terverifikasi")
        )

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

            itemView.setOnClickListener {
                Toast.makeText(this, "${item.namaLpk}\nStatus: ${item.statusVerifikasi}\n${item.alamat}", Toast.LENGTH_LONG).show()
            }

            binding.llLpkContainer.addView(itemView)
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
