package com.example.vtr_chitato.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.example.vtr_chitato.network.SupabaseHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.min

/**
 * FotoProfil — menyiapkan, menyimpan, dan memuat foto profil pengguna.
 * File foto disimpan di Supabase Storage (bucket `avatar`), lokasinya di kolom `users.foto_path`.
 */
object FotoProfil {

    const val BUCKET = "avatar"
    private const val UKURAN = 512 // foto dipotong persegi 512×512 px agar ringan (±50 KB)

    /** Folder cache foto; juga didaftarkan di FileProvider (res/xml/file_paths.xml) */
    fun folder(context: Context) = File(context.cacheDir, "foto").apply { mkdirs() }

    /** Gambar dari kamera/galeri → JPEG persegi 512 px, posisi sesuai EXIF (tidak miring) */
    suspend fun siapkan(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val batas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, batas) }
        require(batas.outWidth > 0 && batas.outHeight > 0) { "File bukan gambar" }

        // Perkecil saat decode supaya foto kamera beresolusi besar tidak menghabiskan memori
        var sample = 1
        while (min(batas.outWidth, batas.outHeight) / (sample * 2) >= UKURAN) sample *= 2
        val asli = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Gambar tidak bisa dibaca")

        val derajat = runCatching {
            resolver.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }
        }.getOrNull() ?: 0f

        val sisi = min(asli.width, asli.height)
        val skala = min(1f, UKURAN.toFloat() / sisi)
        val matrix = Matrix().apply {
            postRotate(derajat)
            postScale(skala, skala)
        }
        val persegi = Bitmap.createBitmap(asli, (asli.width - sisi) / 2, (asli.height - sisi) / 2, sisi, sisi, matrix, true)
        ByteArrayOutputStream().use { out ->
            persegi.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.toByteArray()
        }
    }

    /** Simpan salinan lokal agar foto tidak perlu diunduh ulang */
    suspend fun simpanCache(context: Context, path: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        runCatching { File(folder(context), path).writeBytes(bytes) }
    }

    /** Muat foto dari cache, atau unduh dari Supabase jika belum ada. Null jika gagal. */
    suspend fun muat(context: Context, path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(folder(context), path)
        if (!file.exists() || file.length() == 0L) {
            SupabaseHelper.download(SupabaseHelper.publicUrl(BUCKET, path), file).onFailure {
                file.delete()
                return null
            }
        }
        return withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path) }
    }
}
