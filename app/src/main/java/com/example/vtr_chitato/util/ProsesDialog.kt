package com.example.vtr_chitato.util

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.vtr_chitato.R

/** ProsesDialog — dialog "sedang memproses" (upload/unduh) yang tidak bisa ditutup pengguna */
object ProsesDialog {
    fun show(context: Context, pesan: String): AlertDialog {
        val pad = (20 * context.resources.displayMetrics.density).toInt()
        val isi = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(pad, pad, pad, pad)
            addView(ProgressBar(context).apply {
                indeterminateTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.brand_primary))
            })
            addView(TextView(context).apply {
                text = pesan
                setPadding(pad, 0, 0, 0)
                gravity = Gravity.CENTER_VERTICAL
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        return AlertDialog.Builder(context).setView(isi).setCancelable(false).show()
    }
}
