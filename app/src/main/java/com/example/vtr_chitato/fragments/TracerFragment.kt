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
import com.example.vtr_chitato.databinding.FragmentTracerBinding
import com.example.vtr_chitato.model.CardRow
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.util.ChartStyle
import com.example.vtr_chitato.util.ChipHelper
import com.example.vtr_chitato.util.FormDialog
import com.example.vtr_chitato.util.FormDialog.Field
import com.example.vtr_chitato.util.Fmt
import com.example.vtr_chitato.util.StatusBadge
import com.example.vtr_chitato.viewmodel.DataListViewModel
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * TracerFragment — Tracer Study alumni pelatihan (tabel `alumni`).
 * Rekap bekerja / wirausaha / belum bekerja + pie chart + daftar alumni.
 * Admin & Staf dapat menambah dan memperbarui status alumni; Admin dapat menghapus.
 */
class TracerFragment : Fragment() {
    private var _binding: FragmentTracerBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DataListViewModel by viewModels()
    private lateinit var session: SessionManager
    private val adapter = CardRowAdapter { onAlumniClick(it) }

    private val statusList = listOf("bekerja", "wirausaha", "belum bekerja")

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTracerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        session = SessionManager(requireContext())

        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbarTracer)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.module_tracer)
            // Dibuka dari Modul Layanan (ModulActivity) → tampilkan tombol kembali
            setDisplayHomeAsUpEnabled(requireActivity() !is BaseActivity)
        }
        binding.toolbarTracer.navigationIcon?.setTint(requireContext().getColor(R.color.white))

        binding.rvAlumni.layoutManager = LinearLayoutManager(requireContext())
        binding.rvAlumni.adapter = adapter
        binding.etSearch.doAfterTextChanged { viewModel.setQuery(it.toString().trim()) }
        ChipHelper.build(
            binding.chipGroupStatus, layoutInflater,
            listOf("Semua" to null) + statusList.map { StatusBadge.label(it) to it },
            viewModel.state.value?.filter
        ) { viewModel.setFilter(it) }

        binding.fabAddAlumni.visibility = if (session.isInternal) View.VISIBLE else View.GONE
        binding.fabAddAlumni.setOnClickListener { showForm(null) }

        viewModel.state.observe(viewLifecycleOwner) { render(it) }
        viewModel.load(ENDPOINT)
    }

    private fun render(state: DataListViewModel.ListState) {
        binding.pbTracer.visibility = if (state.loading && !state.loaded) View.VISIBLE else View.GONE
        val all = state.items
        val bekerja = all.count { it.optString("status") == "bekerja" }
        val wirausaha = all.count { it.optString("status") == "wirausaha" }
        val belum = all.size - bekerja - wirausaha

        binding.tvJumlahBekerja.text = Fmt.angka(bekerja)
        binding.tvJumlahWirausaha.text = Fmt.angka(wirausaha)
        binding.tvJumlahBelum.text = Fmt.angka(belum)
        val serapan = if (all.isEmpty()) 0 else (bekerja + wirausaha) * 100 / all.size
        binding.tvTracerInfo.text = "${Fmt.angka(all.size)} alumni terdata • tingkat serapan $serapan%"
        ChartStyle.pie(
            binding.chartTracer,
            listOf("Bekerja" to bekerja.toFloat(), "Wirausaha" to wirausaha.toFloat(), "Belum Bekerja" to belum.toFloat()),
            listOf(ChartStyle.HIJAU, ChartStyle.AMBER, ChartStyle.MAROON),
            centerText = "$serapan%\nTerserap"
        )

        val rows = all
            .filter { state.filter == null || it.optString("status") == state.filter }
            .filter {
                state.query.isEmpty() || it.optString("nama").contains(state.query, true) ||
                    it.optString("pelatihan").contains(state.query, true)
            }
            .map { o ->
                val nama = Fmt.str(o, "nama")
                CardRow(
                    id = o.optInt("id"),
                    title = nama,
                    subtitle = "${Fmt.str(o, "pelatihan")} • ${o.optInt("tahun")}",
                    status = o.optString("status"),
                    meta2 = Fmt.str(o, "tempat_kerja"),
                    initials = CardRowAdapter.initialsOf(nama),
                    source = o
                )
            }
        adapter.submitList(rows)
        binding.tvEmpty.visibility = if (state.loaded && rows.isEmpty()) View.VISIBLE else View.GONE
        if (state.error != null && all.isEmpty()) binding.tvEmpty.text = "Data belum bisa dimuat. Periksa koneksi."
    }

    private fun onAlumniClick(row: CardRow) {
        val o = row.source
        val options = mutableListOf<Pair<String, () -> Unit>>(
            "Lihat detail" to {
                AlertDialog.Builder(requireContext())
                    .setTitle(row.title)
                    .setMessage(
                        "Pelatihan: ${Fmt.str(o, "pelatihan")}\nTahun lulus: ${o.optInt("tahun")}\n" +
                            "Status: ${StatusBadge.label(o.optString("status"))}\n" +
                            "Tempat kerja / usaha: ${Fmt.str(o, "tempat_kerja").ifBlank { "-" }}"
                    )
                    .setPositiveButton("Tutup", null).show()
            }
        )
        if (session.isInternal) options.add("Perbarui status / data" to { showForm(o) })
        if (session.isAdmin) options.add("Hapus data alumni" to {
            AlertDialog.Builder(requireContext())
                .setTitle("Hapus Alumni")
                .setMessage("Hapus data ${row.title}?")
                .setPositiveButton("Hapus") { _, _ ->
                    simpan(AktivitasLogger.HAPUS, "Menghapus alumni: ${row.title}") {
                        SupabaseHelper.delete("alumni?id=eq.${row.id}")
                    }
                }
                .setNegativeButton("Batal", null).show()
        })
        AlertDialog.Builder(requireContext())
            .setTitle(row.title)
            .setItems(options.map { it.first }.toTypedArray()) { _, i -> options[i].second() }
            .show()
    }

    private fun showForm(o: JSONObject?) {
        val isEdit = o != null
        FormDialog.show(
            requireContext(), if (isEdit) "Perbarui Data Alumni" else "Tambah Alumni", listOf(
                Field.text("nama", "Nama Alumni", o?.let { Fmt.str(it, "nama") } ?: "", required = true),
                Field.text("pelatihan", "Pelatihan yang Diikuti", o?.let { Fmt.str(it, "pelatihan") } ?: "", required = true),
                Field.number("tahun", "Tahun Lulus", o?.optInt("tahun")?.toString() ?: java.time.Year.now().toString(), required = true),
                Field.select("status", "Status Saat Ini", statusList, o?.optString("status") ?: "belum bekerja"),
                Field.text("tempat_kerja", "Tempat Kerja / Nama Usaha", o?.let { Fmt.str(it, "tempat_kerja") } ?: "", "Kosongkan jika belum bekerja")
            )
        ) { v ->
            val json = JSONObject().apply {
                put("nama", v["nama"]); put("pelatihan", v["pelatihan"])
                put("tahun", v["tahun"]?.toIntOrNull() ?: java.time.Year.now().value)
                put("status", v["status"])
                put("tempat_kerja", v["tempat_kerja"].takeUnless { it.isNullOrBlank() } ?: JSONObject.NULL)
            }
            simpan(
                if (isEdit) AktivitasLogger.UBAH else AktivitasLogger.TAMBAH,
                "${if (isEdit) "Memperbarui" else "Menambah"} alumni ${v["nama"]} (${v["status"]})"
            ) {
                if (isEdit) SupabaseHelper.patch("alumni?id=eq.${o!!.optInt("id")}", json)
                else SupabaseHelper.post("alumni", json)
            }
        }
    }

    private fun simpan(aksi: String, keterangan: String, call: suspend () -> Result<*>) {
        viewLifecycleOwner.lifecycleScope.launch {
            call().onSuccess {
                AktivitasLogger.log(requireContext(), aksi, "Tracer Study", keterangan)
                Toast.makeText(requireContext(), "Data alumni tersimpan", Toast.LENGTH_SHORT).show()
                viewModel.load(ENDPOINT, force = true)
            }.onFailure {
                Toast.makeText(requireContext(), "Gagal: ${it.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ENDPOINT = "alumni?select=*&order=tahun.desc,nama.asc"
    }
}
