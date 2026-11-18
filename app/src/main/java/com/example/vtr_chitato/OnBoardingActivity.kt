package com.example.vtr_chitato

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.viewpager2.widget.ViewPager2
import com.example.vtr_chitato.adapter.OnBoardingAdapter
import com.example.vtr_chitato.databinding.ActivityOnBoardingBinding
import com.example.vtr_chitato.model.OnBoardingItem

/**
 * OnBoardingActivity — Layar pengenalan 3 slide SIMANDAT Disnaker.
 * Hanya muncul sekali saat pertama kali install (flag SharedPreferences).
 *
 * Implementasi:
 * - ViewPager2 dengan OnBoardingAdapter (RecyclerView.Adapter)
 * - Dots indicator manual dengan ImageView
 * - SharedPreferences untuk menyimpan status onboarding
 *
 * Referensi: Materi Pertemuan 11 - RecyclerView & ViewPager2
 */
class OnBoardingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOnBoardingBinding
    private lateinit var adapter: OnBoardingAdapter
    private val dots = mutableListOf<ImageView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOnBoardingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupSlides()
        setupDots()
        setupListeners()
    }

    private fun setupSlides() {
        val slides = listOf(
            OnBoardingItem(
                backgroundRes = R.drawable.bg_onboarding_1,
                iconRes = R.drawable.ic_briefcase,
                title = getString(R.string.onboarding_title_1),
                description = getString(R.string.onboarding_desc_1)
            ),
            OnBoardingItem(
                backgroundRes = R.drawable.bg_onboarding_2,
                iconRes = R.drawable.ic_tracer,
                title = getString(R.string.onboarding_title_2),
                description = getString(R.string.onboarding_desc_2)
            ),
            OnBoardingItem(
                backgroundRes = R.drawable.bg_onboarding_3,
                iconRes = R.drawable.ic_shield,
                title = getString(R.string.onboarding_title_3),
                description = getString(R.string.onboarding_desc_3)
            )
        )
        adapter = OnBoardingAdapter(slides)
        binding.viewPager.adapter = adapter

        binding.viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                updateDots(position)
                updateButtonText(position)
            }
        })
    }

    private fun setupDots() {
        val totalSlides = 3
        for (i in 0 until totalSlides) {
            val dot = ImageView(this).apply {
                val params = LinearLayout.LayoutParams(
                    if (i == 0) dpToPx(24) else dpToPx(8),
                    dpToPx(8)
                ).apply {
                    setMargins(dpToPx(4), 0, dpToPx(4), 0)
                }
                layoutParams = params
                setImageResource(
                    if (i == 0) R.drawable.bg_onboarding_indicator_active
                    else R.drawable.bg_onboarding_indicator_inactive
                )
            }
            dots.add(dot)
            binding.dotsContainer.addView(dot)
        }
    }

    private fun updateDots(activeIndex: Int) {
        dots.forEachIndexed { index, dot ->
            val params = dot.layoutParams as LinearLayout.LayoutParams
            if (index == activeIndex) {
                params.width = dpToPx(24)
                dot.setImageResource(R.drawable.bg_onboarding_indicator_active)
            } else {
                params.width = dpToPx(8)
                dot.setImageResource(R.drawable.bg_onboarding_indicator_inactive)
            }
            dot.layoutParams = params
        }
    }

    private fun updateButtonText(position: Int) {
        if (position == adapter.itemCount - 1) {
            binding.btnNext.text = getString(R.string.onboarding_start)
        } else {
            binding.btnNext.text = getString(R.string.onboarding_next)
        }
    }

    private fun setupListeners() {
        binding.btnNext.setOnClickListener {
            val current = binding.viewPager.currentItem
            if (current < adapter.itemCount - 1) {
                binding.viewPager.currentItem = current + 1
            } else {
                finishOnBoarding()
            }
        }

        binding.tvSkip.setOnClickListener {
            finishOnBoarding()
        }
    }

    private fun finishOnBoarding() {
        getSharedPreferences("user_pref", MODE_PRIVATE).edit()
            .putBoolean("isOnBoardingShown", true)
            .apply()
        startActivity(Intent(this, AuthActivity::class.java))
        finish()
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}
