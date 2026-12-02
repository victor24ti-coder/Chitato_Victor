package com.example.vtr_chitato.util

import android.graphics.Color
import android.graphics.Typeface
import com.github.mikephil.charting.animation.Easing
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.PercentFormatter
import com.github.mikephil.charting.formatter.ValueFormatter

/**
 * ChartStyle — gaya grafik MPAndroidChart yang seragam dengan color palette
 * grand design (Maroon #9F1239, Amber #F59E0B, netral abu).
 */
object ChartStyle {

    val MAROON = Color.parseColor("#9F1239")
    val AMBER = Color.parseColor("#F59E0B")
    val HIJAU = Color.parseColor("#15803D")
    val BIRU = Color.parseColor("#0284C7")
    val ABU = Color.parseColor("#9CA3AF")
    private val TEKS = Color.parseColor("#374151")
    private val GRID = Color.parseColor("#E2E8F0")

    val PALET = listOf(MAROON, AMBER, HIJAU, BIRU, ABU)

    private val integerFormatter = object : ValueFormatter() {
        override fun getFormattedValue(value: Float) = value.toInt().toString()
    }

    /** Pie / donut chart. [entries] = label → nilai */
    fun pie(chart: PieChart, entries: List<Pair<String, Float>>, colors: List<Int> = PALET, centerText: String = "") {
        val visible = entries.filter { it.second > 0f }
        if (visible.isEmpty()) {
            chart.clear()
            chart.setNoDataText("Belum ada data")
            chart.setNoDataTextColor(TEKS)
            return
        }
        val dataSet = PieDataSet(visible.map { PieEntry(it.second, it.first) }, "").apply {
            this.colors = visible.indices.map { colors[it % colors.size] }
            sliceSpace = 3f
            selectionShift = 6f
            valueTextSize = 12f
            valueTextColor = Color.WHITE
            valueTypeface = Typeface.DEFAULT_BOLD
        }
        chart.apply {
            data = PieData(dataSet).apply { setValueFormatter(PercentFormatter(chart)) }
            setUsePercentValues(true)
            description.isEnabled = false
            isDrawHoleEnabled = true
            holeRadius = 42f
            transparentCircleRadius = 47f
            setHoleColor(Color.TRANSPARENT)
            setDrawEntryLabels(false)
            this.centerText = centerText
            setCenterTextSize(13f)
            setCenterTextColor(MAROON)
            setCenterTextTypeface(Typeface.DEFAULT_BOLD)
            legend.apply {
                isEnabled = true
                isWordWrapEnabled = true
                textSize = 12f
                textColor = TEKS
                xEntrySpace = 14f
            }
            animateY(1000, Easing.EaseInOutQuad)
            invalidate()
        }
    }

    /** Bar chart satu seri. [entries] = label sumbu X → nilai */
    fun bar(chart: BarChart, entries: List<Pair<String, Float>>, color: Int = MAROON, label: String = "") {
        if (entries.isEmpty()) {
            chart.clear()
            chart.setNoDataText("Belum ada data")
            return
        }
        val set = BarDataSet(entries.mapIndexed { i, e -> BarEntry(i.toFloat(), e.second) }, label).apply {
            this.color = color
            valueTextSize = 10f
            valueTextColor = TEKS
            valueFormatter = integerFormatter
        }
        styleAxes(chart, entries.map { it.first })
        chart.data = BarData(set).apply { barWidth = 0.6f }
        chart.legend.isEnabled = label.isNotEmpty()
        chart.animateY(900, Easing.EaseInOutQuad)
        chart.invalidate()
    }

    /** Bar chart berkelompok 2 seri (misal Kuota vs Terisi) */
    fun groupedBar(
        chart: BarChart, labels: List<String>,
        seriesA: Pair<String, List<Float>>, seriesB: Pair<String, List<Float>>
    ) {
        if (labels.isEmpty()) {
            chart.clear()
            chart.setNoDataText("Belum ada data")
            return
        }
        val a = BarDataSet(seriesA.second.mapIndexed { i, v -> BarEntry(i.toFloat(), v) }, seriesA.first).apply {
            color = AMBER; valueFormatter = integerFormatter; valueTextSize = 9f
        }
        val b = BarDataSet(seriesB.second.mapIndexed { i, v -> BarEntry(i.toFloat(), v) }, seriesB.first).apply {
            color = MAROON; valueFormatter = integerFormatter; valueTextSize = 9f
        }
        val groupSpace = 0.3f
        val barSpace = 0.05f
        val barWidth = 0.3f // (0.3 + 0.05) * 2 + 0.3 = 1.0
        styleAxes(chart, labels)
        chart.data = BarData(a, b).apply { this.barWidth = barWidth }
        chart.xAxis.apply {
            setCenterAxisLabels(true)
            axisMinimum = 0f
            axisMaximum = labels.size.toFloat()
        }
        chart.groupBars(0f, groupSpace, barSpace)
        chart.legend.apply { isEnabled = true; textColor = TEKS; textSize = 12f }
        chart.animateY(900, Easing.EaseInOutQuad)
        chart.invalidate()
    }

    private fun styleAxes(chart: BarChart, labels: List<String>) {
        chart.description.isEnabled = false
        chart.setFitBars(true)
        chart.setScaleEnabled(false)
        chart.setDrawGridBackground(false)
        chart.axisRight.isEnabled = false
        chart.axisLeft.apply {
            axisMinimum = 0f
            granularity = 1f
            gridColor = GRID
            textColor = TEKS
            valueFormatter = integerFormatter
        }
        chart.xAxis.apply {
            position = XAxis.XAxisPosition.BOTTOM
            granularity = 1f
            setDrawGridLines(false)
            textColor = TEKS
            labelCount = labels.size
            valueFormatter = IndexAxisValueFormatter(labels.map { if (it.length > 12) it.take(11) + "…" else it })
        }
    }
}
