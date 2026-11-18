package com.example.vtr_chitato.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.example.vtr_chitato.R
import com.example.vtr_chitato.databinding.FragmentJobFairBinding
import com.example.vtr_chitato.model.LowonganJobFair

class JobFairFragment : Fragment() {
    private var _binding: FragmentJobFairBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentJobFairBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Setup Toolbar
        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbarJobFair)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.module_jobfair)
            setDisplayHomeAsUpEnabled(false)
        }

        populateLowonganList()
    }

    private fun populateLowonganList() {
        val lowonganList = listOf(
            LowonganJobFair(1, "Staf Quality Control Pabrik", "PT. Indah Kiat Pulp & Paper", 15, 12, "Siak, Riau", "Dibuka"),
            LowonganJobFair(2, "Junior Network Engineer", "PT. Telekomunikasi Riau Raya", 8, 8, "Pekanbaru, Riau", "Proses Seleksi"),
            LowonganJobFair(3, "Teknisi Mesin & Fabrikasi", "PT. Riau Mandiri Logam", 20, 15, "Dumai, Riau", "Dibuka"),
            LowonganJobFair(4, "Admin Keuangan & Akuntansi", "PT. Agro Sarana Nusantara", 5, 5, "Pekanbaru, Riau", "Ditutup"),
            LowonganJobFair(5, "Operator Excavator & Loader", "PT. Riau Tambang Makmur", 12, 10, "Kuansing, Riau", "Dibuka")
        )

        binding.llLowonganContainer.removeAllViews()

        for (item in lowonganList) {
            val itemView = LayoutInflater.from(requireContext()).inflate(R.layout.item_pelatihan_rv, binding.llLowonganContainer, false)

            val tvNama = itemView.findViewById<TextView>(R.id.tvNamaPelatihan)
            val tvLpk = itemView.findViewById<TextView>(R.id.tvLpk)
            val tvPeserta = itemView.findViewById<TextView>(R.id.tvPeserta)
            val tvTanggal = itemView.findViewById<TextView>(R.id.tvTanggal)
            val tvStatus = itemView.findViewById<TextView>(R.id.tvStatus)

            tvNama.text = item.posisi
            tvLpk.text = "${item.perusahaan} • ${item.lokasi}"
            tvPeserta.text = "Terisi ${item.terisi} dari ${item.kuota} Kuota"
            tvTanggal.text = "Lokasi: ${item.lokasi}"
            tvStatus.text = item.status

            when (item.status) {
                "Dibuka" -> {
                    tvStatus.setBackgroundResource(R.drawable.bg_badge_running)
                    tvStatus.setTextColor(requireContext().getColor(R.color.badge_running_text))
                }
                "Proses Seleksi" -> {
                    tvStatus.setBackgroundResource(R.drawable.bg_badge_completed)
                    tvStatus.setTextColor(requireContext().getColor(R.color.badge_completed_text))
                }
                else -> {
                    tvStatus.setBackgroundResource(R.drawable.bg_stat_card_primary)
                    tvStatus.setTextColor(requireContext().getColor(R.color.brand_primary))
                }
            }

            itemView.setOnClickListener {
                Toast.makeText(
                    requireContext(),
                    "Lowongan: ${item.posisi}\nPerusahaan: ${item.perusahaan}\nStatus: ${item.status}",
                    Toast.LENGTH_LONG
                ).show()
            }

            binding.llLowonganContainer.addView(itemView)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
