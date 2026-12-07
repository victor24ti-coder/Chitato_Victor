package com.example.vtr_chitato.util

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter

/**
 * QrSertifikat — isi & gambar QR Code sertifikat (library ZXing, Pertemuan 14).
 *
 * QR hanya berisi kode "SIMANDAT:SERTIFIKAT:<id>", tanpa data pribadi peserta.
 * Data aslinya selalu diambil dari Supabase saat QR dipindai.
 */
object QrSertifikat {

    private const val PREFIX = "SIMANDAT:SERTIFIKAT:"

    fun isi(id: Int): String = "$PREFIX$id"

    /** Ambil id sertifikat dari hasil scan; null jika bukan QR sertifikat SIMANDAT */
    fun bacaId(teks: String?): Int? {
        val t = teks?.trim() ?: return null
        if (!t.startsWith(PREFIX)) return null
        val angka = t.removePrefix(PREFIX)
        if (angka.isEmpty() || !angka.all { it in '0'..'9' }) return null
        return angka.toIntOrNull()?.takeIf { it > 0 }
    }

    /** Sertifikat sah = sudah disetujui Disnaker dan pesertanya dinyatakan kompeten */
    fun sah(statusVerifikasi: String, hasil: String): Boolean =
        statusVerifikasi.equals("disetujui", ignoreCase = true) && hasil.equals("kompeten", ignoreCase = true)

    fun matrix(teks: String, ukuran: Int): BitMatrix = QRCodeWriter().encode(
        teks, BarcodeFormat.QR_CODE, ukuran, ukuran,
        mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
    )

    fun bitmap(teks: String, ukuran: Int = 600): Bitmap {
        val m = matrix(teks, ukuran)
        // setPixels sekaligus jauh lebih cepat daripada setPixel satu per satu
        val piksel = IntArray(ukuran * ukuran) { i ->
            if (m.get(i % ukuran, i / ukuran)) Color.BLACK else Color.WHITE
        }
        return Bitmap.createBitmap(ukuran, ukuran, Bitmap.Config.RGB_565).apply {
            setPixels(piksel, 0, ukuran, 0, 0, ukuran, ukuran)
        }
    }
}
