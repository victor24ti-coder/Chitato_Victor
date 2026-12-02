package com.example.vtr_chitato

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.adapter.ModulGridAdapter
import com.example.vtr_chitato.databinding.ActivityLaporanBinding
import com.example.vtr_chitato.databinding.BottomSheetEksporBinding
import com.example.vtr_chitato.model.Modul
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.session.requireRole
import com.example.vtr_chitato.util.ExportHelper
import com.example.vtr_chitato.util.Fmt
import com.example.vtr_chitato.util.StatusBadge
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * LaporanActivity — ADMIN & STAF. Ekspor laporan ke Excel (.xlsx) atau PDF.
 * Jenis laporan ditampilkan dengan GridView; format dipilih lewat Bottom Sheet.
 */
class LaporanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLaporanBinding
    private lateinit var session: SessionManager

    /** Definisi satu jenis laporan: sumber data Supabase + kolom yang diekspor */
    private data class Laporan(
        val key: String,
        val judul: String,
        val iconRes: Int,
        val endpoint: String,
        val kolom: List<Pair<String, (JSONObject) -> String>>
    )

    private var lpkNama: Map<Int, String> = emptyMap()

    private val daftarLaporan by lazy {
        listOf(
            Laporan(
                "pelatihan", "Data Pelatihan", R.drawable.ic_book,
                "pelatihan?select=*&status_verifikasi=eq.disetujui&order=tanggal_mulai.desc",
                listOf(
                    "Nama Pelatihan" to { o -> Fmt.str(o, "nama_pelatihan") },
                    "LPK" to { o -> lpkNama[o.optInt("lpk_id")] ?: "-" },
                    "Jenis" to { o -> Fmt.str(o, "jenis_pelatihan") },
                    "Jurusan" to { o -> Fmt.str(o, "jurusan") },
                    "Kuota" to { o -> o.optInt("kuota").toString() },
                    "Mulai" to { o -> Fmt.tanggal(Fmt.str(o, "tanggal_mulai")) },
                    "Selesai" to { o -> Fmt.tanggal(Fmt.str(o, "tanggal_selesai")) },
                    "Status" to { o -> StatusBadge.label(o.optString("status")) }
                )
            ),
            Laporan(
                "peserta", "Peserta Pelatihan", R.drawable.ic_people,
                "peserta?select=*,pelatihan(nama_pelatihan)&order=nama.asc",
                listOf(
                    "Nama Peserta" to { o -> Fmt.str(o, "nama") },
                    "NIK" to { o -> Fmt.str(o, "nik") },
                    "Pelatihan" to { o -> o.optJSONObject("pelatihan")?.optString("nama_pelatihan") ?: "-" },
                    "Status" to { o -> StatusBadge.label(o.optString("status")) }
                )
            ),
            Laporan(
                "pemagangan", "Program Pemagangan", R.drawable.ic_briefcase,
                "pemagangan?select=*&status_verifikasi=eq.disetujui&order=periode_mulai.desc",
                listOf(
                    "Program" to { o -> Fmt.str(o, "judul") },
                    "Perusahaan" to { o -> Fmt.str(o, "perusahaan") },
                    "Lokasi" to { o -> Fmt.str(o, "lokasi") },
                    "Kuota" to { o -> o.optInt("kuota").toString() },
                    "Mulai" to { o -> Fmt.tanggal(Fmt.str(o, "periode_mulai")) },
                    "Selesai" to { o -> Fmt.tanggal(Fmt.str(o, "periode_selesai")) },
                    "Status" to { o -> StatusBadge.label(o.optString("status")) }
                )
            ),
            Laporan(
                "sertifikasi", "Sertifikasi Kompetensi", R.drawable.ic_cert,
                "sertifikasi?select=*&status_verifikasi=eq.disetujui&order=tanggal_terbit.desc",
                listOf(
                    "Nama Peserta" to { o -> Fmt.str(o, "nama_peserta") },
                    "Pelatihan" to { o -> Fmt.str(o, "nama_pelatihan") },
                    "Skema" to { o -> Fmt.str(o, "skema") },
                    "No. Sertifikat" to { o -> Fmt.str(o, "nomor_sertifikat") },
                    "Tanggal Terbit" to { o -> Fmt.tanggal(Fmt.str(o, "tanggal_terbit")) },
                    "Hasil" to { o -> StatusBadge.label(o.optString("hasil")) }
                )
            ),
            Laporan(
                "lpk", "Lembaga Pelatihan (LPK)", R.drawable.ic_lpk,
                "lpk?select=*&order=nama_lpk.asc",
                listOf(
                    "Nama LPK" to { o -> Fmt.str(o, "nama_lpk") },
                    "Bidang Keahlian" to { o -> Fmt.str(o, "bidang_keahlian") },
                    "Alamat" to { o -> Fmt.str(o, "alamat") },
                    "Kontak" to { o -> Fmt.str(o, "kontak") },
                    "Email" to { o -> Fmt.str(o, "email") }
                )
            ),
            Laporan(
                "perusahaan", "Perusahaan Mitra", R.drawable.ic_briefcase,
                "perusahaan?select=*&order=nama.asc",
                listOf(
                    "Perusahaan" to { o -> Fmt.str(o, "nama") },
                    "Bidang Usaha" to { o -> Fmt.str(o, "bidang_usaha") },
                    "Alamat" to { o -> Fmt.str(o, "alamat") },
                    "Kontak" to { o -> Fmt.str(o, "kontak") },
                    "Email" to { o -> Fmt.str(o, "email") },
                    "Status MoU" to { o -> StatusBadge.label(o.optString("status_mou")) }
                )
            ),
            Laporan(
                "jobfair", "Job Fair & Penempatan", R.drawable.ic_jobfair,
                "lowongan?select=*&order=perusahaan.asc",
                listOf(
                    "Posisi" to { o -> Fmt.str(o, "posisi") },
                    "Perusahaan" to { o -> Fmt.str(o, "perusahaan") },
                    "Lokasi" to { o -> Fmt.str(o, "lokasi") },
                    "Kuota" to { o -> o.optInt("kuota").toString() },
                    "Terisi" to { o -> o.optInt("terisi").toString() },
                    "Realisasi" to { o -> persen(o.optInt("terisi"), o.optInt("kuota")) },
                    "Status" to { o -> StatusBadge.label(o.optString("status")) }
                )
            ),
            Laporan(
                "tracer", "Tracer Study Alumni", R.drawable.ic_tracer,
                "alumni?select=*&order=tahun.desc,nama.asc",
                listOf(
                    "Nama Alumni" to { o -> Fmt.str(o, "nama") },
                    "Pelatihan" to { o -> Fmt.str(o, "pelatihan") },
                    "Tahun" to { o -> o.optInt("tahun").toString() },
                    "Status" to { o -> StatusBadge.label(o.optString("status")) },
                    "Tempat Kerja / Usaha" to { o -> Fmt.str(o, "tempat_kerja") }
                )
            )
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!requireRole(this, session, setOf(SessionManager.ROLE_ADMIN, SessionManager.ROLE_STAF))) return

        binding = ActivityLaporanBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = "Laporan"
            setDisplayHomeAsUpEnabled(true)
        }
        binding.toolbar.navigationIcon?.setTint(ContextCompat.getColor(this, R.color.nav_icon_ghost))
        binding.toolbar.setNavigationOnClickListener { finish() }

        // GridView jenis laporan (memakai ulang adapter menu modul)
        val menu = daftarLaporan.mapIndexed { i, l ->
            Modul(l.key, l.judul, l.iconRes, if (i % 2 == 0) R.color.brand_primary else R.color.brand_secondary)
        }
        binding.gvLaporan.adapter = ModulGridAdapter(this, menu)
        binding.gvLaporan.setOnItemClickListener { _, _, position, _ -> showPilihFormat(daftarLaporan[position]) }
    }

    private fun showPilihFormat(laporan: Laporan) {
        val sheet = BottomSheetDialog(this)
        val b = BottomSheetEksporBinding.inflate(layoutInflater)
        sheet.setContentView(b.root)
        b.tvSheetTitle.text = laporan.judul
        b.tvSheetInfo.text = "Pilih format file laporan"

        fun ekspor(excel: Boolean) {
            b.progressEkspor.visibility = View.VISIBLE
            b.optExcel.isEnabled = false
            b.optPdf.isEnabled = false
            lifecycleScope.launch {
                val file = buatFile(laporan, excel)
                sheet.dismiss()
                if (file == null) {
                    Toast.makeText(this@LaporanActivity, "Gagal mengambil data. Periksa koneksi internet.", Toast.LENGTH_LONG).show()
                } else {
                    AktivitasLogger.log(
                        this@LaporanActivity, AktivitasLogger.EKSPOR, "Laporan",
                        "Ekspor ${laporan.judul} (${if (excel) "Excel" else "PDF"})"
                    )
                    showHasil(file)
                }
            }
        }
        b.optExcel.setOnClickListener { ekspor(excel = true) }
        b.optPdf.setOnClickListener { ekspor(excel = false) }
        sheet.show()
    }

    /** Ambil data dari Supabase, lalu tulis file di background thread */
    private suspend fun buatFile(laporan: Laporan, excel: Boolean): File? {
        if (laporan.key == "pelatihan") {
            SupabaseHelper.get("lpk?select=id,nama_lpk").getOrNull()?.let { arr ->
                lpkNama = (0 until arr.length()).associate { arr.getJSONObject(it).let { o -> o.optInt("id") to o.optString("nama_lpk") } }
            }
        }
        val arr = SupabaseHelper.get(laporan.endpoint).getOrNull() ?: return null
        val rows = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            laporan.kolom.map { (_, ambil) -> ambil(o).ifBlank { "-" } }
        }
        val table = ExportHelper.Table(laporan.judul, laporan.kolom.map { it.first }, rows)
        return withContext(Dispatchers.IO) {
            runCatching {
                if (excel) ExportHelper.toXlsx(this@LaporanActivity, table) else ExportHelper.toPdf(this@LaporanActivity, table)
            }.getOrNull()
        }
    }

    private fun showHasil(file: File) {
        AlertDialog.Builder(this)
            .setTitle("Laporan siap")
            .setMessage("File ${file.name} berhasil dibuat (${file.length() / 1024 + 1} KB).")
            .setPositiveButton("Buka") { _, _ ->
                try {
                    startActivity(ExportHelper.openIntent(this, file))
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(this, "Tidak ada aplikasi untuk membuka file ini. Gunakan Bagikan.", Toast.LENGTH_LONG).show()
                }
            }
            .setNeutralButton("Bagikan") { _, _ -> startActivity(ExportHelper.shareIntent(this, file)) }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun persen(a: Int, b: Int) = if (b == 0) "0%" else "${a * 100 / b}%"

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
