package com.example.vtr_chitato

import com.example.vtr_chitato.util.ExportHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/** Memastikan file Excel (.xlsx) buatan ExportHelper valid & berisi data yang benar */
class ExportHelperTest {

    private fun unzip(bytes: ByteArray): Map<String, String> {
        val files = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                files[e.name] = zip.readBytes().toString(Charsets.UTF_8)
                e = zip.nextEntry
            }
        }
        return files
    }

    @Test
    fun xlsx_berisiSemuaBagianWajib_danXmlValid() {
        val table = ExportHelper.Table(
            "Data Pelatihan",
            listOf("Nama", "Kuota", "NIK"),
            listOf(
                listOf("Las & Fabrikasi <Dasar>", "20", "1471010101990001"),
                listOf("Web \"Laravel\"", "15", "0012")
            )
        )
        val out = ByteArrayOutputStream()
        ExportHelper.writeXlsx(out, table)
        val files = unzip(out.toByteArray())

        listOf(
            "[Content_Types].xml", "_rels/.rels", "xl/workbook.xml",
            "xl/_rels/workbook.xml.rels", "xl/styles.xml", "xl/worksheets/sheet1.xml"
        ).forEach { assertTrue("Bagian $it harus ada", files.containsKey(it)) }

        // Semua XML harus well-formed (karakter & < > " sudah di-escape)
        val parser = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        files.values.forEach { parser.parse(ByteArrayInputStream(it.toByteArray())) }

        val sheet = files.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("Las &amp; Fabrikasi &lt;Dasar&gt;"))
        // Angka biasa disimpan sebagai angka, NIK & angka berawalan 0 tetap teks
        assertTrue(sheet.contains("<c r=\"B5\"><v>20</v></c>"))
        assertTrue(sheet.contains("1471010101990001</t>"))
        assertTrue(sheet.contains(">0012</t>"))
    }

    @Test
    fun namaKolom_sesuaiFormatExcel() {
        assertEquals("A", ExportHelper.colName(0))
        assertEquals("Z", ExportHelper.colName(25))
        assertEquals("AA", ExportHelper.colName(26))
        assertEquals("AZ", ExportHelper.colName(51))
    }
}
