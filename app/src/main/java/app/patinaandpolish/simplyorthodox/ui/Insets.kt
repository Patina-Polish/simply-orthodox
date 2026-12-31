package app.patinaandpolish.simplyorthodox.ui

import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
import androidx.core.view.updatePadding

/**
 * targetSdk 36 draws under the system bars, so pads a page's app [bar] and [content] clear of
 * them and of the camera cutout. Replaces any padding [bar] and [content] have of their own.
 */
fun padForSystemBars(bar: ViewGroup, content: View) {
    val covered = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
    val rows = bar.children.map { Triple(it, it.paddingLeft, it.paddingRight) }.toList()
    ViewCompat.setOnApplyWindowInsetsListener(bar) { v, insets ->
        val bars = insets.getInsets(covered)
        v.updatePadding(top = bars.top)
        // The rows, not the bar, so their backgrounds still reach the edges.
        rows.forEach { (row, left, right) -> row.updatePadding(left = left + bars.left, right = right + bars.right) }
        insets
    }
    ViewCompat.setOnApplyWindowInsetsListener(content) { v, insets ->
        insets.getInsets(covered).let { v.updatePadding(left = it.left, right = it.right, bottom = it.bottom) }
        insets
    }
}
