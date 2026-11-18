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
import com.example.vtr_chitato.databinding.ActivityPemaganganBinding
import com.example.vtr_chitato.model.PemaganganItem

class PemaganganActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPemaganganBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPemaganganBinding.inflate(layoutInflater)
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
            title = "Program Pemagangan"
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
        }
        binding.toolbar.navigationIcon?.setTint(
            ContextCompat.getColor(this, R.color.nav_icon_ghost)
        )
        binding.toolbar.setNavigationOnClickListener { finish() }

        // Render List Pemagangan
        populateMagangList()

        binding.fabAddMagang.setOnClickListener {
            Toast.makeText(this, "Membuka formulir pengajuan program pemagangan baru", Toast.LENGTH_SHORT).show()
        }
    }

    private fun populateMagangList() {
        val list = listOf(
            PemaganganItem(1, "Teknisi Pemeliharaan Pabrik Sawit", "PT. Riau Sawit Perkasa", "Pelalawan, Riau", 15, "Jan – Jun 2025", "Pendaftaran"),
            PemaganganItem(2, "Junior Web & Mobile Developer", "PT. Inovasi Digital Pekanbaru", "Pekanbaru, Riau", 10, "Feb – Agu 2025", "Pendaftaran"),
            PemaganganItem(3, "Operator Alat Berat & Maintenance", "PT. Bumi Siak Mandiri", "Siak, Riau", 20, "Okt 2024 – Apr 2025", "Berjalan"),
            PemaganganItem(4, "Administrasi Logistik & Pergudangan", "PT. Logistik Trans Sumatera", "Dumai, Riau", 12, "Nov 2024 – Mei 2025", "Berjalan"),
            PemaganganItem(5, "Pengelasan Konstruksi Baja (Welder)", "PT. Riau Fabrikasi Konstruksi", "Bengkalis, Riau", 25, "Sep 2024 – Mar 2025", "Berjalan")
        )

        binding.llMagangContainer.removeAllViews()

        for (item in list) {
            val itemView = LayoutInflater.from(this).inflate(R.layout.item_pelatihan_rv, binding.llMagangContainer, false)

            val tvNama = itemView.findViewById<TextView>(R.id.tvNamaPelatihan)
            val tvLpk = itemView.findViewById<TextView>(R.id.tvLpk)
            val tvPeserta = itemView.findViewById<TextView>(R.id.tvPeserta)
            val tvTanggal = itemView.findViewById<TextView>(R.id.tvTanggal)
            val tvStatus = itemView.findViewById<TextView>(R.id.tvStatus)

            tvNama.text = item.judul
            tvLpk.text = "${item.perusahaan} • ${item.lokasi}"
            tvPeserta.text = "Kuota ${item.kuota} Orang"
            tvTanggal.text = item.periode
            tvStatus.text = item.status

            if (item.status == "Berjalan") {
                tvStatus.setBackgroundResource(R.drawable.bg_badge_running)
                tvStatus.setTextColor(getColor(R.color.badge_running_text))
            } else {
                tvStatus.setBackgroundResource(R.drawable.bg_badge_completed)
                tvStatus.setTextColor(getColor(R.color.badge_completed_text))
            }

            itemView.setOnClickListener {
                Toast.makeText(this, "Program: ${item.judul}\nMitra: ${item.perusahaan}\nStatus: ${item.status}", Toast.LENGTH_LONG).show()
            }

            binding.llMagangContainer.addView(itemView)
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
