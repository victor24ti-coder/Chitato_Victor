package com.example.vtr_chitato.fragments

import android.Manifest
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.vtr_chitato.AuthActivity
import com.example.vtr_chitato.R
import com.example.vtr_chitato.RiwayatAktivitasActivity
import com.example.vtr_chitato.WebActivity
import com.example.vtr_chitato.adapter.CardRowAdapter
import com.example.vtr_chitato.databinding.FragmentProfileBinding
import com.example.vtr_chitato.network.AktivitasLogger
import com.example.vtr_chitato.network.SupabaseHelper
import com.example.vtr_chitato.network.SupabaseHelper.enc
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.util.FormDialog
import com.example.vtr_chitato.util.FormDialog.Field
import com.example.vtr_chitato.util.FotoProfil
import com.example.vtr_chitato.util.ProsesDialog
import com.example.vtr_chitato.util.StatusBadge
import kotlinx.coroutines.launch
import java.io.File
import org.json.JSONObject

/**
 * ProfileFragment — profil pengguna yang sedang login: data akun, ringkasan hak
 * akses sesuai role, foto profil (kamera / galeri), riwayat aktivitas, ubah kata sandi, dan logout.
 */
class ProfileFragment : Fragment() {
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private lateinit var session: SessionManager

    /** Hasil foto kamera ditulis ke file sementara ini (dibagikan ke aplikasi kamera lewat FileProvider) */
    private val fileKamera get() = File(FotoProfil.folder(requireContext()), "kamera.jpg")

    private val ambilFoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { berhasil ->
        if (berhasil) unggahFoto(Uri.fromFile(fileKamera))
    }

    private val pilihGaleri = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) unggahFoto(uri)
    }

    private val izinKamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { diizinkan ->
        if (diizinkan) bukaKamera()
        else toast("Izin kamera ditolak. Aktifkan lewat Pengaturan aplikasi untuk mengambil foto.")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        session = SessionManager(requireContext())

        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbarProfile)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.nav_profil)
            setDisplayHomeAsUpEnabled(false)
        }

        binding.tvAvatar.text = CardRowAdapter.initialsOf(session.nama)
        binding.avatarContainer.setOnClickListener { pilihanFoto() }
        tampilkanFoto(session.fotoPath)
        sinkronFoto()
        binding.tvProfileName.text = session.nama
        binding.tvProfileEmail.text = session.email.ifBlank { "-" }
        StatusBadge.apply(binding.tvProfileRole, session.role)
        binding.tvProfileRole.text = session.roleLabel
        binding.tvProfileUnit.text = if (session.isLpk) "Lembaga Pelatihan Kerja (Mitra Disnaker Riau)"
        else "Dinas Tenaga Kerja Provinsi Riau"
        binding.tvProfileAkses.text = when {
            session.isAdmin -> "• Dashboard monitoring & statistik\n• Manajemen pengguna & hak akses\n• Tambah, ubah, hapus semua data\n• Verifikasi data LPK & ekspor laporan"
            session.isStaf -> "• Pencarian & filter data\n• Input dan edit data\n• Verifikasi data LPK\n• Ekspor laporan & riwayat aktivitas"
            else -> "• Input data pelatihan, pemagangan, sertifikasi\n• Pantau status verifikasi data yang diinput"
        }

        binding.menuRiwayat.setOnClickListener {
            startActivity(Intent(requireContext(), RiwayatAktivitasActivity::class.java))
        }
        binding.menuPassword.setOnClickListener { showUbahPassword() }
        binding.menuWeb.setOnClickListener { startActivity(Intent(requireContext(), WebActivity::class.java)) }
        binding.btnLogoutProfile.setOnClickListener { konfirmasiLogout() }
    }

    /** Ubah kata sandi: kata sandi lama diverifikasi dulu ke Supabase */
    private fun showUbahPassword() {
        FormDialog.show(
            requireContext(), "Ubah Kata Sandi", listOf(
                Field.password("lama", "Kata Sandi Lama"),
                Field.password("baru", "Kata Sandi Baru"),
                Field.password("ulang", "Ulangi Kata Sandi Baru")
            )
        ) { v ->
            if (v["baru"] != v["ulang"]) {
                Toast.makeText(requireContext(), "Konfirmasi kata sandi baru tidak cocok", Toast.LENGTH_SHORT).show()
                return@show
            }
            viewLifecycleOwner.lifecycleScope.launch {
                val cek = SupabaseHelper.get("users?id=eq.${session.userId}&password=eq.${enc(v["lama"]!!)}&select=id")
                if (cek.getOrNull()?.length() != 1) {
                    Toast.makeText(requireContext(), "Kata sandi lama salah", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                SupabaseHelper.patch("users?id=eq.${session.userId}", JSONObject().put("password", v["baru"]))
                    .onSuccess {
                        AktivitasLogger.log(requireContext(), AktivitasLogger.UBAH, "Profil", "Mengubah kata sandi")
                        Toast.makeText(requireContext(), "Kata sandi berhasil diubah", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { Toast.makeText(requireContext(), "Gagal: ${it.localizedMessage}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    // ── Foto profil ─────────────────────────────────────────────────────────

    private fun pilihanFoto() {
        val options = mutableListOf<Pair<String, () -> Unit>>(
            "Ambil foto dengan kamera" to { mintaKamera() },
            "Pilih dari galeri" to {
                pilihGaleri.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
        if (session.fotoPath != null) options.add("Hapus foto profil" to { konfirmasiHapusFoto() })
        AlertDialog.Builder(requireContext())
            .setTitle("Foto Profil")
            .setItems(options.map { it.first }.toTypedArray()) { _, i -> options[i].second() }
            .show()
    }

    private fun mintaKamera() {
        val sudah = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (sudah) bukaKamera() else izinKamera.launch(Manifest.permission.CAMERA)
    }

    private fun bukaKamera() {
        fileKamera.delete()
        val uri = FileProvider.getUriForFile(requireContext(), "${requireContext().packageName}.fileprovider", fileKamera)
        try {
            ambilFoto.launch(uri)
        } catch (e: ActivityNotFoundException) {
            toast("Aplikasi kamera tidak ditemukan")
        }
    }

    /** Siapkan gambar (persegi 512 px), upload ke Storage, simpan lokasinya di tabel users */
    private fun unggahFoto(uri: Uri) {
        val ctx = requireContext().applicationContext
        val lama = session.fotoPath
        val dialog = ProsesDialog.show(requireContext(), "Mengunggah foto…")
        viewLifecycleOwner.lifecycleScope.launch {
            val hasil = runCatching { FotoProfil.siapkan(ctx, uri) }.mapCatching { bytes ->
                val path = "user_${session.userId}_${System.currentTimeMillis()}.jpg"
                SupabaseHelper.upload(FotoProfil.BUCKET, path, bytes, "image/jpeg").getOrThrow()
                SupabaseHelper.patch("users?id=eq.${session.userId}", JSONObject().put("foto_path", path))
                    .onFailure { SupabaseHelper.deleteFile(FotoProfil.BUCKET, path) }
                    .getOrThrow()
                FotoProfil.simpanCache(ctx, path, bytes)
                path
            }
            dialog.dismiss()
            fileKamera.delete()
            hasil.onSuccess { path ->
                session.setFoto(path)
                lama?.let { SupabaseHelper.deleteFile(FotoProfil.BUCKET, it) }
                AktivitasLogger.log(ctx, AktivitasLogger.UBAH, "Profil", "Mengubah foto profil")
                tampilkanFoto(path)
                toast("Foto profil diperbarui")
            }.onFailure {
                toast("Gagal mengunggah foto: ${it.localizedMessage}")
            }
        }
    }

    private fun konfirmasiHapusFoto() {
        AlertDialog.Builder(requireContext())
            .setTitle("Hapus Foto Profil")
            .setMessage("Foto profil akan dihapus dan diganti inisial nama.")
            .setPositiveButton("Hapus") { _, _ ->
                val lama = session.fotoPath ?: return@setPositiveButton
                val ctx = requireContext().applicationContext
                viewLifecycleOwner.lifecycleScope.launch {
                    SupabaseHelper.patch("users?id=eq.${session.userId}", JSONObject().put("foto_path", JSONObject.NULL))
                        .onSuccess {
                            SupabaseHelper.deleteFile(FotoProfil.BUCKET, lama)
                            session.setFoto(null)
                            AktivitasLogger.log(ctx, AktivitasLogger.HAPUS, "Profil", "Menghapus foto profil")
                            tampilkanFoto(null)
                            toast("Foto profil dihapus")
                        }
                        .onFailure { toast("Gagal: ${it.localizedMessage}") }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    /** Foto dari cache/Supabase; jika tidak ada, tampilkan inisial nama */
    private fun tampilkanFoto(path: String?) {
        val b = _binding ?: return
        if (path == null) {
            b.ivAvatar.visibility = View.GONE
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val foto = FotoProfil.muat(requireContext().applicationContext, path)
            val v = _binding ?: return@launch
            if (foto != null) v.ivAvatar.setImageBitmap(foto)
            v.ivAvatar.visibility = if (foto != null) View.VISIBLE else View.GONE
        }
    }

    /** Ambil lokasi foto terbaru dari server (misal foto diganti dari HP lain) */
    private fun sinkronFoto() {
        viewLifecycleOwner.lifecycleScope.launch {
            val o = SupabaseHelper.get("users?id=eq.${session.userId}&select=foto_path").getOrNull()?.optJSONObject(0)
                ?: return@launch
            val server = if (o.isNull("foto_path")) null else o.optString("foto_path")
            if (server != session.fotoPath) {
                session.setFoto(server)
                tampilkanFoto(session.fotoPath)
            }
        }
    }

    private fun toast(pesan: String) {
        context?.let { Toast.makeText(it, pesan, Toast.LENGTH_LONG).show() }
    }

    private fun konfirmasiLogout() {
        AlertDialog.Builder(requireContext())
            .setTitle("Konfirmasi Logout")
            .setMessage("Apakah Anda yakin ingin keluar dari akun ini?")
            .setPositiveButton("Ya") { _, _ ->
                AktivitasLogger.log(requireContext(), AktivitasLogger.LOGOUT, "Autentikasi", "Logout")
                // Hanya mematikan sesi; data akun tetap disimpan untuk login biometrik
                session.logout()
                val intent = Intent(requireContext(), AuthActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                requireActivity().finish()
            }
            .setNegativeButton("Tidak", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
