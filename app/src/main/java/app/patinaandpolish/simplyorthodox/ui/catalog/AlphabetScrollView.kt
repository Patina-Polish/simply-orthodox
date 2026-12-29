package app.patinaandpolish.simplyorthodox.ui.catalog

import android.content.Context
import android.graphics.drawable.GradientDrawable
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
import com.google.android.material.color.MaterialColors
import com.google.android.material.R as MaterialR

/**
 * Self-contained alphabetical browser: a [RecyclerView] with an
 * [AlphabetIndexBar] rail for fast-scroll, a bubble enlarging the letter under the
 * finger, name search, and internal loading and empty states. Owning its own children means two instances (Icons + Saints panes)
 * can coexist without view-id collisions.
 */
class AlphabetScrollView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val recycler = RecyclerView(context)
    private val indexBar = AlphabetIndexBar(context)
    private val bubble = TextView(context)
    private val progress = ProgressBar(context)
    private val emptyView = TextView(context)
    private val adapter = CatalogAdapter(
        isFollowed = { isFollowed?.invoke(it) ?: false },
        onLongClick = { item, anchor -> onItemLongClick?.invoke(item, anchor) },
        onClick = { onItemClick?.invoke(it) },
    )
    private val layoutManager = LinearLayoutManager(context)
    private var loaded = false
    private var searching = false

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

        indexBar.onLetterSelected = { letter, y ->
            bubble.text = letter.toString()
            bubble.y = (indexBar.top + y - dp(BUBBLE) / 2f)
                .coerceIn(0f, (height - dp(BUBBLE)).coerceAtLeast(0).toFloat())
            bubble.visibility = View.VISIBLE
            val pos = adapter.firstPositionForLetter(letter)
            if (pos >= 0) layoutManager.scrollToPositionWithOffset(pos, 0)
        }
        indexBar.onReleased = { bubble.visibility = View.GONE }
        addView(
            indexBar,
            LayoutParams(dp(28), LayoutParams.MATCH_PARENT, Gravity.END).apply {
                topMargin = dp(8)
                bottomMargin = dp(8)
            },
        )

        bubble.gravity = Gravity.CENTER
        bubble.setTextAppearance(MaterialR.style.TextAppearance_Material3_HeadlineLarge)
        bubble.setTextColor(MaterialColors.getColor(this, MaterialR.attr.colorOnPrimaryContainer))
        bubble.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(MaterialColors.getColor(this@AlphabetScrollView, MaterialR.attr.colorPrimaryContainer))
        }
        bubble.visibility = View.GONE
        addView(
            bubble,
            // Clear of the rail, so the finger doesn't cover it.
            LayoutParams(dp(BUBBLE), dp(BUBBLE), Gravity.TOP or Gravity.END).apply { marginEnd = dp(56) },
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

    /** Filters by name; null ends the search. The rail would be squashed by the keyboard, so it hides. */
    fun search(query: String?) {
        searching = query != null
        adapter.query = query.orEmpty()
        if (!loaded) return // submit() applies it
        layoutManager.scrollToPositionWithOffset(0, 0)
        showRows()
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
        loaded = true
        adapter.submit(items)
        showRows()
    }

    private fun showRows() {
        if (adapter.itemCount == 0) {
            showMessage(resources.getString(R.string.catalog_no_matches))
            return
        }
        progress.visibility = View.GONE
        recycler.visibility = View.VISIBLE
        indexBar.visibility = if (searching) View.GONE else View.VISIBLE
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

    private companion object {
        const val BUBBLE = 72 // dp
    }
}
