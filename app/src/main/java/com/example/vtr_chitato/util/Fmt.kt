package com.example.vtr_chitato.util

import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Fmt — format tanggal & angka ke gaya Indonesia */
object Fmt {
    private val indo = Locale("id", "ID")
    private val tglFormat = DateTimeFormatter.ofPattern("dd MMM yyyy", indo)
    private val waktuFormat = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", indo)

    /** "2026-06-01" → "01 Jun 2026" (jika gagal, kembalikan teks asli) */
    fun tanggal(iso: String?): String {
        if (iso.isNullOrBlank() || iso == "null") return "-"
        return runCatching { LocalDate.parse(iso.take(10)).format(tglFormat) }.getOrDefault(iso)
    }

    /** "2026-06-01" & "2026-06-30" → "01 Jun 2026 – 30 Jun 2026" */
    fun periode(mulai: String?, selesai: String?): String = "${tanggal(mulai)} – ${tanggal(selesai)}"

    /** Timestamp Supabase (timestamptz) → "02 Des 2026, 14:05" waktu lokal */
    fun waktu(ts: String?): String {
        if (ts.isNullOrBlank() || ts == "null") return "-"
        return runCatching {
            OffsetDateTime.parse(ts).atZoneSameInstant(ZoneId.systemDefault()).format(waktuFormat)
        }.getOrDefault(ts)
    }

    /** 4120 → "4.120" */
    fun angka(n: Int): String = String.format(indo, "%,d", n)

    /** Ambil string dari JSON, kosong jika null */
    fun str(o: org.json.JSONObject, key: String): String =
        if (o.isNull(key)) "" else o.optString(key, "")
}
