package com.example.vtr_chitato.fragments

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.DaftarPelatihanActivity
import com.example.vtr_chitato.LaporanActivity
import com.example.vtr_chitato.LpkActivity
import com.example.vtr_chitato.ManajemenPenggunaActivity
import com.example.vtr_chitato.ModulActivity
import com.example.vtr_chitato.PemaganganActivity
import com.example.vtr_chitato.PerusahaanMitraActivity
import com.example.vtr_chitato.R
import com.example.vtr_chitato.RiwayatAktivitasActivity
import com.example.vtr_chitato.ScanSertifikatActivity
import com.example.vtr_chitato.SertifikasiActivity
import com.example.vtr_chitato.StatistikActivity
import com.example.vtr_chitato.StatusDataSayaActivity
import com.example.vtr_chitato.VerifikasiDataActivity
import com.example.vtr_chitato.adapter.ModulGridAdapter
import com.example.vtr_chitato.databinding.FragmentDashboardBinding
import com.example.vtr_chitato.databinding.ViewStatCardBinding
import com.example.vtr_chitato.model.Modul
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.util.ChartStyle
import com.example.vtr_chitato.util.Fmt
import com.example.vtr_chitato.util.FotoProfil
import com.example.vtr_chitato.util.StatusBadge
import com.example.vtr_chitato.viewmodel.DashboardViewModel
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * DashboardFragment — Beranda utama SIMANDAT Disnaker (dashboard monitoring).
 *
 * Isi menyesuaikan role:
 *  - Statistik ringkas dari Supabase (Admin/Staf: data ketenagakerjaan; LPK: status datanya)
 *  - Menu "Modul Layanan" (GridView) berbeda untuk Admin, Staf, dan LPK
 *  - Aktivitas terbaru dari tabel `aktivitas`
 *  - Pie chart MPAndroidChart: Tracer Study (internal) / status verifikasi (LPK)
 *  - Ikon lonceng menampilkan jumlah data yang menunggu verifikasi
 */
class DashboardFragment : Fragment() {
    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DashboardViewModel by viewModels()
    private lateinit var session: SessionManager
    private lateinit var modulAdapter: ModulGridAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        session = SessionManager(requireContext())

        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbarDashboard)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.title_dashboard)
            setDisplayHomeAsUpEnabled(false)
        }

        binding.tvGreeting.text = "Halo, ${session.nama.split(" ").first()}"
        terapkanTemaRole()

        // Menu modul sesuai role (GridView)
        val moduls = Modul.untukRole(session.role)
        modulAdapter = ModulGridAdapter(requireContext(), moduls)
        binding.gvModul.adapter = modulAdapter
        binding.gvModul.setOnItemClickListener { _, _, position, _ -> bukaModul(moduls[position].key) }

        binding.tvLihatSemua.setOnClickListener { bukaModul(Modul.RIWAYAT) }
        binding.tvVerifikasiSemua.setOnClickListener { bukaModul(Modul.VERIFIKASI) }
        // Lonceng: Admin → antrean verifikasi, LPK → status datanya, Staf → riwayat aktivitasnya
        binding.bellContainer.setOnClickListener {
            bukaModul(when {
                session.isAdmin -> Modul.VERIFIKASI
                session.isLpk -> Modul.STATUS_SAYA
                else -> Modul.RIWAYAT
            })
        }

        viewModel.data.observe(viewLifecycleOwner) { data -> if (data != null) render(data) }
    }

    override fun onResume() {
        super.onResume()
        // Refresh setiap kembali ke beranda agar angka selalu terbaru
        viewModel.load(session.userId, session.role, force = true)
        tampilkanFoto()
    }

    /** Warna header & keterangan tugas berbeda per role, agar jelas akun mana yang sedang login */
    private fun terapkanTemaRole() {
        val (header, warna, tugas) = when {
            session.isAdmin -> Triple(R.drawable.bg_header_gradient, R.color.brand_primary, "Monitoring & manajemen sistem")
            session.isLpk -> Triple(R.drawable.bg_header_lpk, R.color.role_lpk, "Input data & pantau status verifikasi")
            else -> Triple(R.drawable.bg_header_staf, R.color.role_staf, "Input, pencarian & verifikasi data")
        }
        binding.headerDashboard.setBackgroundResource(header)
        binding.toolbarDashboard.setBackgroundColor(requireContext().getColor(warna))
        binding.tvUserRole.text = session.roleLabel
        binding.tvRoleTugas.text = tugas
    }

    /** Foto profil pengguna di header (gambar bawaan jika belum ada foto) */
    private fun tampilkanFoto() {
        val path = session.fotoPath
        if (path == null) {
            binding.imgAvatar.setImageResource(R.drawable.ic_avatar_rina)
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val foto = FotoProfil.muat(requireContext().applicationContext, path)
            if (foto != null) _binding?.imgAvatar?.setImageBitmap(foto)
        }
    }

    private fun render(data: DashboardViewModel.DashboardData) {
        val cards = listOf(binding.stat1, binding.stat2, binding.stat3, binding.stat4)
        data.stats.forEachIndexed { i, stat ->
            // Pola warna kartu: maroon, amber, amber, maroon (seperti desain Figma)
            setStat(cards[i], stat, primary = i == 0 || i == 3)
        }

        val pendingKey = if (session.isLpk) Modul.STATUS_SAYA else Modul.VERIFIKASI
        modulAdapter.setBadge(pendingKey, data.pending)
        if (session.isAdmin) modulAdapter.setBadge(Modul.PENGGUNA, data.akunMenunggu)
        renderTindakLanjut(data.tindakLanjut)
        binding.tvBellBadge.visibility = if (data.pending > 0) View.VISIBLE else View.GONE
        binding.tvBellBadge.text = if (data.pending > 99) "99+" else data.pending.toString()

        renderAktivitas(data.aktivitas)

        binding.tvChartTitle.text = data.chartTitle
        binding.tvChartSubtitle.text = data.chartSubtitle
        val colors = when {
            session.isLpk -> listOf(ChartStyle.HIJAU, ChartStyle.AMBER, ChartStyle.MAROON)
            session.isAdmin -> listOf(ChartStyle.MAROON, ChartStyle.AMBER, ChartStyle.BIRU)
            else -> listOf(ChartStyle.MAROON, ChartStyle.AMBER, ChartStyle.ABU)
        }
        ChartStyle.pie(binding.chartTracerStudy, data.chart, colors, centerText = data.chartCenter)
    }

    private fun setStat(card: ViewStatCardBinding, stat: DashboardViewModel.Stat, primary: Boolean) {
        card.tvStatValue.text = stat.value
        card.tvStatLabel.text = stat.label
        card.root.setBackgroundResource(if (primary) R.drawable.bg_stat_card_primary else R.drawable.bg_stat_card_amber)
        card.tvStatValue.setTextColor(requireContext().getColor(if (primary) R.color.brand_primary else R.color.brand_secondary))
    }

    /** Daftar data LPK yang menunggu verifikasi (Admin); ketuk untuk membuka halaman Verifikasi */
    private fun renderTindakLanjut(list: List<DashboardViewModel.TindakLanjut>?) {
        binding.panelTindakLanjut.visibility = if (list == null) View.GONE else View.VISIBLE
        if (list == null) return
        binding.llTindakLanjut.removeAllViews()
        binding.tvTindakLanjutKosong.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        list.forEach { t ->
            val item = layoutInflater.inflate(R.layout.item_data_card, binding.llTindakLanjut, false)
            item.findViewById<TextView>(R.id.tvTitle).text = t.judul
            item.findViewById<TextView>(R.id.tvSubtitle).text = "${t.modul} • diajukan ${Fmt.waktu(t.waktu)}"
            StatusBadge.apply(item.findViewById(R.id.tvStatus), "menunggu")
            item.findViewById<View>(R.id.metaRow).visibility = View.GONE
            item.findViewById<android.widget.ImageView>(R.id.ivIcon).setImageResource(R.drawable.ic_shield)
            item.setOnClickListener { bukaModul(Modul.VERIFIKASI) }
            binding.llTindakLanjut.addView(item)
        }
    }

    private fun renderAktivitas(list: List<JSONObject>) {
        binding.llAktivitas.removeAllViews()
        binding.tvAktivitasKosong.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        binding.tvAktivitasKosong.text = "Belum ada aktivitas"
        list.forEach { o ->
            val item = layoutInflater.inflate(R.layout.item_data_card, binding.llAktivitas, false)
            item.findViewById<TextView>(R.id.tvTitle).text = Fmt.str(o, "keterangan")
            item.findViewById<TextView>(R.id.tvSubtitle).text =
                if (session.isAdmin) "${Fmt.str(o, "user_nama")} • ${Fmt.waktu(Fmt.str(o, "created_at"))}"
                else Fmt.waktu(Fmt.str(o, "created_at"))
            StatusBadge.apply(item.findViewById(R.id.tvStatus), o.optString("aksi").lowercase())
            item.findViewById<View>(R.id.metaRow).visibility = View.GONE
            item.findViewById<android.widget.ImageView>(R.id.ivIcon).setImageResource(R.drawable.ic_tracer)
            item.setOnClickListener { bukaModul(Modul.RIWAYAT) }
            binding.llAktivitas.addView(item)
        }
    }

    /** Navigasi dari menu modul ke halaman terkait */
    private fun bukaModul(key: String) {
        val target: Class<*>? = when (key) {
            Modul.PELATIHAN -> DaftarPelatihanActivity::class.java
            Modul.PEMAGANGAN -> PemaganganActivity::class.java
            Modul.SERTIFIKASI -> SertifikasiActivity::class.java
            Modul.SCAN -> ScanSertifikatActivity::class.java
            Modul.LPK -> LpkActivity::class.java
            Modul.PERUSAHAAN -> PerusahaanMitraActivity::class.java
            Modul.VERIFIKASI -> VerifikasiDataActivity::class.java
            Modul.STATUS_SAYA -> StatusDataSayaActivity::class.java
            Modul.PENGGUNA -> ManajemenPenggunaActivity::class.java
            Modul.STATISTIK -> StatistikActivity::class.java
            Modul.LAPORAN -> LaporanActivity::class.java
            Modul.RIWAYAT -> RiwayatAktivitasActivity::class.java
            else -> null
        }
        when {
            target != null -> startActivity(Intent(requireContext(), target))
            // Job Fair & Tracer berupa Fragment → dibuka lewat ModulActivity
            key == Modul.JOBFAIR -> ModulActivity.open(requireContext(), ModulActivity.MODUL_JOBFAIR)
            key == Modul.TRACER -> ModulActivity.open(requireContext(), ModulActivity.MODUL_TRACER)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
