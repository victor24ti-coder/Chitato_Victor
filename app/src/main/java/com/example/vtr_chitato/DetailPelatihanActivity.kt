package com.example.vtr_chitato

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.vtr_chitato.adapter.CardRowAdapter
import com.example.vtr_chitato.databinding.ActivityDetailPelatihanBinding
import com.example.vtr_chitato.model.CardRow
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.network.SupabaseHelper.enc
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.util.FormDialog
import com.example.vtr_chitato.util.FormDialog.Field
import com.example.vtr_chitato.util.Fmt
import com.example.vtr_chitato.util.QrSertifikat
import com.example.vtr_chitato.util.StatusBadge
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * DetailPelatihanActivity — Detail satu program pelatihan (desain Figma "Detail Pelatihan").
 *
 * Tab (TabLayout):
 *  - Info       : deskripsi & data program
 *  - Peserta    : daftar peserta (tabel `peserta`) + pencarian + kelola status
 *  - Sertifikat : sertifikat yang terbit untuk pelatihan ini (tabel `sertifikasi`)
 *
 * Aksi UPDATE & DELETE mengikuti role (Admin: ubah & hapus, Staf: ubah,
 * LPK: hanya pengajuan miliknya yang belum disetujui).
 */
class DetailPelatihanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailPelatihanBinding
    private lateinit var session: SessionManager
    private var pelatihanId: Int = 0
    private var pelatihan: JSONObject? = null
    private var lpkNama: String = "-"

    private var pesertaAll: List<JSONObject> = emptyList()
    private val pesertaAdapter = CardRowAdapter { onPesertaClick(it) }
    private val sertifikatAdapter = CardRowAdapter { row ->
        val o = row.source
        val dialog = AlertDialog.Builder(this)
            .setTitle("Sertifikat ${row.title}")
            .setMessage(
                "Skema: ${Fmt.str(o, "skema")}\nNomor: ${Fmt.str(o, "nomor_sertifikat")}\n" +
                    "Terbit: ${Fmt.tanggal(Fmt.str(o, "tanggal_terbit"))}\nHasil: ${StatusBadge.label(o.optString("hasil"))}"
            )
            .setPositiveButton("Tutup", null)
        if (QrSertifikat.sah(o.optString("status_verifikasi"), o.optString("hasil"))) {
            dialog.setNeutralButton("Tampilkan QR") { _, _ ->
                startActivity(QrSertifikatActivity.intent(this, o.optInt("id")))
            }
        }
        dialog.show()
    }

    private val statusPeserta = listOf("terdaftar", "lulus", "bekerja")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailPelatihanBinding.inflate(layoutInflater)
        setContentView(binding.root)
        session = SessionManager(this)

        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        pelatihanId = intent.getIntExtra("pelatihan_id", 0)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = getString(R.string.title_detail_pelatihan)
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
        }
        binding.toolbar.navigationIcon?.setTint(ContextCompat.getColor(this, R.color.nav_icon_ghost))
        binding.toolbar.setNavigationOnClickListener { finish() }

        setupTabs()
        binding.rvPeserta.layoutManager = LinearLayoutManager(this)
        binding.rvPeserta.adapter = pesertaAdapter
        binding.rvSertifikat.layoutManager = LinearLayoutManager(this)
        binding.rvSertifikat.adapter = sertifikatAdapter
        binding.etCariPeserta.doAfterTextChanged { renderPeserta() }

        binding.btnHapus.setOnClickListener { confirmHapusPelatihan() }
        binding.btnEdit.setOnClickListener { showFormEdit() }
        binding.btnTambahPeserta.setOnClickListener { showFormPeserta(null) }

        binding.bottomBar.visibility = View.GONE
        loadData()
    }

    private fun setupTabs() {
        listOf(R.string.tab_info, R.string.tab_peserta, R.string.tab_sertifikat).forEach {
            binding.tabDetail.addTab(binding.tabDetail.newTab().setText(it))
        }
        binding.tabDetail.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                binding.panelInfo.visibility = if (tab.position == 0) View.VISIBLE else View.GONE
                binding.panelPeserta.visibility = if (tab.position == 1) View.VISIBLE else View.GONE
                binding.panelSertifikat.visibility = if (tab.position == 2) View.VISIBLE else View.GONE
            }
            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
    }

    /** Ambil data pelatihan, LPK, peserta, dan sertifikat secara paralel */
    private fun loadData() {
        lifecycleScope.launch {
            val pelatihanJob = async { SupabaseHelper.get("pelatihan?id=eq.$pelatihanId&select=*") }
            val pesertaJob = async { SupabaseHelper.get("peserta?pelatihan_id=eq.$pelatihanId&select=*&order=nama.asc") }

            val pelatihanArr = pelatihanJob.await().getOrNull()
            if (pelatihanArr == null || pelatihanArr.length() == 0) {
                Toast.makeText(this@DetailPelatihanActivity, "Data pelatihan tidak ditemukan", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            val p = pelatihanArr.getJSONObject(0)
            pelatihan = p

            val lpkId = p.optInt("lpk_id", 0)
            lpkNama = if (lpkId > 0) {
                SupabaseHelper.get("lpk?id=eq.$lpkId&select=nama_lpk").getOrNull()
                    ?.optJSONObject(0)?.optString("nama_lpk") ?: "-"
            } else "-"

            val sertifikatArr = SupabaseHelper.get(
                "sertifikasi?nama_pelatihan=eq.${enc(p.optString("nama_pelatihan"))}&select=*&order=nama_peserta.asc"
            ).getOrNull()

            pesertaAll = pesertaJob.await().getOrNull()?.let { arr -> (0 until arr.length()).map { arr.getJSONObject(it) } } ?: emptyList()
            val sertifikat = sertifikatArr?.let { arr -> (0 until arr.length()).map { arr.getJSONObject(it) } } ?: emptyList()

            renderHeader(p)
            renderPeserta()
            renderSertifikat(sertifikat)
            applyRolePermissions(p)
        }
    }

    private fun renderHeader(p: JSONObject) {
        binding.tvDetailTitle.text = Fmt.str(p, "nama_pelatihan")
        binding.tvDetailLpk.text = lpkNama
        binding.tvDetailTanggal.text = Fmt.periode(Fmt.str(p, "tanggal_mulai"), Fmt.str(p, "tanggal_selesai"))
        binding.tvDetailJenis.text = "${Fmt.str(p, "jenis_pelatihan")} • ${Fmt.str(p, "jurusan")}"

        val verif = p.optString("status_verifikasi", "disetujui")
        val status = when {
            verif != "disetujui" -> verif
            p.optString("status") == "selesai" -> "selesai"
            else -> "berjalan"
        }
        StatusBadge.apply(binding.tvDetailStatus, status)

        binding.tvInfoDeskripsi.text = Fmt.str(p, "deskripsi").ifBlank { "Belum ada deskripsi." }
        binding.infoRows.removeAllViews()
        listOf(
            "LPK Pelaksana" to lpkNama,
            "Jenis Pelatihan" to Fmt.str(p, "jenis_pelatihan"),
            "Jurusan / Kejuruan" to Fmt.str(p, "jurusan"),
            "Kuota Peserta" to "${p.optInt("kuota")} orang (${pesertaAll.size} terdaftar)",
            "Tanggal Mulai" to Fmt.tanggal(Fmt.str(p, "tanggal_mulai")),
            "Tanggal Selesai" to Fmt.tanggal(Fmt.str(p, "tanggal_selesai")),
            "Status Verifikasi" to StatusBadge.label(verif)
        ).forEach { (label, value) -> binding.infoRows.addView(infoRow(label, value)) }
    }

    private fun infoRow(label: String, value: String): View {
        val row = LayoutInflater.from(this).inflate(android.R.layout.simple_list_item_2, binding.infoRows, false)
        row.findViewById<TextView>(android.R.id.text1).apply {
            text = label
            textSize = 12f
            setTextColor(getColor(R.color.text_secondary))
        }
        row.findViewById<TextView>(android.R.id.text2).apply {
            text = value.ifBlank { "-" }
            textSize = 14f
            setTextColor(getColor(R.color.text_primary))
        }
        row.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        row.minimumHeight = 0
        row.setPadding(0, 6, 0, 6)
        return row
    }

    private fun renderPeserta() {
        val q = binding.etCariPeserta.text.toString().trim()
        val rows = pesertaAll
            .filter { q.isEmpty() || it.optString("nama").contains(q, true) || it.optString("nik").contains(q) }
            .map { o ->
                val nama = Fmt.str(o, "nama")
                CardRow(
                    id = o.optInt("id"),
                    title = nama,
                    subtitle = "NIK: ${maskNik(Fmt.str(o, "nik"))}",
                    status = o.optString("status", "terdaftar"),
                    initials = CardRowAdapter.initialsOf(nama),
                    source = o
                )
            }
        pesertaAdapter.submitList(rows)
        binding.tvPesertaCount.text = "${pesertaAll.size} peserta terdaftar"
        binding.tvPesertaEmpty.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun renderSertifikat(list: List<JSONObject>) {
        sertifikatAdapter.submitList(list.map { o ->
            val nama = Fmt.str(o, "nama_peserta")
            CardRow(
                id = o.optInt("id"),
                title = nama,
                subtitle = Fmt.str(o, "nomor_sertifikat"),
                status = o.optString("hasil"),
                meta2 = Fmt.tanggal(Fmt.str(o, "tanggal_terbit")),
                iconRes = R.drawable.ic_cert,
                source = o
            )
        })
        binding.tvSertifikatCount.text = "${list.size} sertifikat"
        binding.tvSertifikatEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    /** NIK disamarkan demi privasi: 1471010101990001 → 1471********0001 */
    private fun maskNik(nik: String): String =
        if (nik.length < 8) nik.ifBlank { "-" } else nik.take(4) + "*".repeat(nik.length - 8) + nik.takeLast(4)

    // ── Hak akses (RBAC) ────────────────────────────────────────────────────

    private fun isOwnPending(p: JSONObject) = session.isLpk && p.optInt("created_by") == session.userId &&
        p.optString("status_verifikasi", "disetujui") != "disetujui"

    private fun canEdit(p: JSONObject) = session.isInternal || isOwnPending(p)
    private fun canDelete(p: JSONObject) = session.isAdmin || isOwnPending(p)
    private fun canKelolaPeserta(p: JSONObject) = session.isInternal || (session.isLpk && p.optInt("created_by") == session.userId)

    private fun applyRolePermissions(p: JSONObject) {
        binding.btnEdit.visibility = if (canEdit(p)) View.VISIBLE else View.GONE
        binding.btnHapus.visibility = if (canDelete(p)) View.VISIBLE else View.GONE
        binding.bottomBar.visibility = if (canEdit(p) || canDelete(p)) View.VISIBLE else View.GONE
        binding.btnTambahPeserta.visibility = if (canKelolaPeserta(p)) View.VISIBLE else View.GONE
    }

    // ── UPDATE & DELETE pelatihan ───────────────────────────────────────────

    private fun showFormEdit() {
        val p = pelatihan ?: return
        FormDialog.show(
            this, "Edit Program Pelatihan", listOf(
                Field.text("nama_pelatihan", "Nama Pelatihan", Fmt.str(p, "nama_pelatihan"), required = true),
                Field.select("jenis_pelatihan", "Jenis Pelatihan", listOf("APBD", "APBN", "Mandiri"), Fmt.str(p, "jenis_pelatihan")),
                Field.text("jurusan", "Jurusan / Kejuruan", Fmt.str(p, "jurusan")),
                Field.number("kuota", "Kuota Peserta", p.optInt("kuota").toString(), required = true),
                Field.date("tanggal_mulai", "Tanggal Mulai", Fmt.str(p, "tanggal_mulai"), required = true),
                Field.date("tanggal_selesai", "Tanggal Selesai", Fmt.str(p, "tanggal_selesai")),
                Field.select("status", "Status Program", listOf("aktif", "selesai"), Fmt.str(p, "status")),
                Field.multiline("deskripsi", "Deskripsi", Fmt.str(p, "deskripsi"))
            ), positiveText = "Update"
        ) { v ->
            val json = JSONObject().apply {
                put("nama_pelatihan", v["nama_pelatihan"])
                put("jenis_pelatihan", v["jenis_pelatihan"])
                put("jurusan", v["jurusan"])
                put("kuota", v["kuota"]?.toIntOrNull() ?: 0)
                put("tanggal_mulai", v["tanggal_mulai"])
                put("tanggal_selesai", v["tanggal_selesai"].takeUnless { it.isNullOrBlank() } ?: JSONObject.NULL)
                put("status", v["status"])
                put("deskripsi", v["deskripsi"])
                if (session.isLpk) put("status_verifikasi", "menunggu")
            }
            lifecycleScope.launch {
                SupabaseHelper.patch("pelatihan?id=eq.$pelatihanId", json)
                    .onSuccess {
                        AktivitasLogger.log(this@DetailPelatihanActivity, AktivitasLogger.UBAH, "Pelatihan", "Mengubah pelatihan: ${v["nama_pelatihan"]}")
                        Toast.makeText(this@DetailPelatihanActivity, "Data pelatihan diperbarui", Toast.LENGTH_SHORT).show()
                        loadData()
                    }
                    .onFailure { err -> Toast.makeText(this@DetailPelatihanActivity, "Gagal: ${err.localizedMessage}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    private fun confirmHapusPelatihan() {
        val nama = pelatihan?.optString("nama_pelatihan") ?: return
        AlertDialog.Builder(this)
            .setTitle("Konfirmasi Hapus")
            .setMessage("Hapus pelatihan '$nama' beserta data pesertanya? Tindakan ini tidak dapat dibatalkan.")
            .setPositiveButton("Hapus") { _, _ ->
                lifecycleScope.launch {
                    SupabaseHelper.delete("pelatihan?id=eq.$pelatihanId")
                        .onSuccess {
                            AktivitasLogger.log(this@DetailPelatihanActivity, AktivitasLogger.HAPUS, "Pelatihan", "Menghapus pelatihan: $nama")
                            Toast.makeText(this@DetailPelatihanActivity, "Pelatihan berhasil dihapus", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                        .onFailure { err -> Toast.makeText(this@DetailPelatihanActivity, "Gagal menghapus: ${err.localizedMessage}", Toast.LENGTH_LONG).show() }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    // ── CRUD peserta ────────────────────────────────────────────────────────

    private fun onPesertaClick(row: CardRow) {
        val p = pelatihan ?: return
        val o = row.source
        if (!canKelolaPeserta(p)) {
            AlertDialog.Builder(this).setTitle(row.title)
                .setMessage("NIK: ${maskNik(Fmt.str(o, "nik"))}\nStatus: ${StatusBadge.label(o.optString("status"))}")
                .setPositiveButton("Tutup", null).show()
            return
        }
        val options = mutableListOf("Ubah data peserta")
        if (session.isAdmin || session.isLpk) options.add("Hapus peserta")
        AlertDialog.Builder(this)
            .setTitle(row.title)
            .setItems(options.toTypedArray()) { _, which ->
                when (options[which]) {
                    "Ubah data peserta" -> showFormPeserta(o)
                    "Hapus peserta" -> hapusPeserta(row)
                }
            }
            .show()
    }

    private fun showFormPeserta(o: JSONObject?) {
        val isEdit = o != null
        FormDialog.show(
            this, if (isEdit) "Ubah Peserta" else "Tambah Peserta", listOf(
                Field.text("nama", "Nama Peserta", o?.let { Fmt.str(it, "nama") } ?: "", required = true),
                Field.number("nik", "NIK (16 digit)", o?.let { Fmt.str(it, "nik") } ?: ""),
                Field.select("status", "Status Peserta", statusPeserta, o?.optString("status") ?: "terdaftar")
            )
        ) { v ->
            val json = JSONObject().apply {
                put("nama", v["nama"])
                put("nik", v["nik"])
                put("status", v["status"])
                put("pelatihan_id", pelatihanId)
            }
            lifecycleScope.launch {
                val result = if (isEdit) SupabaseHelper.patch("peserta?id=eq.${o!!.optInt("id")}", json)
                else SupabaseHelper.post("peserta", json)
                result.onSuccess {
                    AktivitasLogger.log(
                        this@DetailPelatihanActivity,
                        if (isEdit) AktivitasLogger.UBAH else AktivitasLogger.TAMBAH,
                        "Peserta", "${if (isEdit) "Mengubah" else "Menambah"} peserta ${v["nama"]}"
                    )
                    Toast.makeText(this@DetailPelatihanActivity, "Data peserta disimpan", Toast.LENGTH_SHORT).show()
                    loadData()
                }.onFailure { err -> Toast.makeText(this@DetailPelatihanActivity, "Gagal: ${err.localizedMessage}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    private fun hapusPeserta(row: CardRow) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Peserta")
            .setMessage("Hapus ${row.title} dari pelatihan ini?")
            .setPositiveButton("Hapus") { _, _ ->
                lifecycleScope.launch {
                    SupabaseHelper.delete("peserta?id=eq.${row.id}").onSuccess {
                        AktivitasLogger.log(this@DetailPelatihanActivity, AktivitasLogger.HAPUS, "Peserta", "Menghapus peserta ${row.title}")
                        loadData()
                    }.onFailure { err -> Toast.makeText(this@DetailPelatihanActivity, "Gagal: ${err.localizedMessage}", Toast.LENGTH_LONG).show() }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
