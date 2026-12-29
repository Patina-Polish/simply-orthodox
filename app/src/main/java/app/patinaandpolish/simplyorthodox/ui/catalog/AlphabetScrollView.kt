package app.patinaandpolish.simplyorthodox.ui.catalog

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem

/**
 * Self-contained alphabetical browser: a [RecyclerView] with an
 * [AlphabetIndexBar] rail for fast-scroll, plus internal loading and empty
 * states. Owning its own children means two instances (Icons + Saints panes)
 * can coexist without view-id collisions.
 */
class AlphabetScrollView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val recycler = RecyclerView(context)
    private val indexBar = AlphabetIndexBar(context)
    private val progress = ProgressBar(context)
    private val emptyView = TextView(context)
    private val adapter = CatalogAdapter(
        isFollowed = { isFollowed?.invoke(it) ?: false },
        onLongClick = { item, anchor -> onItemLongClick?.invoke(item, anchor) },
        onClick = { onItemClick?.invoke(it) },
    )
    private val layoutManager = LinearLayoutManager(context)

    var onItemClick: ((CatalogListItem) -> Unit)? = null

    /** Supplies current follow state for a given item id (drives top-sorting). */
    var isFollowed: ((String) -> Boolean)? = null

    /** Invoked on a row long-press, with the row as an anchor for a popup menu. */
    var onItemLongClick: ((CatalogListItem, View) -> Unit)? = null

    init {
        recycler.layoutManager = layoutManager
        recycler.adapter = adapter
        addView(
            recycler,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )

        indexBar.onLetterSelected = { letter ->
            val pos = adapter.firstPositionForLetter(letter)
            if (pos >= 0) layoutManager.scrollToPositionWithOffset(pos, 0)
        }
        addView(
            indexBar,
            LayoutParams(dp(28), LayoutParams.MATCH_PARENT, Gravity.END).apply {
                topMargin = dp(8)
                bottomMargin = dp(8)
            },
        )

        progress.isIndeterminate = true
        addView(
            progress,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )

        emptyView.gravity = Gravity.CENTER
        emptyView.setTextAppearance(
            com.google.android.material.R.style.TextAppearance_Material3_BodyLarge
        )
        addView(
            emptyView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply {
                val m = dp(32)
                leftMargin = m
                rightMargin = m
            },
        )

        showLoading()
    }

    fun showLoading() {
        progress.visibility = View.VISIBLE
        recycler.visibility = View.GONE
        indexBar.visibility = View.GONE
        emptyView.visibility = View.GONE
    }

    fun submit(items: List<CatalogListItem>) {
        if (items.isEmpty()) {
            showMessage(resources.getString(R.string.catalog_empty))
            return
        }
        progress.visibility = View.GONE
        adapter.submit(items)
        recycler.visibility = View.VISIBLE
        indexBar.visibility = View.VISIBLE
        emptyView.visibility = View.GONE
    }

    /** Re-sorts (favorites to top) and re-binds; call after follow state changes. */
    fun refresh() {
        adapter.resort()
    }

    /** Shows the empty/error message (catalog unavailable). */
    fun showMessage(text: CharSequence) {
        progress.visibility = View.GONE
        recycler.visibility = View.GONE
        indexBar.visibility = View.GONE
        emptyView.text = text
        emptyView.visibility = View.VISIBLE
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics,
        ).toInt()
}
