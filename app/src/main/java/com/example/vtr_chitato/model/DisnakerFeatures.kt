package com.example.vtr_chitato.model

data class PemaganganItem(
    val id: Int,
    val judul: String,
    val perusahaan: String,
    val lokasi: String,
    val kuota: Int,
    val periode: String,
    val status: String // "Pendaftaran", "Berjalan", "Selesai"
)

data class LpkItem(
    val id: Int,
    val namaLpk: String,
    val kejuruan: String,
    val akreditasi: String,
    val alamat: String,
    val jumlahSiswa: Int,
    val statusVerifikasi: String // "Terverifikasi", "Menunggu"
)

data class LowonganJobFair(
    val id: Int,
    val posisi: String,
    val perusahaan: String,
    val kuota: Int,
    val terisi: Int,
    val lokasi: String,
    val status: String // "Dibuka", "Proses Seleksi", "Ditutup"
)
