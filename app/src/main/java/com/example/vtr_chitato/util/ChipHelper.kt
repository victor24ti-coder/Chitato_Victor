package com.example.vtr_chitato.util

import android.view.LayoutInflater
import android.view.View
import com.example.vtr_chitato.R
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

/** ChipHelper — membuat deretan chip filter tunggal (label → nilai, null = "Semua") */
object ChipHelper {
    fun build(
        group: ChipGroup,
        inflater: LayoutInflater,
        options: List<Pair<String, String?>>,
        selected: String?,
        onSelect: (String?) -> Unit
    ) {
        group.removeAllViews()
        options.forEach { (label, value) ->
            val chip = inflater.inflate(R.layout.view_filter_chip, group, false) as Chip
            chip.id = View.generateViewId()
            chip.text = label
            chip.isChecked = value == selected
            chip.setOnCheckedChangeListener { _, checked -> if (checked) onSelect(value) }
            group.addView(chip)
        }
    }
}
