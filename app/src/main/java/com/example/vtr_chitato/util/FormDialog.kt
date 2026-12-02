package com.example.vtr_chitato.util

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Context
import android.text.InputType
import android.util.TypedValue
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.vtr_chitato.R
import java.util.Calendar

/**
 * FormDialog — komponen Form yang dipakai ulang di semua modul CRUD.
 *
 * Field dibangun dari daftar [Field] sehingga setiap modul cukup menuliskan
 * definisi field-nya saja. Mendukung input teks, angka, tanggal (DatePicker),
 * dan pilihan (Spinner), serta validasi field wajib sebelum dialog ditutup.
 *
 * Contoh:
 *   FormDialog.show(this, "Tambah Pemagangan", listOf(
 *       Field.text("judul", "Judul Program", required = true),
 *       Field.number("kuota", "Kuota Peserta"),
 *       Field.date("periode_mulai", "Tanggal Mulai"),
 *       Field.select("status", "Status", listOf("pendaftaran", "berjalan", "selesai"))
 *   )) { values -> simpan(values) }
 */
object FormDialog {

    enum class Type { TEXT, MULTILINE, NUMBER, PHONE, EMAIL, PASSWORD, DATE, SELECT }

    data class Field(
        val key: String,
        val label: String,
        val type: Type = Type.TEXT,
        val hint: String = "",
        val value: String = "",
        val required: Boolean = false,
        val options: List<String> = emptyList()
    ) {
        companion object {
            fun text(key: String, label: String, value: String = "", hint: String = "", required: Boolean = false) =
                Field(key, label, Type.TEXT, hint, value, required)
            fun multiline(key: String, label: String, value: String = "", hint: String = "") =
                Field(key, label, Type.MULTILINE, hint, value)
            fun number(key: String, label: String, value: String = "", hint: String = "", required: Boolean = false) =
                Field(key, label, Type.NUMBER, hint, value, required)
            fun phone(key: String, label: String, value: String = "") =
                Field(key, label, Type.PHONE, "081234567890", value)
            fun email(key: String, label: String, value: String = "", required: Boolean = false) =
                Field(key, label, Type.EMAIL, "nama@email.com", value, required)
            fun password(key: String, label: String, required: Boolean = true) =
                Field(key, label, Type.PASSWORD, "Minimal 6 karakter", "", required)
            fun date(key: String, label: String, value: String = "", required: Boolean = false) =
                Field(key, label, Type.DATE, "Pilih tanggal (yyyy-mm-dd)", value, required)
            fun select(key: String, label: String, options: List<String>, value: String = "") =
                Field(key, label, Type.SELECT, "", value, false, options)
        }
    }

    fun show(
        context: Context,
        title: String,
        fields: List<Field>,
        positiveText: String = "Simpan",
        onSubmit: (Map<String, String>) -> Unit
    ) {
        val inputs = linkedMapOf<String, View>()
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val p = dp(context, 20)
            setPadding(p, dp(context, 8), p, p)
        }

        fields.forEachIndexed { index, field ->
            container.addView(TextView(context).apply {
                text = if (field.required) "${field.label} *" else field.label
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                if (index > 0) setPadding(0, dp(context, 12), 0, 0)
            })

            val input: View = if (field.type == Type.SELECT) {
                Spinner(context).apply {
                    adapter = ArrayAdapter(
                        context, android.R.layout.simple_spinner_dropdown_item,
                        field.options.map { StatusBadge.label(it) }
                    )
                    val selected = field.options.indexOfFirst { it.equals(field.value, ignoreCase = true) }
                    if (selected >= 0) setSelection(selected)
                    background = ContextCompat.getDrawable(context, R.drawable.bg_input_field)
                }
            } else {
                buildEditText(context, field)
            }
            input.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                if (field.type == Type.MULTILINE) LinearLayout.LayoutParams.WRAP_CONTENT else dp(context, 46)
            ).apply { topMargin = dp(context, 6) }
            container.addView(input)
            inputs[field.key] = input
        }

        val dialog = AlertDialog.Builder(context)
            .setTitle(title)
            .setView(ScrollView(context).apply { addView(container) })
            .setPositiveButton(positiveText, null)
            .setNegativeButton("Batal", null)
            .create()

        // Override tombol positif agar dialog tidak tertutup jika validasi gagal
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val values = linkedMapOf<String, String>()
                for (field in fields) {
                    val view = inputs.getValue(field.key)
                    val value = if (view is Spinner) {
                        field.options.getOrElse(view.selectedItemPosition) { "" }
                    } else {
                        (view as EditText).text.toString().trim()
                    }
                    if (field.required && value.isEmpty()) {
                        (view as? EditText)?.error = "${field.label} wajib diisi"
                        view.requestFocus()
                        return@setOnClickListener
                    }
                    if (field.type == Type.PASSWORD && value.isNotEmpty() && value.length < 6) {
                        (view as EditText).error = "Minimal 6 karakter"
                        return@setOnClickListener
                    }
                    values[field.key] = value
                }
                dialog.dismiss()
                onSubmit(values)
            }
        }
        dialog.show()
    }

    private fun buildEditText(context: Context, field: Field) = EditText(context).apply {
        background = ContextCompat.getDrawable(context, R.drawable.bg_input_field)
        setPadding(dp(context, 12), dp(context, 8), dp(context, 12), dp(context, 8))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        hint = field.hint.ifEmpty { field.label }
        setText(field.value)
        inputType = when (field.type) {
            Type.NUMBER -> InputType.TYPE_CLASS_NUMBER
            Type.PHONE -> InputType.TYPE_CLASS_PHONE
            Type.EMAIL -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            Type.PASSWORD -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            Type.MULTILINE -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        if (field.type == Type.MULTILINE) minLines = 3
        if (field.type == Type.DATE) {
            isFocusable = false
            setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_calendar, 0)
            setOnClickListener { pickDate(context, this) }
        }
    }

    private fun pickDate(context: Context, target: EditText) {
        val cal = Calendar.getInstance()
        // Jika sudah ada tanggal (yyyy-mm-dd), buka DatePicker di tanggal tersebut
        target.text.toString().split("-").takeIf { it.size == 3 }?.let { p ->
            runCatching { cal.set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt()) }
        }
        DatePickerDialog(context, { _, y, m, d ->
            target.setText(String.format("%04d-%02d-%02d", y, m + 1, d))
            target.error = null
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun dp(context: Context, value: Int) =
        (value * context.resources.displayMetrics.density).toInt()
}
