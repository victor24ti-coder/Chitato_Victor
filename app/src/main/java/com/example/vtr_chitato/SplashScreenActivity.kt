package com.example.vtr_chitato

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * SplashScreenActivity — Entry point aplikasi SIMANDAT Disnaker.
 * Menampilkan splash 2 detik lalu memeriksa:
 * 1. Apakah onboarding sudah ditampilkan sebelumnya?
 * 2. Apakah user sudah login?
 *
 * Alur:
 * isOnBoardingShown == false → OnBoardingActivity
 * isOnBoardingShown == true && isLogin == true → BaseActivity
 * isOnBoardingShown == true && isLogin == false → AuthActivity
 */
class SplashScreenActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash_screen)

        lifecycleScope.launch {
            delay(2000)

            val sharedPref = getSharedPreferences("user_pref", MODE_PRIVATE)
            val isOnBoardingShown = sharedPref.getBoolean("isOnBoardingShown", false)
            val isLogin = sharedPref.getBoolean("isLogin", false)

            val intent = when {
                !isOnBoardingShown -> Intent(this@SplashScreenActivity, OnBoardingActivity::class.java)
                isLogin -> Intent(this@SplashScreenActivity, BaseActivity::class.java)
                else -> Intent(this@SplashScreenActivity, AuthActivity::class.java)
            }
            startActivity(intent)
            finish()
        }
    }
}
