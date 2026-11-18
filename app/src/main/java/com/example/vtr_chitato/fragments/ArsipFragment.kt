package com.example.vtr_chitato.fragments

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.SimpleAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.vtr_chitato.DetailPelatihanActivity
import com.example.vtr_chitato.R
import com.example.vtr_chitato.adapter.PelatihanAdapter
import com.example.vtr_chitato.databinding.FragmentArsipBinding
import com.example.vtr_chitato.model.PelatihanItem

class ArsipFragment : Fragment() {
    private var _binding: FragmentArsipBinding? = null
    private val binding get() = _binding!!

    private var isDokumenTabActive = true

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentArsipBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Setup Toolbar
        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbarArsip)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.title_arsip)
            setDisplayHomeAsUpEnabled(false)
        }

        // Tampilkan Dokumen Dinas sebagai default
        loadDokumenDinas()

        // Listener Switch Kategori Arsip
        binding.btnTabDokumen.setOnClickListener {
            if (!isDokumenTabActive) {
                isDokumenTabActive = true
                updateTabUI()
                loadDokumenDinas()
            }
        }

        binding.btnTabRiwayat.setOnClickListener {
            if (isDokumenTabActive) {
                isDokumenTabActive = false
                updateTabUI()
                loadRiwayatPelatihan()
            }
        }
    }

    private fun updateTabUI() {
        val activeBg = ContextCompat.getColor(requireContext(), R.color.brand_primary)
        val inactiveBg = ContextCompat.getColor(requireContext(), R.color.surface_card)
        val activeTextColor = ContextCompat.getColor(requireContext(), R.color.white)
        val inactiveTextColor = ContextCompat.getColor(requireContext(), R.color.text_secondary)

        if (isDokumenTabActive) {
            binding.btnTabDokumen.backgroundTintList = android.content.res.ColorStateList.valueOf(activeBg)
            binding.btnTabDokumen.setTextColor(activeTextColor)
            binding.btnTabRiwayat.backgroundTintList = android.content.res.ColorStateList.valueOf(inactiveBg)
            binding.btnTabRiwayat.setTextColor(inactiveTextColor)
        } else {
            binding.btnTabRiwayat.backgroundTintList = android.content.res.ColorStateList.valueOf(activeBg)
            binding.btnTabRiwayat.setTextColor(activeTextColor)
            binding.btnTabDokumen.backgroundTintList = android.content.res.ColorStateList.valueOf(inactiveBg)
            binding.btnTabDokumen.setTextColor(inactiveTextColor)
        }
    }

    /**
     * Kategori: Dokumen & SK Dinas
     * Menggunakan SimpleAdapter bawaan Android
     */
    private fun loadDokumenDinas() {
        val dokumenData = listOf(
            mapOf("title" to "SK Kepala Dinas: Penetapan LPK Terakreditasi 2024", "tanggal" to "No. 560/DISNAKER/SK/2024 • 15 Jan 2024"),
            mapOf("title" to "Laporan Pertanggungjawaban Sertifikasi Digital Marketing", "tanggal" to "No. 562/LPJ/LKT/2024 • 20 Mar 2024"),
            mapOf("title" to "Berita Acara Rekrutmen & Seleksi Job Fair Riau", "tanggal" to "No. 563/BA-JF/2024 • 05 Mei 2024"),
            mapOf("title" to "Laporan Hasil Tracer Study Alumni Ketenagakerjaan", "tanggal" to "No. 564/TS-ALUMNI/2024 • 10 Jul 2024"),
            mapOf("title" to "Daftar Registrasi Lembaga Pelatihan Kerja (LPK) Riau", "tanggal" to "No. 565/REG-LPK/2024 • 01 Agu 2024"),
            mapOf("title" to "MoU Pemagangan Industri Disnaker & APINDO Riau", "tanggal" to "No. 012/MOU-IND/2024 • 15 Sep 2024"),
            mapOf("title" to "Laporan Rekapitulasi Penempatan Tenaga Kerja Q3", "tanggal" to "No. 567/LAP-PEN/2024 • 30 Sep 2024"),
            mapOf("title" to "SK Kelulusan Peserta Uji Kompetensi Teknisi Pendingin", "tanggal" to "No. 568/SK-UK/2024 • 12 Nov 2024"),
            mapOf("title" to "Laporan Tahunan Ketenagakerjaan Provinsi Riau 2024", "tanggal" to "No. 570/LAP-TAHUN/2024 • 31 Des 2024"),
            mapOf("title" to "Rencana Kerja Anggaran Program Pelatihan Kerja 2025", "tanggal" to "No. 001/RKA-DIS/2025 • 10 Jan 2025")
        )

        val simpleAdapter = SimpleAdapter(
            requireContext(),
            dokumenData,
            R.layout.item_arsip_simple,
            arrayOf("title", "tanggal"),
            intArrayOf(R.id.tvTitle, R.id.tvTanggal)
        )

        binding.lvArsip.adapter = simpleAdapter
        binding.lvArsip.setOnItemClickListener { _, _, position, _ ->
            val item = dokumenData[position]
            Toast.makeText(requireContext(), "Membuka: ${item["title"]}", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Kategori: Riwayat Pelatihan
     * Menggunakan CustomAdapter (PelatihanAdapter)
     */
    private fun loadRiwayatPelatihan() {
        val riwayatPelatihan = listOf(
            PelatihanItem(
                id = 201,
                nama = "Pelatihan Pengelasan Konstruksi & Pipa",
                lpk = "LPK Mitra Logam Mandiri — Batch 2",
                peserta = 35,
                tanggal = "Selesai: 15 Des 2024",
                status = "Selesai",
                iconResId = R.drawable.ic_briefcase
            ),
            PelatihanItem(
                id = 202,
                nama = "Pelatihan Digital Marketing & Konten Kreatif",
                lpk = "LPK Cahaya Media — Batch 4",
                peserta = 28,
                tanggal = "Selesai: 28 Nov 2024",
                status = "Selesai",
                iconResId = R.drawable.ic_book
            ),
            PelatihanItem(
                id = 203,
                nama = "Pelatihan Teknisi Pendingin Ruang & AC",
                lpk = "LPK Dingin Sejahtera — Batch 1",
                peserta = 24,
                tanggal = "Selesai: 10 Okt 2024",
                status = "Selesai",
                iconResId = R.drawable.ic_cert
            ),
            PelatihanItem(
                id = 204,
                nama = "Pelatihan Barista & Manajemen Kafe",
                lpk = "LPK Kuliner Riau — Batch 3",
                peserta = 20,
                tanggal = "Selesai: 18 Agu 2024",
                status = "Selesai",
                iconResId = R.drawable.ic_book
            ),
            PelatihanItem(
                id = 205,
                nama = "Pelatihan Tata Busana & Desain Mode",
                lpk = "LPK Karya Busana — Batch 2",
                peserta = 30,
                tanggal = "Selesai: 05 Jul 2024",
                status = "Selesai",
                iconResId = R.drawable.ic_cert
            )
        )

        val customAdapter = PelatihanAdapter(requireContext(), riwayatPelatihan)
        binding.lvArsip.adapter = customAdapter

        binding.lvArsip.setOnItemClickListener { _, _, position, _ ->
            val item = riwayatPelatihan[position]
            val intent = Intent(requireContext(), DetailPelatihanActivity::class.java)
            intent.putExtra("pelatihan_nama", item.nama)
            startActivity(intent)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
