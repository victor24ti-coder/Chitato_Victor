package com.example.vtr_chitato.fragments

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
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
import com.example.vtr_chitato.util.StatusBadge
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * ProfileFragment — profil pengguna yang sedang login: data akun, ringkasan hak
 * akses sesuai role, riwayat aktivitas, ubah kata sandi, dan logout.
 */
class ProfileFragment : Fragment() {
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private lateinit var session: SessionManager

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
