package com.example.vtr_chitato.fragments

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.vtr_chitato.BaseActivity
import com.example.vtr_chitato.R
import com.example.vtr_chitato.adapter.CardRowAdapter
import com.example.vtr_chitato.databinding.FragmentJobFairBinding
import com.example.vtr_chitato.databinding.ViewStatCardBinding
import com.example.vtr_chitato.model.CardRow
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.util.ChartStyle
import com.example.vtr_chitato.util.ChipHelper
import com.example.vtr_chitato.util.FormDialog
import com.example.vtr_chitato.util.FormDialog.Field
import com.example.vtr_chitato.util.Fmt
import com.example.vtr_chitato.viewmodel.DataListViewModel
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * JobFairFragment — Job Fair: lowongan vs realisasi penempatan (tabel `lowongan`).
 *  - Ringkasan kuota, terisi, dan % realisasi + grafik batang berkelompok
 *  - Daftar lowongan dengan pencarian & filter status
 *  - Admin/Staf: tambah, ubah, catat realisasi penempatan; Admin: hapus
 */
class JobFairFragment : Fragment() {
    private var _binding: FragmentJobFairBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DataListViewModel by viewModels()
    private lateinit var session: SessionManager
    private val adapter = CardRowAdapter { onLowonganClick(it) }

    private val statusList = listOf("dibuka", "seleksi", "ditutup")

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentJobFairBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        session = SessionManager(requireContext())

        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbarJobFair)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.module_jobfair)
            // Dibuka dari Modul Layanan (ModulActivity) → tampilkan tombol kembali
            setDisplayHomeAsUpEnabled(requireActivity() !is BaseActivity)
        }
        binding.toolbarJobFair.navigationIcon?.setTint(requireContext().getColor(R.color.white))

        binding.rvLowongan.layoutManager = LinearLayoutManager(requireContext())
        binding.rvLowongan.adapter = adapter
        binding.etSearch.doAfterTextChanged { viewModel.setQuery(it.toString().trim()) }
        ChipHelper.build(
            binding.chipGroupStatus, layoutInflater,
            listOf("Semua" to null, "Dibuka" to "dibuka", "Seleksi" to "seleksi", "Ditutup" to "ditutup"),
            viewModel.state.value?.filter
        ) { viewModel.setFilter(it) }

        binding.fabAddLowongan.visibility = if (session.isInternal) View.VISIBLE else View.GONE
        binding.fabAddLowongan.setOnClickListener { showForm(null) }

        viewModel.state.observe(viewLifecycleOwner) { render(it) }
        viewModel.load(ENDPOINT)
    }

    private fun render(state: DataListViewModel.ListState) {
        binding.pbJobFair.visibility = if (state.loading && !state.loaded) View.VISIBLE else View.GONE
        val all = state.items

        // Ringkasan & grafik dihitung dari SEMUA lowongan
        val kuota = all.sumOf { it.optInt("kuota") }
        val terisi = all.sumOf { it.optInt("terisi") }
        setStat(binding.statLowongan, Fmt.angka(kuota), "Total Lowongan", primary = false)
        setStat(binding.statTerisi, Fmt.angka(terisi), "Ditempatkan", primary = true)
        setStat(binding.statRealisasi, if (kuota == 0) "0%" else "${terisi * 100 / kuota}%", "Realisasi", primary = false)

        val top = all.sortedByDescending { it.optInt("kuota") }.take(5)
        ChartStyle.groupedBar(
            binding.chartJobFair,
            top.map { it.optString("posisi") },
            "Lowongan" to top.map { it.optInt("kuota").toFloat() },
            "Realisasi" to top.map { it.optInt("terisi").toFloat() }
        )

        val rows = all
            .filter { state.filter == null || it.optString("status") == state.filter }
            .filter {
                state.query.isEmpty() || it.optString("posisi").contains(state.query, true) ||
                    it.optString("perusahaan").contains(state.query, true)
            }
            .map { o ->
                CardRow(
                    id = o.optInt("id"),
                    title = Fmt.str(o, "posisi"),
                    subtitle = "${Fmt.str(o, "perusahaan")} • ${Fmt.str(o, "lokasi")}",
                    status = o.optString("status", "dibuka"),
                    meta1 = "Terisi ${o.optInt("terisi")} dari ${o.optInt("kuota")}",
                    meta2 = "Realisasi ${persen(o.optInt("terisi"), o.optInt("kuota"))}",
                    iconRes = R.drawable.ic_jobfair,
                    source = o
                )
            }
        adapter.submitList(rows)
        binding.tvEmpty.visibility = if (state.loaded && rows.isEmpty()) View.VISIBLE else View.GONE
        if (state.error != null && all.isEmpty()) binding.tvEmpty.text = "Data belum bisa dimuat. Periksa koneksi."
    }

    private fun onLowonganClick(row: CardRow) {
        val o = row.source
        val options = mutableListOf<Pair<String, () -> Unit>>(
            "Lihat detail" to {
                AlertDialog.Builder(requireContext())
                    .setTitle(row.title)
                    .setMessage(
                        "Perusahaan: ${Fmt.str(o, "perusahaan")}\nLokasi: ${Fmt.str(o, "lokasi")}\n" +
                            "Kuota: ${o.optInt("kuota")} orang\nTerisi: ${o.optInt("terisi")} orang\n" +
                            "Realisasi: ${persen(o.optInt("terisi"), o.optInt("kuota"))}\nStatus: ${row.status}"
                    )
                    .setPositiveButton("Tutup", null).show()
            }
        )
        if (session.isInternal) {
            options.add("Catat realisasi penempatan" to { showFormRealisasi(o) })
            options.add("Ubah lowongan" to { showForm(o) })
        }
        if (session.isAdmin) options.add("Hapus lowongan" to { hapus(row) })
        AlertDialog.Builder(requireContext())
            .setTitle(row.title)
            .setItems(options.map { it.first }.toTypedArray()) { _, i -> options[i].second() }
            .show()
    }

    private fun showForm(o: JSONObject?) {
        val isEdit = o != null
        FormDialog.show(
            requireContext(), if (isEdit) "Ubah Lowongan" else "Tambah Lowongan", listOf(
                Field.text("posisi", "Posisi / Jabatan", o?.let { Fmt.str(it, "posisi") } ?: "", required = true),
                Field.text("perusahaan", "Perusahaan", o?.let { Fmt.str(it, "perusahaan") } ?: "", required = true),
                Field.text("lokasi", "Lokasi Penempatan", o?.let { Fmt.str(it, "lokasi") } ?: "", "Contoh: Pekanbaru, Riau"),
                Field.number("kuota", "Kuota Lowongan", o?.optInt("kuota")?.toString() ?: "1", required = true),
                Field.number("terisi", "Sudah Ditempatkan", o?.optInt("terisi")?.toString() ?: "0"),
                Field.select("status", "Status", statusList, o?.optString("status") ?: "dibuka")
            )
        ) { v ->
            val kuota = v["kuota"]?.toIntOrNull() ?: 0
            val terisi = (v["terisi"]?.toIntOrNull() ?: 0).coerceIn(0, kuota)
            val json = JSONObject().apply {
                put("posisi", v["posisi"]); put("perusahaan", v["perusahaan"]); put("lokasi", v["lokasi"])
                put("kuota", kuota); put("terisi", terisi); put("status", v["status"])
            }
            simpan(
                if (isEdit) AktivitasLogger.UBAH else AktivitasLogger.TAMBAH,
                "${if (isEdit) "Mengubah" else "Menambah"} lowongan: ${v["posisi"]}"
            ) {
                if (isEdit) SupabaseHelper.patch("lowongan?id=eq.${o!!.optInt("id")}", json)
                else SupabaseHelper.post("lowongan", json)
            }
        }
    }

    /** Form singkat untuk memperbarui jumlah pencari kerja yang sudah ditempatkan */
    private fun showFormRealisasi(o: JSONObject) {
        val kuota = o.optInt("kuota")
        FormDialog.show(
            requireContext(), "Realisasi: ${o.optString("posisi")}", listOf(
                Field.number("terisi", "Jumlah ditempatkan (maks. $kuota)", o.optInt("terisi").toString(), required = true)
            )
        ) { v ->
            val terisi = (v["terisi"]?.toIntOrNull() ?: 0).coerceIn(0, kuota)
            val json = JSONObject().put("terisi", terisi)
            if (terisi >= kuota) json.put("status", "ditutup")
            simpan(AktivitasLogger.UBAH, "Realisasi ${o.optString("posisi")}: $terisi/$kuota") {
                SupabaseHelper.patch("lowongan?id=eq.${o.optInt("id")}", json)
            }
        }
    }

    private fun hapus(row: CardRow) {
        AlertDialog.Builder(requireContext())
            .setTitle("Hapus Lowongan")
            .setMessage("Hapus lowongan \"${row.title}\"?")
            .setPositiveButton("Hapus") { _, _ ->
                simpan(AktivitasLogger.HAPUS, "Menghapus lowongan: ${row.title}") {
                    SupabaseHelper.delete("lowongan?id=eq.${row.id}")
                }
            }
            .setNegativeButton("Batal", null).show()
    }

    private fun simpan(aksi: String, keterangan: String, call: suspend () -> Result<*>) {
        viewLifecycleOwner.lifecycleScope.launch {
            call().onSuccess {
                AktivitasLogger.log(requireContext(), aksi, "Job Fair", keterangan)
                Toast.makeText(requireContext(), "Data lowongan tersimpan", Toast.LENGTH_SHORT).show()
                viewModel.load(ENDPOINT, force = true)
            }.onFailure {
                Toast.makeText(requireContext(), "Gagal: ${it.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun setStat(card: ViewStatCardBinding, value: String, label: String, primary: Boolean) {
        card.tvStatValue.text = value
        card.tvStatLabel.text = label
        card.tvStatValue.textSize = 22f
        card.root.setBackgroundResource(if (primary) R.drawable.bg_stat_card_primary else R.drawable.bg_stat_card_amber)
        card.tvStatValue.setTextColor(requireContext().getColor(if (primary) R.color.brand_primary else R.color.brand_secondary))
    }

    private fun persen(a: Int, b: Int) = if (b == 0) "0%" else "${a * 100 / b}%"

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ENDPOINT = "lowongan?select=*&order=id.desc"
    }
}
