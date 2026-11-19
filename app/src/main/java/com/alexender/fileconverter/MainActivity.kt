package com.alexender.fileconverter

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {

    override fun onCreate(
        savedInstanceState: Bundle?
    ) {

        /*
         * Загружаем сохранённую тему
         * до создания Activity.
         */
        val preferences =
            getSharedPreferences(
                "convectorfiles_settings",
                MODE_PRIVATE
            )

        when (
            preferences.getString(
                "theme",
                "system"
            )
        ) {

            "light" -> {
                AppCompatDelegate.setDefaultNightMode(
                    AppCompatDelegate.MODE_NIGHT_NO
                )
            }

            "dark" -> {
                AppCompatDelegate.setDefaultNightMode(
                    AppCompatDelegate.MODE_NIGHT_YES
                )
            }

            else -> {
                AppCompatDelegate.setDefaultNightMode(
                    AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                )
            }
        }

        super.onCreate(savedInstanceState)

        setContentView(
            R.layout.activity_main
        )

        val navHostFragment =
            supportFragmentManager
                .findFragmentById(
                    R.id.navHostFragment
                ) as NavHostFragment

        val navController =
            navHostFragment.navController

        val bottomNavigation =
            findViewById<BottomNavigationView>(
                R.id.bottomNavigation
            )

        bottomNavigation.setupWithNavController(
            navController
        )
    }
}