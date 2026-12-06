
package com.alexender.fileconverter

import android.os.Bundle
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.alexender.fileconverter.util.SystemBarsHelper
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {

        val preferences = getSharedPreferences(
            "convectorfiles_settings",
            MODE_PRIVATE
        )

        val themeMode = when (
            preferences.getString("theme", "system")
        ) {
            "light" -> AppCompatDelegate.MODE_NIGHT_NO
            "dark" -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }

        AppCompatDelegate.setDefaultNightMode(themeMode)

        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_main)

        // Отступ только сверху.
        // Снизу дополнительный отступ не нужен.
        val rootView = findViewById<ViewGroup>(
            android.R.id.content
        ).getChildAt(0)

        SystemBarsHelper.applyMainInsets(rootView)

        val navHostFragment = supportFragmentManager
            .findFragmentById(
                R.id.navHostFragment
            ) as NavHostFragment

        val navController = navHostFragment.navController

        val bottomNavigation =
            findViewById<BottomNavigationView>(
                R.id.bottomNavigation
            )

        bottomNavigation.setupWithNavController(
            navController
        )
    }
}
