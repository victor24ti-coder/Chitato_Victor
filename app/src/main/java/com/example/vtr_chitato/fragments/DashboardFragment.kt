package com.example.vtr_chitato.fragments

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.BaseActivity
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
import com.example.vtr_chitato.databinding.ViewStatCardBerandaBinding
import com.example.vtr_chitato.model.Modul
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.util.ChartStyle
import com.example.vtr_chitato.util.Fmt
import com.example.vtr_chitato.util.FotoProfil
import com.example.vtr_chitato.viewmodel.DashboardViewModel
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * DashboardFragment — Beranda SIMANDAT Disnaker, tampilan mengikuti desain Figma.
 *
 * Susunan: header (avatar, sapaan, pil role, lonceng) → 4 kartu statistik → Modul Layanan
 * (GridView, 6 menu + "Lihat semua") → Aktivitas Terbaru → grafik pie.
 * Isi menyesuaikan role (SKPL §3.1):
 *  - Admin : dashboard monitoring data ketenagakerjaan + kartu Monitoring Data (LPK, sertifikat,
 *            pemagangan, lowongan) + data LPK yang perlu diverifikasi + grafik pengguna per role
 *  - Staf  : ringkasan data seperti Figma + aktivitas dirinya + grafik tracer study
 *  - LPK   : status data yang diinput lembaganya + grafik status verifikasi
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

        binding.tvGreeting.text = "Halo, ${session.nama.split(" ").first()}"
        terapkanPilRole()

        // Menu modul sesuai role (GridView): 6 menu dulu, "Lihat semua" untuk sisanya
        val moduls = Modul.untukRole(session.role)
        modulAdapter = ModulGridAdapter(requireContext(), moduls)
        binding.gvModul.adapter = modulAdapter
        binding.gvModul.setOnItemClickListener { _, _, position, _ -> bukaModul(moduls[position].key) }
        binding.tvModulSemua.visibility = if (modulAdapter.bisaDiperluas) View.VISIBLE else View.GONE
        binding.tvModulSemua.setOnClickListener {
            modulAdapter.expanded = !modulAdapter.expanded
            binding.tvModulSemua.text = getString(if (modulAdapter.expanded) R.string.action_lebih_sedikit else R.string.action_lihat_semua)
        }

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
        aturStatusBar(beranda = true)
    }

    override fun onPause() {
        super.onPause()
        aturStatusBar(beranda = false)
    }

    /** Figma: status bar Beranda berwarna krem dengan ikon gelap; halaman lain kembali maroon */
    private fun aturStatusBar(beranda: Boolean) {
        val window = requireActivity().window
        window.statusBarColor = requireContext().getColor(if (beranda) R.color.surface_canvas else R.color.brand_primary_dark)
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = beranda
    }

    /** Pil role di bawah sapaan; warnanya berbeda agar jelas akun mana yang sedang login */
    private fun terapkanPilRole() {
        val (latar, teks) = when {
            session.isAdmin -> R.color.pill_admin_bg to R.color.white
            session.isLpk -> R.color.pill_lpk_bg to R.color.role_staf
            else -> R.color.pill_staf_bg to R.color.brand_primary
        }
        binding.tvUserRole.text = session.roleLabel
        binding.tvUserRole.backgroundTintList = ColorStateList.valueOf(requireContext().getColor(latar))
        binding.tvUserRole.setTextColor(requireContext().getColor(teks))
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
        data.stats.forEachIndexed { i, stat -> setStat(cards[i], stat, highlight = i == 3) }

        renderMonitoring(data.monitoring)

        val pendingKey = if (session.isLpk) Modul.STATUS_SAYA else Modul.VERIFIKASI
        modulAdapter.setBadge(pendingKey, data.pending)
        if (session.isAdmin) modulAdapter.setBadge(Modul.PENGGUNA, data.akunMenunggu)
        binding.tvBellBadge.visibility = if (data.pending > 0) View.VISIBLE else View.GONE
        binding.tvBellBadge.text = if (data.pending > 99) "99+" else data.pending.toString()

        renderTindakLanjut(data.tindakLanjut, data.pending)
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

    /** Kartu statistik Figma: putih dengan ikon merah muda; kartu ke-4 maroon dengan teks putih */
    private fun setStat(card: ViewStatCardBerandaBinding, stat: DashboardViewModel.Stat, highlight: Boolean) {
        val ctx = requireContext()
        card.tvStatValue.text = stat.value
        card.tvStatLabel.text = stat.label
        card.ivStatIcon.setImageResource(stat.iconRes)
        card.root.setBackgroundResource(if (highlight) R.drawable.bg_stat_card_highlight else R.drawable.bg_stat_card)
        card.statIconBox.setBackgroundResource(if (highlight) R.drawable.bg_icon_tile_glass else R.drawable.bg_icon_tile)
        card.ivStatIcon.imageTintList = ColorStateList.valueOf(ctx.getColor(if (highlight) R.color.white else R.color.brand_primary))
        card.tvStatValue.setTextColor(ctx.getColor(if (highlight) R.color.white else R.color.text_primary))
        card.tvStatLabel.setTextColor(if (highlight) 0xCCFFFFFF.toInt() else ctx.getColor(R.color.text_secondary))
    }

    /** Kartu "Monitoring Data" khusus Admin; ketuk angka untuk membuka modulnya */
    private fun renderMonitoring(list: List<DashboardViewModel.Monitor>?) {
        binding.panelMonitoring.visibility = if (list == null) View.GONE else View.VISIBLE
        if (list == null) return
        binding.llMonitoring.removeAllViews()
        list.forEach { m ->
            val item = layoutInflater.inflate(R.layout.view_monitor_item, binding.llMonitoring, false)
            item.findViewById<TextView>(R.id.tvMonitorValue).text = m.value
            item.findViewById<TextView>(R.id.tvMonitorLabel).text = m.label
            item.setOnClickListener { bukaModul(m.modul) }
            binding.llMonitoring.addView(item)
        }
    }

    /** Data LPK yang menunggu verifikasi (Admin); ketuk untuk membuka halaman Verifikasi */
    private fun renderTindakLanjut(list: List<DashboardViewModel.TindakLanjut>?, total: Int) {
        binding.panelTindakLanjut.visibility = if (list == null) View.GONE else View.VISIBLE
        if (list == null) return
        binding.tvVerifikasiSemua.text = if (total > list.size) "Lihat $total data" else "Verifikasi"
        binding.llTindakLanjut.removeAllViews()
        binding.llTindakLanjut.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
        binding.tvTindakLanjutKosong.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        list.forEach { t ->
            binding.llTindakLanjut.addView(barisDaftar(
                judul = t.judul,
                keterangan = "${t.modul} • diajukan ${Fmt.waktu(t.waktu)}",
                ikon = R.drawable.ic_shield,
                amber = true
            ) { bukaModul(Modul.VERIFIKASI) })
        }
    }

    private fun renderAktivitas(list: List<JSONObject>) {
        binding.llAktivitas.removeAllViews()
        if (list.isEmpty()) {
            binding.tvAktivitasKosong.text = "Belum ada aktivitas"
            binding.llAktivitas.addView(binding.tvAktivitasKosong)
            return
        }
        list.forEach { o ->
            val modul = Fmt.str(o, "modul")
            val waktu = Fmt.waktu(Fmt.str(o, "created_at"))
            // Admin melihat aktivitas semua pengguna, jadi nama pelakunya ditampilkan
            val keterangan = if (session.isAdmin) "${Fmt.str(o, "user_nama")} • $waktu"
            else listOf(modul, waktu).filter { it.isNotBlank() }.joinToString(" • ")
            val (ikon, amber) = ikonModul(modul)
            binding.llAktivitas.addView(barisDaftar(Fmt.str(o, "keterangan"), keterangan, ikon, amber) {
                bukaModul(Modul.RIWAYAT)
            })
        }
    }

    /** Ikon & warna kotak ikon untuk satu baris aktivitas, berdasarkan nama modulnya */
    private fun ikonModul(modul: String): Pair<Int, Boolean> = with(modul.lowercase()) {
        when {
            contains("sertifik") -> R.drawable.ic_cert to true
            contains("magang") -> R.drawable.ic_briefcase to false
            contains("pelatihan") || contains("peserta") -> R.drawable.ic_book to false
            contains("job") || contains("lowongan") -> R.drawable.ic_jobfair to true
            contains("tracer") || contains("alumni") -> R.drawable.ic_tracer to false
            contains("lpk") -> R.drawable.ic_lpk to true
            contains("perusahaan") -> R.drawable.ic_briefcase to true
            contains("pengguna") || contains("akun") -> R.drawable.ic_people to false
            contains("dokumen") || contains("arsip") -> R.drawable.ic_folder to true
            contains("autentikasi") || contains("profil") -> R.drawable.ic_person to false
            else -> R.drawable.ic_calendar to false
        }
    }

    /** Satu baris di kartu daftar (Figma): ikon dalam kotak, judul, keterangan, panah */
    private fun barisDaftar(judul: String, keterangan: String, ikon: Int, amber: Boolean, onClick: () -> Unit): View {
        val row = layoutInflater.inflate(R.layout.item_aktivitas_row, binding.llAktivitas, false)
        row.findViewById<TextView>(R.id.tvTitle).text = judul
        row.findViewById<TextView>(R.id.tvSubtitle).text = keterangan
        row.findViewById<View>(R.id.iconBox).setBackgroundResource(if (amber) R.drawable.bg_icon_tile_amber else R.drawable.bg_icon_tile)
        row.findViewById<ImageView>(R.id.ivIcon).apply {
            setImageResource(ikon)
            imageTintList = ColorStateList.valueOf(requireContext().getColor(if (amber) R.color.brand_secondary_dark else R.color.brand_primary))
        }
        row.setOnClickListener { onClick() }
        return row
    }

    /** Navigasi dari menu modul ke halaman terkait */
    private fun bukaModul(key: String) {
        val target: Class<*>? = when (key) {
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
            // Pelatihan ada di bottom nav → pindah ke tab Pelatihan
            key == Modul.PELATIHAN -> (activity as? BaseActivity)?.binding?.bottomNavView?.selectedItemId = R.id.nav_pelatihan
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
