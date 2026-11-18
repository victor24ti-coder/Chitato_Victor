package com.example.vtr_chitato.model

data class PelatihanItem(
    val id: Int,
    val nama: String,
    val lpk: String,
    val peserta: Int,
    val tanggal: String,
    val status: String, // "Berjalan" atau "Selesai"
    val iconResId: Int
)
