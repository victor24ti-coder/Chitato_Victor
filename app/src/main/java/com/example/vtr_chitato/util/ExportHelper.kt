package com.example.vtr_chitato.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * ExportHelper — membuat laporan Excel (.xlsx) dan PDF tanpa library tambahan.
 *
 *  - Excel : file .xlsx (Office Open XML) disusun manual lalu di-zip,
 *            bisa dibuka di Microsoft Excel, Google Sheets, WPS, dll.
 *  - PDF   : digambar dengan android.graphics.pdf.PdfDocument (A4 landscape),
 *            otomatis pindah halaman jika baris tidak muat.
 *
 * File disimpan di cache aplikasi lalu dibagikan lewat FileProvider.
 */
object ExportHelper {

    data class Table(
        val title: String,
        val headers: List<String>,
        val rows: List<List<String>>
    )

    private val stampFormat = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")
    private val printedFormat = DateTimeFormatter.ofPattern("dd MMMM yyyy, HH:mm", Locale("id", "ID"))

    private fun outputFile(context: Context, title: String, ext: String): File {
        val dir = File(context.cacheDir, "laporan").apply { mkdirs() }
        val safe = title.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')
        return File(dir, "Laporan_${safe}_${LocalDateTime.now().format(stampFormat)}.$ext")
    }

    // ── EXCEL (.xlsx) ───────────────────────────────────────────────────────

    fun toXlsx(context: Context, table: Table): File {
        val file = outputFile(context, table.title, "xlsx")
        FileOutputStream(file).use { writeXlsx(it, table) }
        return file
    }

    /** Menulis workbook .xlsx ke [out] (dipisah agar bisa diuji dengan unit test JVM) */
    fun writeXlsx(out: OutputStream, table: Table) {
        ZipOutputStream(out).use { zip ->
            fun entry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            entry("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>""")
            entry("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""")
            entry("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets><sheet name="${xml(table.title.take(31))}" sheetId="1" r:id="rId1"/></sheets>
</workbook>""")
            entry("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>""")
            // Style 1 = judul tebal besar, style 2 = header tabel (tebal, latar maroon, teks putih)
            entry("xl/styles.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<fonts count="3"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="14"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font></fonts>
<fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF9F1239"/></patternFill></fill></fills>
<borders count="1"><border/></borders>
<cellStyleXfs count="1"><xf/></cellStyleXfs>
<cellXfs count="3"><xf/><xf fontId="1" applyFont="1"/><xf fontId="2" fillId="2" applyFont="1" applyFill="1"/></cellXfs>
</styleSheet>""")
            entry("xl/worksheets/sheet1.xml", buildSheet(table))
        }
    }

    private fun buildSheet(table: Table): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        // Lebar kolom menyesuaikan isi terpanjang
        sb.append("<cols>")
        table.headers.forEachIndexed { i, h ->
            val longest = (table.rows.map { it.getOrElse(i) { "" }.length } + h.length).maxOrNull() ?: 10
            sb.append("""<col min="${i + 1}" max="${i + 1}" width="${(longest + 2).coerceIn(8, 50)}" customWidth="1"/>""")
        }
        sb.append("</cols><sheetData>")

        fun row(r: Int, cells: List<String>, style: Int) {
            sb.append("""<row r="$r">""")
            cells.forEachIndexed { c, v ->
                val ref = colName(c) + r
                val num = v.toDoubleOrNull()
                if (num != null && style == 0 && !v.startsWith("0") && v.length < 15) {
                    sb.append("""<c r="$ref"><v>$v</v></c>""")
                } else {
                    sb.append("""<c r="$ref" t="inlineStr" s="$style"><is><t xml:space="preserve">${xml(v)}</t></is></c>""")
                }
            }
            sb.append("</row>")
        }
        row(1, listOf("SIMANDAT DISNAKER — ${table.title}"), 1)
        row(2, listOf("Dicetak: ${LocalDateTime.now().format(printedFormat)} • ${table.rows.size} data"), 0)
        row(4, table.headers, 2)
        table.rows.forEachIndexed { i, cells -> row(5 + i, cells, 0) }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    internal fun colName(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A' + rem))
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    // ── PDF ─────────────────────────────────────────────────────────────────

    fun toPdf(context: Context, table: Table): File {
        val file = outputFile(context, table.title, "pdf")
        val pageW = 842   // A4 landscape (pt)
        val pageH = 595
        val margin = 36f
        val rowH = 20f
        val usableW = pageW - margin * 2

        val maroon = Color.parseColor("#9F1239")
        val titlePaint = Paint().apply { color = maroon; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val subPaint = Paint().apply { color = Color.DKGRAY; textSize = 10f; isAntiAlias = true }
        val headPaint = Paint().apply { color = Color.WHITE; textSize = 9.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val cellPaint = Paint().apply { color = Color.BLACK; textSize = 9f; isAntiAlias = true }
        val fill = Paint().apply { style = Paint.Style.FILL }
        val line = Paint().apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 0.7f }

        // Lebar kolom proporsional terhadap panjang isi (dibatasi min/max)
        val weights = table.headers.indices.map { i ->
            val avg = (table.rows.take(50).map { it.getOrElse(i) { "" }.length }.average().takeIf { !it.isNaN() } ?: 8.0)
            maxOf(avg, table.headers[i].length.toDouble()).coerceIn(4.0, 40.0)
        }
        val noW = 28f
        val colW = weights.map { (it / weights.sum() * (usableW - noW)).toFloat() }

        val doc = PdfDocument()
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f

        fun drawHeaderRow() {
            val c = page!!.canvas
            fill.color = maroon
            c.drawRect(margin, y, margin + usableW, y + rowH, fill)
            var x = margin
            c.drawText("No", x + 4, y + 13.5f, headPaint)
            x += noW
            table.headers.forEachIndexed { i, h ->
                c.drawText(ellipsize(h, headPaint, colW[i] - 8), x + 4, y + 13.5f, headPaint)
                x += colW[i]
            }
            y += rowH
        }

        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
            val c = page!!.canvas
            y = margin
            if (pageNo == 1) {
                c.drawText("SIMANDAT DISNAKER — Dinas Tenaga Kerja Provinsi Riau", margin, y + 4, subPaint)
                c.drawText(table.title, margin, y + 26, titlePaint)
                c.drawText("Dicetak: ${LocalDateTime.now().format(printedFormat)}   •   Jumlah data: ${table.rows.size}", margin, y + 42, subPaint)
                y += 56
            }
            drawHeaderRow()
            c.drawText("Halaman $pageNo", pageW - margin - 50, pageH - 18f, subPaint)
        }

        newPage()
        table.rows.forEachIndexed { index, cells ->
            if (y + rowH > pageH - margin) newPage()
            val c = page!!.canvas
            if (index % 2 == 1) {
                fill.color = Color.parseColor("#FFF7ED")
                c.drawRect(margin, y, margin + usableW, y + rowH, fill)
            }
            var x = margin
            c.drawText("${index + 1}", x + 4, y + 13.5f, cellPaint)
            x += noW
            cells.forEachIndexed { i, v ->
                if (i < colW.size) {
                    c.drawText(ellipsize(v, cellPaint, colW[i] - 8), x + 4, y + 13.5f, cellPaint)
                    x += colW[i]
                }
            }
            c.drawLine(margin, y + rowH, margin + usableW, y + rowH, line)
            y += rowH
        }
        if (table.rows.isEmpty()) page!!.canvas.drawText("Tidak ada data.", margin, y + 16, cellPaint)
        doc.finishPage(page)

        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun ellipsize(text: String, paint: Paint, maxW: Float): String {
        if (paint.measureText(text) <= maxW) return text
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + "…") > maxW) end--
        return text.substring(0, end) + "…"
    }

    // ── Berbagi / membuka file ──────────────────────────────────────────────

    fun uriOf(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun mimeOf(file: File) = if (file.extension == "pdf") "application/pdf"
    else "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    fun shareIntent(context: Context, file: File): Intent =
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = mimeOf(file)
                putExtra(Intent.EXTRA_STREAM, uriOf(context, file))
                putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension.replace('_', ' '))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, "Bagikan laporan"
        )

    fun openIntent(context: Context, file: File): Intent =
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uriOf(context, file), mimeOf(file))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
}
