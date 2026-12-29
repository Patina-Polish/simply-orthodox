package app.patinaandpolish.simplyorthodox.ui.home

import android.content.Context
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.google.android.material.card.MaterialCardView
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.Vestment
import app.patinaandpolish.simplyorthodox.data.celebration
import app.patinaandpolish.simplyorthodox.data.headline
import app.patinaandpolish.simplyorthodox.data.homeSections
import app.patinaandpolish.simplyorthodox.data.vestment
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs

/** The Home pane: one day's calendar content, with its own loading and error states. */
class HomeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    var onRetry: (() -> Unit)? = null

    /** A horizontal swipe: +1 for the next day, -1 for the previous. */
    var onStep: ((Long) -> Unit)? = null

    private val loading: View
    private val error: View
    private val scroll: ScrollView
    private val title: TextView
    private val theme: TextView
    private val celebration: TextView
    private val sections: LinearLayout

    init {
        LayoutInflater.from(context).inflate(R.layout.content_home, this, true)
        loading = findViewById(R.id.home_loading)
        error = findViewById(R.id.home_error)
        scroll = findViewById(R.id.home_scroll)
        title = findViewById(R.id.home_title)
        theme = findViewById(R.id.home_theme)
        celebration = findViewById(R.id.home_celebration)
        sections = findViewById(R.id.home_sections)
        findViewById<View>(R.id.home_retry_button).setOnClickListener { onRetry?.invoke() }
        attachDaySwipe()
    }

    fun show(state: HomeState) {
        // The date shows right away: it confirms the swipe before anything loads.
        title.text = state.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
        theme.showOrHide(state.day?.headline)
        celebration.showOrHide(state.day?.celebration)
        if (state.day != null) {
            render(state.day)
        } else {
            sections.removeAllViews()
            scroll.scrollTo(0, 0)
        }
        error.visibility = if (state.failed) VISIBLE else GONE
        loading.visibility = if (state.day == null && !state.failed) VISIBLE else GONE
    }

    private fun TextView.showOrHide(value: String?) {
        text = value
        visibility = if (value.isNullOrBlank()) GONE else VISIBLE
    }

    private fun render(day: OrthoDay) {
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
            card.findViewById<TextView>(R.id.section_body).text = section.stacked
            sections.addView(card)
        }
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

    private fun attachDaySwipe() {
        val detector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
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
        scroll.setOnTouchListener { _, event -> detector.onTouchEvent(event) }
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
