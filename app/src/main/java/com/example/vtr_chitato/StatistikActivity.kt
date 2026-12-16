package com.example.vtr_chitato

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.databinding.ActivityStatistikBinding
import com.example.vtr_chitato.databinding.ViewStatCardBinding
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.session.requireRole
import com.example.vtr_chitato.util.ChartStyle
import com.example.vtr_chitato.util.Fmt
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * StatistikActivity — ADMIN & STAF. Statistik penggunaan aplikasi & grafik data
 * ketenagakerjaan (MPAndroidChart): aktivitas 7 hari, modul terpopuler,
 * pengguna per role, lowongan vs realisasi Job Fair, dan hasil sertifikasi.
 */
class StatistikActivity : AppCompatActivity() {

    private lateinit var binding: ActivityStatistikBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = SessionManager(this)
        // SKPL F14/UC14: statistik & laporan penggunaan sistem khusus Admin
        if (!requireRole(this, session, setOf(SessionManager.ROLE_ADMIN))) return

        binding = ActivityStatistikBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = "Statistik"
            setDisplayHomeAsUpEnabled(true)
        }
        binding.toolbar.navigationIcon?.setTint(ContextCompat.getColor(this, R.color.nav_icon_ghost))
        binding.toolbar.setNavigationOnClickListener { finish() }

        loadStatistik()
    }

    private fun loadStatistik() {
        val sejak = LocalDate.now().minusDays(6).toString()
        lifecycleScope.launch {
            // Semua permintaan dijalankan paralel
            val users = async { SupabaseHelper.get("users?select=role,status") }
            val aktivitas = async { SupabaseHelper.get("aktivitas?select=modul,created_at&created_at=gte.$sejak") }
            val lowongan = async { SupabaseHelper.get("lowongan?select=perusahaan,kuota,terisi&order=kuota.desc&limit=6") }
            val sertifikasi = async { SupabaseHelper.get("sertifikasi?select=hasil&status_verifikasi=eq.disetujui") }
            val pelatihan = async { SupabaseHelper.count("pelatihan", "status_verifikasi=eq.disetujui") }
            val peserta = async { SupabaseHelper.count("peserta") }

            val usersArr = users.await().getOrNull()
            val aktivitasArr = aktivitas.await().getOrNull()
            val lowonganArr = lowongan.await().getOrNull()
            val sertifikasiArr = sertifikasi.await().getOrNull()

            binding.progressBar.visibility = View.GONE
            if (usersArr == null && aktivitasArr == null) {
                Toast.makeText(this@StatistikActivity, "Gagal memuat statistik. Periksa koneksi.", Toast.LENGTH_LONG).show()
            }

            val userList = usersArr.toList()
            val aktif = userList.count { it.optString("status") == "aktif" }
            setStat(binding.stat1, Fmt.angka(aktif), "Pengguna Aktif", primary = true)
            setStat(binding.stat2, Fmt.angka(pelatihan.await()), "Program Pelatihan", primary = false)
            setStat(binding.stat3, Fmt.angka(peserta.await()), "Peserta Terdaftar", primary = false)
            val aktivitasList = aktivitasArr.toList()
            setStat(binding.stat4, Fmt.angka(aktivitasList.size), "Aktivitas 7 Hari", primary = true)

            renderAktivitasHarian(aktivitasList)
            renderModul(aktivitasList)
            ChartStyle.pie(
                binding.chartRole,
                listOf("admin" to "Admin", "staf" to "Staf", "lpk" to "LPK").map { (k, label) ->
                    label to userList.count { it.optString("role") == k }.toFloat()
                },
                centerText = "${userList.size}\nAkun"
            )

            val lowonganList = lowonganArr.toList()
            ChartStyle.groupedBar(
                binding.chartJobFair,
                lowonganList.map { it.optString("perusahaan").removePrefix("PT. ").removePrefix("PT ") },
                "Kuota" to lowonganList.map { it.optInt("kuota").toFloat() },
                "Terisi" to lowonganList.map { it.optInt("terisi").toFloat() }
            )

            val sert = sertifikasiArr.toList()
            ChartStyle.pie(
                binding.chartSertifikasi,
                listOf(
                    "Kompeten" to sert.count { it.optString("hasil") == "kompeten" }.toFloat(),
                    "Belum Kompeten" to sert.count { it.optString("hasil") != "kompeten" }.toFloat()
                ),
                colors = listOf(ChartStyle.HIJAU, ChartStyle.MAROON),
                centerText = "${sert.size}\nPeserta Uji"
            )

            binding.tvUpdated.text = "Diperbarui ${Fmt.waktu(OffsetDateTime.now().toString())}"
        }
    }

    /** Jumlah aktivitas per hari selama 7 hari terakhir */
    private fun renderAktivitasHarian(list: List<JSONObject>) {
        val zone = ZoneId.systemDefault()
        val hariFormat = DateTimeFormatter.ofPattern("EEE dd", Locale("id", "ID"))
        val perHari = list.mapNotNull {
            runCatching { OffsetDateTime.parse(it.optString("created_at")).atZoneSameInstant(zone).toLocalDate() }.getOrNull()
        }.groupingBy { it }.eachCount()
        val hari = (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()) }
        ChartStyle.bar(binding.chartAktivitas, hari.map { it.format(hariFormat) to (perHari[it] ?: 0).toFloat() })
    }

    /** 6 modul dengan aktivitas terbanyak */
    private fun renderModul(list: List<JSONObject>) {
        val perModul = list.groupingBy { it.optString("modul").ifBlank { "Lainnya" } }.eachCount()
            .entries.sortedBy { it.value }.takeLast(6)
        ChartStyle.bar(binding.chartModul, perModul.map { it.key to it.value.toFloat() }, ChartStyle.AMBER)
    }

    private fun setStat(card: ViewStatCardBinding, value: String, label: String, primary: Boolean) {
        card.tvStatValue.text = value
        card.tvStatLabel.text = label
        card.root.setBackgroundResource(if (primary) R.drawable.bg_stat_card_primary else R.drawable.bg_stat_card_amber)
        card.tvStatValue.setTextColor(getColor(if (primary) R.color.brand_primary else R.color.brand_secondary))
    }

    private fun JSONArray?.toList(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
