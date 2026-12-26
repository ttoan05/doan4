package com.example.homeservice.utils

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

object EdgeToEdgeUtils {

    /**
     * Pads the top of a header container so its background flows seamlessly behind the
     * status bar / display cutout while toolbar content stays cleanly below system icons.
     */
    fun applyTopInset(view: View) {
        val initialTop = view.paddingTop
        val initialLeft = view.paddingLeft
        val initialRight = view.paddingRight
        val initialBottom = view.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(view) { v, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(initialLeft, initialTop + insets.top, initialRight, initialBottom)
            windowInsets
        }
        ViewCompat.requestApplyInsets(view)
    }

    /**
     * Pads the bottom of a bottom navigation container or sticky footer so its background
     * extends behind the gesture/navigation bar without obscuring interactive controls.
     */
    fun applyBottomInset(view: View, includeIme: Boolean = false) {
        val initialTop = view.paddingTop
        val initialLeft = view.paddingLeft
        val initialRight = view.paddingRight
        val initialBottom = view.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(view) { v, windowInsets ->
            val typeMask = if (includeIme) {
                WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime()
            } else {
                WindowInsetsCompat.Type.navigationBars()
            }
            val insets = windowInsets.getInsets(typeMask)
            v.setPadding(initialLeft, initialTop, initialRight, initialBottom + insets.bottom)
            windowInsets
        }
        ViewCompat.requestApplyInsets(view)
    }

    /**
     * Keeps a standalone MaterialToolbar's surface flowing behind the status bar while
     * preserving exact vertical centering of its title, navigation icon, and action icons.
     */
    fun applyToolbarAndBottomInsets(root: View, toolbar: View, includeIme: Boolean = false) {
        val initialToolbarTop = toolbar.paddingTop
        val initialToolbarLeft = toolbar.paddingLeft
        val initialToolbarRight = toolbar.paddingRight
        val initialToolbarBottom = toolbar.paddingBottom
        val initialToolbarHeight = toolbar.layoutParams?.height ?: 0

        ViewCompat.setOnApplyWindowInsetsListener(toolbar) { v, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(
                initialToolbarLeft,
                initialToolbarTop + insets.top,
                initialToolbarRight,
                initialToolbarBottom
            )
            if (initialToolbarHeight > 0) {
                val lp = v.layoutParams
                if (lp != null && lp.height != initialToolbarHeight + insets.top) {
                    lp.height = initialToolbarHeight + insets.top
                    v.layoutParams = lp
                }
            }
            windowInsets
        }
        ViewCompat.requestApplyInsets(toolbar)
        applyBottomInset(root, includeIme = includeIme)
    }

    /**
     * Convenience helper for full-screen root views (auth screens, standalone forms/lists).
     */
    fun applySystemBarsPadding(view: View, includeIme: Boolean = false) {
        val initialTop = view.paddingTop
        val initialLeft = view.paddingLeft
        val initialRight = view.paddingRight
        val initialBottom = view.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(view) { v, windowInsets ->
            val typeMask = if (includeIme) {
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            } else {
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout()
            }
            val insets = windowInsets.getInsets(typeMask)
            v.setPadding(
                initialLeft + insets.left,
                initialTop + insets.top,
                initialRight + insets.right,
                initialBottom + insets.bottom
            )
            windowInsets
        }
        ViewCompat.requestApplyInsets(view)
    }
}
