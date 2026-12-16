package com.example.vtr_chitato

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.example.vtr_chitato.databinding.ActivityModulBinding
import com.example.vtr_chitato.fragments.JobFairFragment
import com.example.vtr_chitato.fragments.TracerFragment
import com.example.vtr_chitato.session.SessionManager
import com.example.vtr_chitato.session.requireRole

/**
 * ModulActivity — membuka modul berbasis Fragment (Job Fair, Tracer Study) sebagai
 * halaman tersendiri dari menu "Modul Layanan" di Beranda.
 * Kedua modul ini hanya untuk pegawai Disnaker (Admin & Staf) sesuai SKPL UC08–UC10.
 */
class ModulActivity : AppCompatActivity() {

    private lateinit var binding: ActivityModulBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityModulBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val session = SessionManager(this)
        if (!requireRole(this, session, setOf(SessionManager.ROLE_ADMIN, SessionManager.ROLE_STAF))) return

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        if (savedInstanceState == null) {
            val fragment: Fragment = when (intent.getStringExtra(EXTRA_MODUL)) {
                MODUL_TRACER -> TracerFragment()
                else -> JobFairFragment()
            }
            supportFragmentManager.beginTransaction().replace(binding.modulContainer.id, fragment).commit()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        private const val EXTRA_MODUL = "modul"
        const val MODUL_JOBFAIR = "jobfair"
        const val MODUL_TRACER = "tracer"

        fun open(context: Context, modul: String) {
            context.startActivity(Intent(context, ModulActivity::class.java).putExtra(EXTRA_MODUL, modul))
        }
    }
}
