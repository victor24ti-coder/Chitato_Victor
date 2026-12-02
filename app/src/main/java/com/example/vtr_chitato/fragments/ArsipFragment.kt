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
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.util.Fmt
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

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
     * Data pelatihan berstatus "selesai" dari Supabase, ditampilkan dengan
     * CustomAdapter (PelatihanAdapter — BaseAdapter untuk ListView).
     */
    private fun loadRiwayatPelatihan() {
        binding.lvArsip.adapter = null
        viewLifecycleOwner.lifecycleScope.launch {
            val result = SupabaseHelper.get(
                "pelatihan?status=eq.selesai&status_verifikasi=eq.disetujui&select=*&order=tanggal_selesai.desc.nullslast"
            )
            val b = _binding ?: return@launch
            val arr = result.getOrNull()
            if (arr == null) {
                Toast.makeText(requireContext(), "Gagal memuat riwayat pelatihan", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val riwayatPelatihan = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PelatihanItem(
                    id = o.optInt("id"),
                    nama = o.optString("nama_pelatihan"),
                    lpk = "${o.optString("jenis_pelatihan")} • ${o.optString("jurusan")}",
                    peserta = o.optInt("kuota"),
                    tanggal = "Selesai: ${Fmt.tanggal(o.optString("tanggal_selesai"))}",
                    status = "Selesai",
                    iconResId = R.drawable.ic_book
                )
            }
            if (riwayatPelatihan.isEmpty()) {
                Toast.makeText(requireContext(), "Belum ada pelatihan yang selesai", Toast.LENGTH_SHORT).show()
            }
            b.lvArsip.adapter = PelatihanAdapter(requireContext(), riwayatPelatihan)
            b.lvArsip.setOnItemClickListener { _, _, position, _ ->
                val intent = Intent(requireContext(), DetailPelatihanActivity::class.java)
                intent.putExtra("pelatihan_id", riwayatPelatihan[position].id)
                startActivity(intent)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
