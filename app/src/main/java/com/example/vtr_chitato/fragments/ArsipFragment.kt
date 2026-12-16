package com.example.vtr_chitato.fragments

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.DetailPelatihanActivity
import com.example.vtr_chitato.R
import com.example.vtr_chitato.adapter.DokumenAdapter
import com.example.vtr_chitato.adapter.PelatihanAdapter
import com.example.vtr_chitato.databinding.FragmentArsipBinding
import com.example.vtr_chitato.model.PelatihanItem
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.util.ChipHelper
import com.example.vtr_chitato.util.FormDialog
import com.example.vtr_chitato.util.FormDialog.Field
import com.example.vtr_chitato.util.Fmt
import com.example.vtr_chitato.viewmodel.DataListViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * ArsipFragment — Arsip & Dokumen Disnaker (ListView).
 *
 * Tab "Dokumen & SK Dinas": dokumen PDF di Supabase (tabel `dokumen` + Storage bucket `dokumen`).
 *  - Semua role : cari, filter kategori, buka & bagikan PDF
 *  - Admin/Staf : upload PDF baru, ubah data, ganti file
 *  - Admin      : hapus dokumen
 * Tab "Riwayat Pelatihan": pelatihan berstatus selesai (CustomAdapter PelatihanAdapter).
 */
class ArsipFragment : Fragment() {
    private var _binding: FragmentArsipBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DataListViewModel by viewModels()
    private lateinit var session: SessionManager
    private lateinit var dokumenAdapter: DokumenAdapter

    private var isDokumenTabActive = true

    /** Dokumen yang filenya akan diganti; null = upload dokumen baru */
    private var targetGanti: JSONObject? = null

    private val pilihPdf = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = targetGanti
        targetGanti = null
        if (uri != null) prosesFileDipilih(uri, target)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentArsipBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        session = SessionManager(requireContext())
        dokumenAdapter = DokumenAdapter(requireContext())

        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbarArsip)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.title_arsip)
            setDisplayHomeAsUpEnabled(false)
        }

        binding.etSearchDokumen.doAfterTextChanged { viewModel.setQuery(it.toString().trim()) }
        ChipHelper.build(
            binding.chipGroupKategori, layoutInflater,
            listOf("Semua" to null) + KATEGORI.map { it to it },
            viewModel.state.value?.filter
        ) { viewModel.setFilter(it) }
        binding.fabUploadDokumen.setOnClickListener { pilihFile(null) }

        binding.btnTabDokumen.setOnClickListener {
            if (!isDokumenTabActive) {
                isDokumenTabActive = true
                tampilkanTabDokumen()
            }
        }
        binding.btnTabRiwayat.setOnClickListener {
            if (isDokumenTabActive) {
                isDokumenTabActive = false
                updateTabUI()
                loadRiwayatPelatihan()
            }
        }

        viewModel.state.observe(viewLifecycleOwner) { if (isDokumenTabActive) renderDokumen(it) }
        tampilkanTabDokumen()
        viewModel.load(ENDPOINT)
    }

    private fun updateTabUI() {
        val ctx = requireContext()
        val aktif = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.brand_primary))
        val pasif = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.surface_card))
        val teksAktif = ContextCompat.getColor(ctx, R.color.white)
        val teksPasif = ContextCompat.getColor(ctx, R.color.text_secondary)
        binding.btnTabDokumen.backgroundTintList = if (isDokumenTabActive) aktif else pasif
        binding.btnTabDokumen.setTextColor(if (isDokumenTabActive) teksAktif else teksPasif)
        binding.btnTabRiwayat.backgroundTintList = if (isDokumenTabActive) pasif else aktif
        binding.btnTabRiwayat.setTextColor(if (isDokumenTabActive) teksPasif else teksAktif)

        binding.panelFilter.visibility = if (isDokumenTabActive) View.VISIBLE else View.GONE
        binding.fabUploadDokumen.visibility = if (isDokumenTabActive && session.isInternal) View.VISIBLE else View.GONE
        binding.tvEmptyArsip.visibility = View.GONE
        binding.pbArsip.visibility = View.GONE
    }

    // ── Tab Dokumen & SK Dinas ──────────────────────────────────────────────

    private fun tampilkanTabDokumen() {
        updateTabUI()
        binding.lvArsip.adapter = dokumenAdapter
        binding.lvArsip.setOnItemClickListener { _, _, position, _ -> onDokumenClick(dokumenAdapter.getItem(position)) }
        viewModel.state.value?.let { renderDokumen(it) }
    }

    private fun renderDokumen(state: DataListViewModel.ListState) {
        binding.pbArsip.visibility = if (state.loading && !state.loaded) View.VISIBLE else View.GONE
        val list = state.items
            .filter { state.filter == null || it.optString("kategori") == state.filter }
            .filter {
                state.query.isEmpty() || Fmt.str(it, "judul").contains(state.query, true) ||
                    Fmt.str(it, "nomor").contains(state.query, true)
            }
        dokumenAdapter.submit(list)
        binding.tvEmptyArsip.visibility = if (state.loaded && list.isEmpty()) View.VISIBLE else View.GONE
        binding.tvEmptyArsip.text = when {
            state.error != null && state.items.isEmpty() -> "Data dokumen belum bisa dimuat. Periksa koneksi internet."
            state.items.isEmpty() -> "Belum ada dokumen di arsip."
            else -> "Tidak ada dokumen yang cocok."
        }
    }

    private fun onDokumenClick(o: JSONObject) {
        val judul = Fmt.str(o, "judul")
        val adaFile = Fmt.str(o, "file_path").isNotBlank()
        val options = mutableListOf<Pair<String, () -> Unit>>()
        if (adaFile) {
            options.add("Buka PDF" to { bukaAtauBagikan(o, bagikan = false) })
            options.add("Bagikan PDF" to { bukaAtauBagikan(o, bagikan = true) })
        }
        options.add("Lihat detail" to {
            AlertDialog.Builder(requireContext())
                .setTitle(judul)
                .setMessage(
                    "Nomor: ${Fmt.str(o, "nomor").ifBlank { "-" }}\n" +
                        "Kategori: ${Fmt.str(o, "kategori")}\n" +
                        "Tanggal: ${Fmt.tanggal(Fmt.str(o, "tanggal"))}\n" +
                        "File: ${if (adaFile) "${Fmt.str(o, "file_nama")} (${DokumenAdapter.ukuran(o.optLong("file_ukuran"))})" else "belum dilampirkan"}\n" +
                        "Diunggah: ${Fmt.waktu(Fmt.str(o, "created_at"))}"
                )
                .setPositiveButton("Tutup", null).show()
        })
        if (session.isInternal) {
            options.add("Ubah data dokumen" to { showForm(o, null) })
            options.add((if (adaFile) "Ganti file PDF" else "Lampirkan file PDF") to { pilihFile(o) })
        }
        if (session.isAdmin) options.add("Hapus dokumen" to { konfirmasiHapus(o) })

        AlertDialog.Builder(requireContext())
            .setTitle(judul)
            .setItems(options.map { it.first }.toTypedArray()) { _, i -> options[i].second() }
            .show()
    }

    private fun pilihFile(target: JSONObject?) {
        targetGanti = target
        try {
            pilihPdf.launch(arrayOf("application/pdf"))
        } catch (e: ActivityNotFoundException) {
            toast("Tidak ada aplikasi pengelola file di perangkat ini")
        }
    }

    /** Data file PDF yang dipilih dari penyimpanan HP */
    private data class FilePdf(val uri: Uri, val nama: String, val ukuran: Long)

    private fun prosesFileDipilih(uri: Uri, target: JSONObject?) {
        val resolver = requireContext().contentResolver
        var nama = "dokumen.pdf"
        var ukuran = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                if (!c.isNull(0)) nama = c.getString(0)
                if (!c.isNull(1)) ukuran = c.getLong(1)
            }
        }
        val mime = resolver.getType(uri)
        if (mime != "application/pdf" && !nama.endsWith(".pdf", ignoreCase = true)) {
            toast("File harus berformat PDF")
            return
        }
        if (ukuran > MAKS_UKURAN) {
            toast("Ukuran file maksimal 10 MB")
            return
        }
        val file = FilePdf(uri, nama, ukuran)
        if (target == null) showForm(null, file) else gantiFile(target, file)
    }

    /** Form data dokumen. [file] diisi saat upload dokumen baru. */
    private fun showForm(o: JSONObject?, file: FilePdf?) {
        val isEdit = o != null
        val judulAwal = o?.let { Fmt.str(it, "judul") } ?: file?.nama?.removeSuffix(".pdf")?.removeSuffix(".PDF").orEmpty()
        FormDialog.show(
            requireContext(), if (isEdit) "Ubah Data Dokumen" else "Upload Dokumen", listOf(
                Field.text("judul", "Judul Dokumen", judulAwal, required = true),
                Field.text("nomor", "Nomor Surat / SK", o?.let { Fmt.str(it, "nomor") } ?: "", "Contoh: 560/DISNAKER/SK/2026"),
                Field.select("kategori", "Kategori", KATEGORI, o?.optString("kategori") ?: KATEGORI.first()),
                Field.date("tanggal", "Tanggal Dokumen", o?.let { Fmt.str(it, "tanggal") } ?: LocalDate.now().toString())
            ),
            if (isEdit) "Simpan" else "Upload"
        ) { v ->
            val json = JSONObject().apply {
                put("judul", v["judul"])
                put("nomor", v["nomor"].takeUnless { it.isNullOrBlank() } ?: JSONObject.NULL)
                put("kategori", v["kategori"])
                put("tanggal", v["tanggal"].takeUnless { it.isNullOrBlank() } ?: JSONObject.NULL)
            }
            if (isEdit) {
                jalankan("Menyimpan…", AktivitasLogger.UBAH, "Mengubah dokumen: ${v["judul"]}", "Data dokumen diperbarui") {
                    SupabaseHelper.patch("dokumen?id=eq.${o!!.optInt("id")}", json)
                }
            } else {
                jalankan("Mengunggah PDF…", AktivitasLogger.TAMBAH, "Upload dokumen: ${v["judul"]}", "Dokumen berhasil diunggah") {
                    val path = uploadPdf(file!!).getOrElse { return@jalankan Result.failure<Unit>(it) }
                    json.put("file_path", path)
                    json.put("file_nama", file.nama)
                    json.put("file_ukuran", file.ukuran)
                    json.put("created_by", session.userId)
                    // Jika data gagal disimpan, hapus lagi file-nya agar tidak ada file yatim di Storage
                    SupabaseHelper.post("dokumen", json).onFailure { SupabaseHelper.deleteFile(BUCKET, path) }
                }
            }
        }
    }

    private fun gantiFile(o: JSONObject, file: FilePdf) {
        val lama = Fmt.str(o, "file_path")
        val judul = Fmt.str(o, "judul")
        jalankan("Mengunggah PDF…", AktivitasLogger.UBAH, "Mengganti file dokumen: $judul", "File dokumen diperbarui") {
            val path = uploadPdf(file).getOrElse { return@jalankan Result.failure<Unit>(it) }
            val json = JSONObject().put("file_path", path).put("file_nama", file.nama).put("file_ukuran", file.ukuran)
            SupabaseHelper.patch("dokumen?id=eq.${o.optInt("id")}", json)
                .onSuccess { if (lama.isNotBlank()) SupabaseHelper.deleteFile(BUCKET, lama) }
                .onFailure { SupabaseHelper.deleteFile(BUCKET, path) }
        }
    }

    /** Upload PDF ke Storage, mengembalikan path file di bucket */
    private suspend fun uploadPdf(file: FilePdf): Result<String> {
        val resolver = requireContext().applicationContext.contentResolver
        val bytes = withContext(Dispatchers.IO) {
            runCatching { resolver.openInputStream(file.uri)?.use { it.readBytes() } }.getOrNull()
        } ?: return Result.failure(IllegalStateException("File tidak bisa dibaca"))
        if (bytes.size > MAKS_UKURAN) return Result.failure(IllegalStateException("Ukuran file maksimal 10 MB"))
        val path = "${System.currentTimeMillis()}_${namaAman(file.nama)}"
        return SupabaseHelper.upload(BUCKET, path, bytes, "application/pdf").map { path }
    }

    private fun konfirmasiHapus(o: JSONObject) {
        val judul = Fmt.str(o, "judul")
        AlertDialog.Builder(requireContext())
            .setTitle("Hapus Dokumen")
            .setMessage("Yakin ingin menghapus \"$judul\" beserta file PDF-nya? Dokumen yang dihapus tidak dapat dikembalikan.")
            .setPositiveButton("Hapus") { _, _ ->
                jalankan("Menghapus…", AktivitasLogger.HAPUS, "Menghapus dokumen: $judul", "Dokumen dihapus") {
                    SupabaseHelper.delete("dokumen?id=eq.${o.optInt("id")}").onSuccess {
                        Fmt.str(o, "file_path").takeIf { it.isNotBlank() }?.let { SupabaseHelper.deleteFile(BUCKET, it) }
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    /** Unduh PDF ke cache lalu buka dengan aplikasi PDF / bagikan */
    private fun bukaAtauBagikan(o: JSONObject, bagikan: Boolean) {
        val path = Fmt.str(o, "file_path")
        val ctx = requireContext().applicationContext
        val tujuan = File(File(ctx.cacheDir, "dokumen"), path)
        val proses = prosesDialog("Mengunduh PDF…")
        viewLifecycleOwner.lifecycleScope.launch {
            val hasil = if (tujuan.exists() && tujuan.length() > 0) Result.success(tujuan)
            else SupabaseHelper.download(SupabaseHelper.publicUrl(BUCKET, path), tujuan)
            proses.dismiss()
            val file = hasil.getOrElse {
                tujuan.delete()
                toast("Gagal mengunduh dokumen. Periksa koneksi internet.")
                return@launch
            }
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
            if (bagikan) {
                val kirim = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, Fmt.str(o, "judul"))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(kirim, "Bagikan dokumen"))
            } else {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                } catch (e: ActivityNotFoundException) {
                    toast("Tidak ada aplikasi pembuka PDF. Gunakan Bagikan PDF.")
                }
            }
        }
    }

    /** Jalankan aksi ke Supabase dengan dialog proses, lalu catat aktivitas & muat ulang daftar */
    private fun jalankan(proses: String, aksi: String, keterangan: String, sukses: String, call: suspend () -> Result<*>) {
        val dialog = prosesDialog(proses)
        val ctx = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val hasil = call()
            dialog.dismiss()
            hasil.onSuccess {
                AktivitasLogger.log(ctx, aksi, "Arsip", keterangan)
                toast(sukses)
                viewModel.load(ENDPOINT, force = true)
            }.onFailure {
                Toast.makeText(ctx, "Gagal: ${it.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun prosesDialog(pesan: String): AlertDialog {
        val ctx = requireContext()
        val pad = (20 * resources.displayMetrics.density).toInt()
        val isi = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(pad, pad, pad, pad)
            addView(ProgressBar(ctx).apply {
                indeterminateTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.brand_primary))
            })
            addView(TextView(ctx).apply {
                text = pesan
                setPadding(pad, 0, 0, 0)
                gravity = android.view.Gravity.CENTER_VERTICAL
                setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        return AlertDialog.Builder(ctx).setView(isi).setCancelable(false).show()
    }

    private fun toast(pesan: String) {
        context?.let { Toast.makeText(it, pesan, Toast.LENGTH_SHORT).show() }
    }

    // ── Tab Riwayat Pelatihan ───────────────────────────────────────────────

    /**
     * Data pelatihan berstatus "selesai" dari Supabase, ditampilkan dengan
     * CustomAdapter (PelatihanAdapter — BaseAdapter untuk ListView).
     */
    private fun loadRiwayatPelatihan() {
        binding.lvArsip.adapter = null
        binding.pbArsip.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            val result = SupabaseHelper.get(
                "pelatihan?status=eq.selesai&status_verifikasi=eq.disetujui&select=*&order=tanggal_selesai.desc.nullslast"
            )
            val b = _binding ?: return@launch
            if (isDokumenTabActive) return@launch // pengguna sudah pindah tab
            b.pbArsip.visibility = View.GONE
            val arr = result.getOrNull()
            if (arr == null) {
                b.tvEmptyArsip.text = "Riwayat pelatihan belum bisa dimuat. Periksa koneksi internet."
                b.tvEmptyArsip.visibility = View.VISIBLE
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
            b.tvEmptyArsip.text = "Belum ada pelatihan yang selesai."
            b.tvEmptyArsip.visibility = if (riwayatPelatihan.isEmpty()) View.VISIBLE else View.GONE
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

    companion object {
        private const val ENDPOINT = "dokumen?select=*&order=tanggal.desc.nullslast,id.desc"
        private const val BUCKET = "dokumen"
        private const val MAKS_UKURAN = 10L * 1024 * 1024
        val KATEGORI = listOf("SK", "Laporan", "Berita Acara", "MoU", "Lainnya")

        /** "SK Kadis (final).pdf" → "SK_Kadis_final_.pdf" — aman dipakai sebagai nama file di Storage */
        fun namaAman(nama: String): String {
            val dasar = nama.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_', '.').take(80).ifBlank { "dokumen" }
            return if (dasar.endsWith(".pdf", ignoreCase = true)) dasar else "$dasar.pdf"
        }
    }
}
