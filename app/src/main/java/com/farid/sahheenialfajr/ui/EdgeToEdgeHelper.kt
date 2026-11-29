package com.farid.sahheenialfajr.ui

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

object EdgeToEdgeHelper {

    fun applyScrollableInsets(scrollView: View) {
        val baseLeft = scrollView.paddingLeft
        val baseTop = scrollView.paddingTop
        val baseRight = scrollView.paddingRight
        val baseBottom = scrollView.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(scrollView) { view, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(
                baseLeft + insets.left,
                baseTop + insets.top,
                baseRight + insets.right,
                baseBottom + insets.bottom
            )
            windowInsets
        }
    }

    fun applyToolbarAndScrollInsets(toolbar: View, scrollView: View) {
        val tbLeft = toolbar.paddingLeft
        val tbTop = toolbar.paddingTop
        val tbRight = toolbar.paddingRight
        val tbBottom = toolbar.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(toolbar) { view, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(
                tbLeft + insets.left,
                tbTop + insets.top,
                tbRight + insets.right,
                tbBottom
            )
            windowInsets
        }

        val svLeft = scrollView.paddingLeft
        val svTop = scrollView.paddingTop
        val svRight = scrollView.paddingRight
        val svBottom = scrollView.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(scrollView) { view, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(
                svLeft + insets.left,
                svTop,
                svRight + insets.right,
                svBottom + insets.bottom
            )
            windowInsets
        }
    }
}
