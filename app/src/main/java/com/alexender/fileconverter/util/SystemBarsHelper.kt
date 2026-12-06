
package com.alexender.fileconverter.util

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

object SystemBarsHelper {

    /**
     * Для MainActivity.
     *
     * Учитываем только статус-бар.
     * BottomNavigationView самостоятельно
     * обрабатывает нижнюю системную область.
     */
    fun applyMainInsets(root: View) {
        applyInsets(root, includeBottom = false)
    }

    /**
     * Для экранов конвертации.
     *
     * Учитываем статус-бар и нижнюю
     * системную навигацию Android.
     */
    fun applyConverterInsets(root: View) {
        applyInsets(root, includeBottom = true)
    }

    private fun applyInsets(
        root: View,
        includeBottom: Boolean
    ) {
        val initialLeft = root.paddingLeft
        val initialTop = root.paddingTop
        val initialRight = root.paddingRight
        val initialBottom = root.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(root) {
                view, windowInsets ->

            val statusBar = windowInsets.getInsets(
                WindowInsetsCompat.Type.statusBars()
            )

            val navigationBar = windowInsets.getInsets(
                WindowInsetsCompat.Type.navigationBars()
            )

            view.setPadding(
                initialLeft + maxOf(
                    statusBar.left,
                    navigationBar.left
                ),
                initialTop + statusBar.top,
                initialRight + maxOf(
                    statusBar.right,
                    navigationBar.right
                ),
                initialBottom + if (includeBottom) {
                    navigationBar.bottom
                } else {
                    0
                }
            )

            windowInsets
        }

        ViewCompat.requestApplyInsets(root)
    }
}
