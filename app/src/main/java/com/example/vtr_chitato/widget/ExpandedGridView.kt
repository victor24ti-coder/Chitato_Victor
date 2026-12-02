package com.example.vtr_chitato.widget

import android.content.Context
import android.util.AttributeSet
import android.widget.GridView

/**
 * ExpandedGridView — GridView yang menampilkan SEMUA item tanpa scroll sendiri,
 * sehingga aman diletakkan di dalam NestedScrollView (misal menu modul Dashboard).
 */
class ExpandedGridView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : GridView(context, attrs, defStyleAttr) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Ukur dengan tinggi "tak terbatas" agar seluruh baris ikut tergambar
        val expandSpec = MeasureSpec.makeMeasureSpec(Int.MAX_VALUE shr 2, MeasureSpec.AT_MOST)
        super.onMeasure(widthMeasureSpec, expandSpec)
    }
}
