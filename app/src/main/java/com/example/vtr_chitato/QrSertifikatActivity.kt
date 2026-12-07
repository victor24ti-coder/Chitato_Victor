package com.example.vtr_chitato

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.databinding.ActivityQrSertifikatBinding
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.util.Fmt
import com.example.vtr_chitato.util.QrSertifikat
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * QrSertifikatActivity — menampilkan QR Code satu sertifikat (Generate QR, Pertemuan 14).
 * QR hanya dibuat untuk sertifikat yang sudah disetujui dan hasilnya kompeten.
 */
class QrSertifikatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityQrSertifikatBinding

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

        muat(intent.getIntExtra(EXTRA_ID, 0))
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
