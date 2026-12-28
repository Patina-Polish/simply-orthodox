package com.lilott8apps.simplyorthodox.ui.home

import android.content.Context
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
import com.lilott8apps.simplyorthodox.R
import com.lilott8apps.simplyorthodox.data.OrthoDay
import com.lilott8apps.simplyorthodox.data.WidgetConfig
import com.lilott8apps.simplyorthodox.widget.SectionType
import com.lilott8apps.simplyorthodox.widget.WidgetTextFormatter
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
    private val sections: LinearLayout

    init {
        LayoutInflater.from(context).inflate(R.layout.content_home, this, true)
        loading = findViewById(R.id.home_loading)
        error = findViewById(R.id.home_error)
        scroll = findViewById(R.id.home_scroll)
        title = findViewById(R.id.home_title)
        sections = findViewById(R.id.home_sections)
        findViewById<View>(R.id.home_retry_button).setOnClickListener { onRetry?.invoke() }
        attachDaySwipe()
    }

    fun show(state: HomeState) {
        if (state.day != null) {
            render(state.day)
        } else {
            // Just the date, right away: it confirms the swipe before anything loads.
            title.text = state.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
            sections.removeAllViews()
            scroll.scrollTo(0, 0)
        }
        error.visibility = if (state.failed) VISIBLE else GONE
        loading.visibility = if (state.day == null && !state.failed) VISIBLE else GONE
    }

    private fun render(day: OrthoDay) {
        val content = WidgetTextFormatter.format(day, WidgetConfig())
        title.text = content.title
        sections.removeAllViews()
        if (content.isEmpty) {
            sections.addView(TextView(context).apply {
                setText(R.string.home_empty)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            })
        }
        for (section in content.sections) {
            val card = LayoutInflater.from(context).inflate(R.layout.item_day_section, sections, false)
            card.findViewById<ImageView>(R.id.section_icon).apply {
                setImageResource(sectionIcon(section.type))
                visibility = VISIBLE
            }
            card.findViewById<TextView>(R.id.section_header).text = section.header
            card.findViewById<TextView>(R.id.section_body).text = section.body
            sections.addView(card)
        }
    }

    private fun sectionIcon(type: SectionType): Int = when (type) {
        SectionType.FASTING -> R.drawable.ic_section_fasting
        SectionType.FEASTS -> R.drawable.ic_section_feasts
        SectionType.SAINTS -> R.drawable.ic_section_saints
        SectionType.READINGS -> R.drawable.ic_section_readings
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
        /** Minimum horizontal travel (px) before a fling counts as a day swipe. */
        const val SWIPE_MIN_DISTANCE = 120f
        /** Minimum horizontal fling speed (px/s) to step the day. */
        const val SWIPE_MIN_VELOCITY = 200f
    }
}
