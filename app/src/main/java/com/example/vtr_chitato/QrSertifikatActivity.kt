package com.example.vtr_chitato

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.databinding.ActivityQrSertifikatBinding
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.util.Fmt
import com.example.vtr_chitato.util.QrSertifikat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.OutputStream

/**
 * QrSertifikatActivity — menampilkan QR Code satu sertifikat (Generate QR, Pertemuan 14).
 * QR hanya dibuat untuk sertifikat yang sudah disetujui dan hasilnya kompeten.
 * Gambar QR bisa dibagikan atau disimpan untuk ditempel di sertifikat cetak.
 */
class QrSertifikatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityQrSertifikatBinding
    private val sertifikatId by lazy { intent.getIntExtra(EXTRA_ID, 0) }
    private val namaFile get() = "QR_Sertifikat_$sertifikatId.png"

    /** Pengguna memilih sendiri lokasi simpan, jadi tidak perlu izin penyimpanan */
    private val simpanLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
            if (uri != null) simpan(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQrSertifikatBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = "QR Sertifikat"
            setDisplayHomeAsUpEnabled(true)
        }
        binding.toolbar.navigationIcon?.setTint(ContextCompat.getColor(this, R.color.white))
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.btnBagikan.setOnClickListener { bagikan() }
        binding.btnSimpan.setOnClickListener { simpanLauncher.launch(namaFile) }

        muat(sertifikatId)
    }

    private fun muat(id: Int) {
        lifecycleScope.launch {
            val hasil = SupabaseHelper.get("sertifikasi?id=eq.$id&select=*")
            binding.progress.visibility = View.GONE
            val o = hasil.getOrNull()?.optJSONObject(0)
            when {
                hasil.isFailure -> tampilkanPesan("Gagal memuat data. Periksa koneksi internet.")
                o == null -> tampilkanPesan("Data sertifikat tidak ditemukan.")
                !QrSertifikat.sah(o.optString("status_verifikasi"), o.optString("hasil")) ->
                    tampilkanPesan("QR hanya tersedia untuk sertifikat kompeten yang sudah disetujui Disnaker.")
                else -> tampilkanQr(id, o)
            }
        }
    }

    private fun tampilkanQr(id: Int, o: JSONObject) {
        binding.ivQrCode.setImageBitmap(QrSertifikat.bitmap(QrSertifikat.isi(id)))
        binding.tvNama.text = Fmt.str(o, "nama_peserta")
        binding.tvPelatihan.text = Fmt.str(o, "nama_pelatihan")
        binding.tvNomor.text = Fmt.str(o, "nomor_sertifikat").ifBlank { "Nomor belum diisi" }
        binding.cardQr.visibility = View.VISIBLE
    }

    private fun tulisPng(out: OutputStream) {
        check(QrSertifikat.bitmap(QrSertifikat.isi(sertifikatId), 1000).compress(Bitmap.CompressFormat.PNG, 100, out))
    }

    private fun bagikan() {
        lifecycleScope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(cacheDir, "qr").apply { mkdirs() }
                    File(dir, namaFile).also { f -> f.outputStream().use { tulisPng(it) } }
                }.getOrNull()
            }
            if (file == null) {
                toast("Gagal membuat gambar QR")
                return@launch
            }
            val uri = FileProvider.getUriForFile(this@QrSertifikatActivity, "$packageName.fileprovider", file)
            val kirim = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(null, uri) // agar pratinjau gambar tampil di menu bagikan
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(kirim, "Bagikan QR sertifikat"))
        }
    }

    private fun simpan(uri: Uri) {
        lifecycleScope.launch {
            val berhasil = withContext(Dispatchers.IO) {
                runCatching { checkNotNull(contentResolver.openOutputStream(uri)).use { tulisPng(it) } }.isSuccess
            }
            toast(if (berhasil) "Gambar QR disimpan" else "Gagal menyimpan gambar QR")
        }
    }

    private fun toast(pesan: String) = Toast.makeText(this, pesan, Toast.LENGTH_SHORT).show()

    private fun tampilkanPesan(pesan: String) {
        binding.tvPesan.text = pesan
        binding.tvPesan.visibility = View.VISIBLE
    }

    companion object {
        private const val EXTRA_ID = "sertifikasi_id"

        fun intent(context: Context, id: Int): Intent =
            Intent(context, QrSertifikatActivity::class.java).putExtra(EXTRA_ID, id)
    }
}
