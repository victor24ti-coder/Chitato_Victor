package com.example.vtr_chitato

import com.example.vtr_chitato.util.QrSertifikat
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrSertifikatTest {

    @Test
    fun qrYangDibuatBisaDibacaKembali() {
        val ukuran = 600
        val m = QrSertifikat.matrix(QrSertifikat.isi(12), ukuran)
        val piksel = IntArray(ukuran * ukuran) { i ->
            if (m.get(i % ukuran, i / ukuran)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        val gambar = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(ukuran, ukuran, piksel)))
        assertEquals(12, QrSertifikat.bacaId(QRCodeReader().decode(gambar).text))
    }

    @Test
    fun qrLainDitolak() {
        listOf(
            null, "", "https://example.com", "12", "SIMANDAT:SERTIFIKAT:", "SIMANDAT:SERTIFIKAT:abc",
            "SIMANDAT:SERTIFIKAT:-1", "SIMANDAT:SERTIFIKAT:0", "SIMANDAT:SERTIFIKAT:1&select=*",
            "SIMANDAT:SERTIFIKAT:99999999999"
        ).forEach { assertNull("Seharusnya ditolak: $it", QrSertifikat.bacaId(it)) }
    }

    @Test
    fun hanyaSertifikatDisetujuiDanKompetenYangSah() {
        assertTrue(QrSertifikat.sah("disetujui", "kompeten"))
        assertFalse(QrSertifikat.sah("menunggu", "kompeten"))
        assertFalse(QrSertifikat.sah("ditolak", "kompeten"))
        assertFalse(QrSertifikat.sah("disetujui", "belum kompeten"))
    }
}
