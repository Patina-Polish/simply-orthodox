package app.patinaandpolish.simplyorthodox.ui.home

import android.content.Context
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.google.android.material.card.MaterialCardView
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.Coming
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.Reading
import app.patinaandpolish.simplyorthodox.data.SectionKind
import app.patinaandpolish.simplyorthodox.data.Vestment
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem
import app.patinaandpolish.simplyorthodox.data.celebration
import app.patinaandpolish.simplyorthodox.data.headline
import app.patinaandpolish.simplyorthodox.data.homeSections
import app.patinaandpolish.simplyorthodox.data.vestment
import app.patinaandpolish.simplyorthodox.ui.dateHeading
import app.patinaandpolish.simplyorthodox.ui.fastText
import kotlin.math.abs
import kotlin.math.roundToInt

/** The Home pane: one day's calendar content, with its own loading and error states. */
class HomeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    var onRetry: (() -> Unit)? = null

    /** A horizontal swipe: +1 for the next day, -1 for the previous. */
    var onStep: ((Long) -> Unit)? = null

    /** A saint in the catalog was tapped. */
    var onItemClick: ((CatalogListItem) -> Unit)? = null

    /** A reading was tapped: its place in the day's readings. */
    var onReadingClick: ((Int) -> Unit)? = null

    private val loading: View
    private val error: View
    private val scroll: ScrollView
    private val title: TextView
    private val theme: TextView
    private val celebration: TextView
    private val coming: TextView
    private val sections: LinearLayout

    init {
        LayoutInflater.from(context).inflate(R.layout.content_home, this, true)
        loading = findViewById(R.id.home_loading)
        error = findViewById(R.id.home_error)
        scroll = findViewById(R.id.home_scroll)
        title = findViewById(R.id.home_title)
        theme = findViewById(R.id.home_theme)
        celebration = findViewById(R.id.home_celebration)
        coming = findViewById(R.id.home_coming)
        sections = findViewById(R.id.home_sections)
        findViewById<View>(R.id.home_retry_button).setOnClickListener { onRetry?.invoke() }
    }

    fun show(state: HomeState, useJulian: Boolean) {
        // The date shows right away: it confirms the swipe before anything loads.
        title.text = context.dateHeading(state.date, useJulian)
        theme.showOrHide(state.day?.headline)
        celebration.showOrHide(state.day?.celebration)
        if (state.day != null) {
            render(state.day, state.links)
        } else {
            sections.removeAllViews()
            scroll.scrollTo(0, 0)
        }
        error.visibility = if (state.failed) VISIBLE else GONE
        loading.visibility = if (state.day == null && !state.failed) VISIBLE else GONE
    }

    /** The next great feast or fast, or null to say nothing. */
    fun showComing(next: Coming?) = coming.showOrHide(next?.let {
        when {
            it.days == 1 -> context.getString(R.string.coming_tomorrow, it.name)
            it.days < 14 -> context.getString(R.string.coming_days, it.name, it.days)
            else -> context.getString(R.string.coming_weeks, it.name, (it.days / 7f).roundToInt())
        }
    })

    private fun TextView.showOrHide(value: String?) {
        text = value
        visibility = if (value.isNullOrBlank()) GONE else VISIBLE
    }

    private fun render(day: OrthoDay, links: Map<String, List<CatalogListItem>>) {
        sections.removeAllViews()
        val content = day.homeSections()
        if (content.isEmpty()) {
            sections.addView(TextView(context).apply {
                setText(R.string.home_empty)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            })
        }
        for (section in content) {
            val card = LayoutInflater.from(context).inflate(R.layout.item_day_section, sections, false)
            card.findViewById<ImageView>(R.id.section_icon).apply {
                setImageResource(section.kind.icon)
            }
            day.vestment(section.kind)?.let { color(card as MaterialCardView, it) }
            card.findViewById<TextView>(R.id.section_header).setText(section.kind.title)
            val body = card.findViewById<TextView>(R.id.section_body)
            if (section.lines.any { it.reading != null || it.text in links }) {
                body.visibility = GONE
                val list = card.findViewById<LinearLayout>(R.id.section_lines)
                section.lines.forEachIndexed { index, line ->
                    list.addView(
                        if (line.reading != null) readingRow(list, line.text, line.reading, index)
                        else row(list, line.text, links[line.text].orEmpty())
                    )
                }
            } else {
                body.text = section.lines.first().takeIf { it.fast != null }?.let(context::fastText) ?: section.stacked
            }
            sections.addView(card)
        }
    }

    /** One feast or saint; tappable when the catalog has [items] for it. */
    private fun row(list: ViewGroup, line: String, items: List<CatalogListItem>): View {
        if (items.isEmpty()) return line(list, R.layout.item_day_line, line)
        val row = line(list, R.layout.item_day_link, line)
        row.setOnClickListener {
            if (items.size == 1) onItemClick?.invoke(items.first()) else chooseFrom(items, row)
        }
        return row
    }

    /** The day's reading at [index]; tappable when we have its text. */
    private fun readingRow(list: ViewGroup, text: String, reading: Reading, index: Int): View {
        if (reading.copyrighted) {
            return line(list, R.layout.item_day_line, text + "\n" + context.getString(R.string.reading_copyrighted))
        }
        if (reading.passage.isEmpty()) return line(list, R.layout.item_day_line, text)
        return line(list, R.layout.item_day_link, text)
            .also { it.setOnClickListener { onReadingClick?.invoke(index) } }
    }

    private fun line(list: ViewGroup, layout: Int, text: String): TextView =
        (LayoutInflater.from(context).inflate(layout, list, false) as TextView).also { it.text = text }

    /** For a line that names several saints. */
    private fun chooseFrom(items: List<CatalogListItem>, anchor: View) {
        PopupMenu(context, anchor).apply {
            items.forEachIndexed { index, item -> menu.add(0, index, index, item.name) }
            setOnMenuItemClickListener { onItemClick?.invoke(items[it.itemId]); true }
        }.show()
    }

    /** A disc of the liturgical color behind the icon, and a faint wash of it on the card. */
    private fun color(card: MaterialCardView, vestment: Vestment) {
        val color = context.getColor(vestment.color)
        card.findViewById<ImageView>(R.id.section_icon).apply {
            setBackgroundResource(R.drawable.vestment_disc)
            backgroundTintList = ColorStateList.valueOf(color)
            imageTintList = ColorStateList.valueOf(context.getColor(vestment.glyph))
        }
        card.setCardBackgroundColor(
            ColorUtils.blendARGB(card.cardBackgroundColor.defaultColor, color, WASH),
        )
    }

    private val swipes = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onFling(
            e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float,
        ): Boolean {
            if (e1 == null) return false
            val dx = e2.x - e1.x
            val dy = e2.y - e1.y
            if (abs(dx) < SWIPE_MIN_DISTANCE || abs(dx) <= abs(dy) ||
                abs(velocityX) < SWIPE_MIN_VELOCITY
            ) {
                return false
            }
            onStep?.invoke(if (dx < 0) 1 else -1)
            return true
        }
    })

    /** Watches every touch, as a swipe can start on a saint's row. That row mustn't then open. */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (swipes.onTouchEvent(event)) event.action = MotionEvent.ACTION_CANCEL
        return super.dispatchTouchEvent(event)
    }

    private companion object {
        /** How much of the liturgical color a card takes on; low, so text stays readable. */
        const val WASH = 0.12f
        /** Minimum horizontal travel (px) before a fling counts as a day swipe. */
        const val SWIPE_MIN_DISTANCE = 120f
        /** Minimum horizontal fling speed (px/s) to step the day. */
        const val SWIPE_MIN_VELOCITY = 200f
    }
}
