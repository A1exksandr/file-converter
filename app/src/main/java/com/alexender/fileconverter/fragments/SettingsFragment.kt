package com.alexender.fileconverter.fragments

import android.os.Bundle
import android.view.View
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.fragment.app.Fragment
import com.alexender.fileconverter.R
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class SettingsFragment :
    Fragment(R.layout.fragment_settings) {

    companion object {

        private const val PREFS_NAME =
            "convectorfiles_settings"

        private const val KEY_THEME =
            "theme"

        private const val THEME_SYSTEM =
            "system"

        private const val THEME_LIGHT =
            "light"

        private const val THEME_DARK =
            "dark"
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(
            view,
            savedInstanceState
        )

        val preferences =
            requireContext()
                .getSharedPreferences(
                    PREFS_NAME,
                    0
                )

        /*
         * ============================================================
         * ТЕМА
         * ============================================================
         */

        val themeRadioGroup =
            view.findViewById<RadioGroup>(
                R.id.themeRadioGroup
            )

        val savedTheme =
            preferences.getString(
                KEY_THEME,
                THEME_SYSTEM
            )

        when (savedTheme) {

            THEME_LIGHT ->
                themeRadioGroup.check(
                    R.id.themeLight
                )

            THEME_DARK ->
                themeRadioGroup.check(
                    R.id.themeDark
                )

            else ->
                themeRadioGroup.check(
                    R.id.themeSystem
                )
        }

        themeRadioGroup
            .setOnCheckedChangeListener {
                    _,
                    checkedId ->

                when (checkedId) {

                    R.id.themeLight -> {

                        preferences
                            .edit()
                            .putString(
                                KEY_THEME,
                                THEME_LIGHT
                            )
                            .apply()

                        AppCompatDelegate
                            .setDefaultNightMode(
                                AppCompatDelegate
                                    .MODE_NIGHT_NO
                            )
                    }

                    R.id.themeDark -> {

                        preferences
                            .edit()
                            .putString(
                                KEY_THEME,
                                THEME_DARK
                            )
                            .apply()

                        AppCompatDelegate
                            .setDefaultNightMode(
                                AppCompatDelegate
                                    .MODE_NIGHT_YES
                            )
                    }

                    else -> {

                        preferences
                            .edit()
                            .putString(
                                KEY_THEME,
                                THEME_SYSTEM
                            )
                            .apply()

                        AppCompatDelegate
                            .setDefaultNightMode(
                                AppCompatDelegate
                                    .MODE_NIGHT_FOLLOW_SYSTEM
                            )
                    }
                }
            }

        /*
         * ============================================================
         * ЯЗЫК
         * ============================================================
         */

        val languageCard =
            view.findViewById<MaterialCardView>(
                R.id.languageCard
            )

        val currentLanguageText =
            view.findViewById<TextView>(
                R.id.currentLanguageText
            )

        updateCurrentLanguageText(
            currentLanguageText
        )

        languageCard.setOnClickListener {

            showLanguageDialog()
        }
    }

    private fun showLanguageDialog() {

        val languages =
            arrayOf(
                getString(
                    R.string.language_system
                ),

                getString(
                    R.string.language_russian
                ),

                getString(
                    R.string.language_english
                )
            )

        val currentLocales =
            AppCompatDelegate
                .getApplicationLocales()

        val selectedIndex =
            when {

                currentLocales.isEmpty ->
                    0

                currentLocales[0]
                    ?.language == "ru" ->
                    1

                currentLocales[0]
                    ?.language == "en" ->
                    2

                else ->
                    0
            }

        MaterialAlertDialogBuilder(
            requireContext()
        )
            .setTitle(
                getString(
                    R.string.language_dialog_title
                )
            )

            .setSingleChoiceItems(
                languages,
                selectedIndex
            ) {
                    dialog,
                    which ->

                when (which) {

                    0 -> {

                        AppCompatDelegate
                            .setApplicationLocales(
                                LocaleListCompat
                                    .getEmptyLocaleList()
                            )
                    }

                    1 -> {

                        AppCompatDelegate
                            .setApplicationLocales(
                                LocaleListCompat
                                    .forLanguageTags(
                                        "ru"
                                    )
                            )
                    }

                    2 -> {

                        AppCompatDelegate
                            .setApplicationLocales(
                                LocaleListCompat
                                    .forLanguageTags(
                                        "en"
                                    )
                            )
                    }
                }

                dialog.dismiss()
            }

            .setNegativeButton(
                getString(
                    R.string.cancel
                ),
                null
            )

            .show()
    }

    private fun updateCurrentLanguageText(
        textView: TextView
    ) {

        val locales =
            AppCompatDelegate
                .getApplicationLocales()

        textView.text =
            when {

                locales.isEmpty ->

                    getString(
                        R.string.language_system
                    )

                locales[0]
                    ?.language == "ru" ->

                    getString(
                        R.string.language_russian
                    )

                locales[0]
                    ?.language == "en" ->

                    getString(
                        R.string.language_english
                    )

                else ->

                    getString(
                        R.string.language_system
                    )
            }
    }
}