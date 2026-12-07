package com.example.vtr_chitato

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.databinding.ActivityScanSertifikatBinding
import com.example.vtr_chitato.databinding.BottomSheetHasilScanBinding
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.util.Fmt
import com.example.vtr_chitato.util.QrSertifikat
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * ScanSertifikatActivity — memeriksa keaslian sertifikat dengan memindai QR Code
 * (CameraX + ML Kit, Pertemuan 14). Hasil scan dicocokkan ke tabel `sertifikasi`
 * di Supabase, lalu ditampilkan dalam Bottom Sheet. Bisa dipakai semua role.
 */
class ScanSertifikatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityScanSertifikatBinding
    private lateinit var cameraExecutor: ExecutorService
    private var kameraAktif = false
    private var sheet: BottomSheetDialog? = null

    /** true selama satu QR sedang diperiksa / hasilnya masih tampil, agar tidak terbaca berulang */
    @Volatile
    private var sedangMemeriksa = false

    private val scanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
    )

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { diizinkan ->
            if (diizinkan) mulaiKamera() else tampilkanIzinDitolak()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityScanSertifikatBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = "Scan Sertifikat"
            setDisplayHomeAsUpEnabled(true)
        }
        binding.toolbar.navigationIcon?.setTint(ContextCompat.getColor(this, R.color.white))
        binding.toolbar.setNavigationOnClickListener { finish() }

        cameraExecutor = Executors.newSingleThreadExecutor()
        if (izinKameraAda()) mulaiKamera()
        else if (savedInstanceState == null) permissionLauncher.launch(Manifest.permission.CAMERA)
        else tampilkanIzinDitolak()
    }

    override fun onResume() {
        super.onResume()
        // Pengguna mungkin baru mengaktifkan izin dari halaman Pengaturan
        if (!kameraAktif && binding.panelPesan.visibility == View.VISIBLE && izinKameraAda()) mulaiKamera()
    }

    private fun izinKameraAda() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun tampilkanIzinDitolak() {
        binding.tvPesan.text = "Izin kamera diperlukan untuk memindai QR sertifikat."
        binding.panelPesan.visibility = View.VISIBLE
        binding.btnIzin.visibility = View.VISIBLE
        binding.btnIzin.setOnClickListener {
            if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            } else {
                // Ditolak permanen: dialog izin tidak muncul lagi, arahkan ke Pengaturan aplikasi
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
                )
            }
        }
    }

    private fun tampilkanKameraGagal() {
        kameraAktif = false
        binding.tvPesan.text = "Kamera tidak dapat dibuka di perangkat ini."
        binding.btnIzin.visibility = View.GONE
        binding.panelPesan.visibility = View.VISIBLE
    }

    private fun mulaiKamera() {
        kameraAktif = true
        binding.panelPesan.visibility = View.GONE
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (isFinishing || isDestroyed) return@addListener
            try {
                val provider = future.get()
                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(binding.previewView.surfaceProvider)
                val analisis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analisis.setAnalyzer(cameraExecutor) { pindai(it) }

                val kamera = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) CameraSelector.DEFAULT_BACK_CAMERA
                else CameraSelector.DEFAULT_FRONT_CAMERA
                provider.unbindAll()
                provider.bindToLifecycle(this, kamera, preview, analisis)
            } catch (e: Exception) {
                Log.e("ScanSertifikat", "Gagal memulai kamera", e)
                tampilkanKameraGagal()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /** Dipanggil CameraX untuk setiap frame. ImageProxy wajib ditutup agar frame berikutnya masuk. */
    @OptIn(ExperimentalGetImage::class)
    private fun pindai(frame: ImageProxy) {
        val gambar = frame.image
        if (gambar == null || sedangMemeriksa) {
            frame.close()
            return
        }
        scanner.process(InputImage.fromMediaImage(gambar, frame.imageInfo.rotationDegrees))
            .addOnSuccessListener { hasil ->
                // Callback ini berjalan di main thread; halaman bisa saja sudah ditutup
                val teks = hasil.firstOrNull()?.rawValue
                if (teks != null && !sedangMemeriksa && !isFinishing && !isDestroyed) periksa(teks)
            }
            .addOnCompleteListener { frame.close() }
    }

    private fun periksa(teks: String) {
        sedangMemeriksa = true
        val id = QrSertifikat.bacaId(teks)
        if (id == null) {
            tampilkanHasil(Hasil.TIDAK_VALID, "QR ini bukan QR sertifikat SIMANDAT.")
            return
        }
        binding.tvPetunjuk.text = "Memeriksa sertifikat…"
        lifecycleScope.launch {
            val respons = SupabaseHelper.get("sertifikasi?id=eq.$id&select=*")
            val o = respons.getOrNull()?.optJSONObject(0)
            when {
                // Gangguan jaringan tidak boleh dianggap sertifikat palsu
                respons.isFailure -> tampilkanHasil(
                    Hasil.GAGAL, "Data belum bisa diperiksa. Periksa koneksi internet, lalu scan lagi."
                )
                o == null -> tampilkanHasil(Hasil.TIDAK_VALID, "Sertifikat tidak terdaftar di data Disnaker.")
                !QrSertifikat.sah(o.optString("status_verifikasi"), o.optString("hasil")) ->
                    tampilkanHasil(Hasil.TIDAK_VALID, "Sertifikat ini belum disetujui Disnaker atau pesertanya belum kompeten.")
                else -> {
                    AktivitasLogger.log(
                        this@ScanSertifikatActivity, AktivitasLogger.VERIFIKASI, "Sertifikasi",
                        "Scan QR sertifikat: ${Fmt.str(o, "nama_peserta")}"
                    )
                    tampilkanHasil(Hasil.VALID, "Cocokkan data berikut dengan sertifikat yang diperiksa.", o)
                }
            }
        }
    }

    private enum class Hasil(val judul: String, val bg: Int, val warna: Int) {
        VALID("Sertifikat Valid", R.drawable.bg_badge_working, R.color.badge_working_text),
        TIDAK_VALID("Sertifikat Tidak Valid", R.drawable.bg_badge_rejected, R.color.badge_rejected_text),
        GAGAL("Gagal Memeriksa", R.drawable.bg_badge_running, R.color.badge_running_text)
    }

    private fun tampilkanHasil(hasil: Hasil, pesan: String, o: JSONObject? = null) {
        val b = BottomSheetHasilScanBinding.inflate(layoutInflater)
        b.tvHasil.text = hasil.judul
        b.tvHasil.setBackgroundResource(hasil.bg)
        b.tvHasil.setTextColor(getColor(hasil.warna))
        b.tvKeterangan.text = pesan
        if (o != null) {
            b.panelData.visibility = View.VISIBLE
            b.tvNama.text = Fmt.str(o, "nama_peserta")
            b.tvRincian.text = listOf(
                "Pelatihan" to Fmt.str(o, "nama_pelatihan"),
                "Skema" to Fmt.str(o, "skema"),
                "Nomor" to Fmt.str(o, "nomor_sertifikat"),
                "Tanggal terbit" to Fmt.tanggal(Fmt.str(o, "tanggal_terbit"))
            ).joinToString("\n") { (label, nilai) -> "$label: ${nilai.ifBlank { "-" }}" }
        }
        sheet = BottomSheetDialog(this).apply {
            setContentView(b.root)
            b.btnScanLagi.setOnClickListener { dismiss() }
            setOnDismissListener {
                binding.tvPetunjuk.text = getString(R.string.scan_petunjuk)
                sedangMemeriksa = false
            }
            show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        sheet?.dismiss()
        scanner.close()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
    }
}
