package app.patinaandpolish.simplyorthodox.ui.hours

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.color.MaterialColors
import com.google.android.material.tabs.TabLayout
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.BlockKind
import app.patinaandpolish.simplyorthodox.data.Hour
import app.patinaandpolish.simplyorthodox.data.HourBlock
import app.patinaandpolish.simplyorthodox.data.HourForm
import app.patinaandpolish.simplyorthodox.data.HourPlan
import app.patinaandpolish.simplyorthodox.data.HourText
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.OrthoRepository
import app.patinaandpolish.simplyorthodox.data.blocks
import app.patinaandpolish.simplyorthodox.data.headline
import app.patinaandpolish.simplyorthodox.data.hourPlan
import app.patinaandpolish.simplyorthodox.data.julianDate
import app.patinaandpolish.simplyorthodox.notify.Reminders
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Today's four Hours, one to a tab. The text ships with the app and shows at once; when the
 * day loads, its saint may change the hymns.
 */
class HoursActivity : AppCompatActivity() {

    private lateinit var tabs: TabLayout
    private lateinit var scroll: NestedScrollView
    private lateinit var blocks: ViewGroup

    private val repository by lazy { OrthoRepository.create(this) }
    private var date = LocalDate.MIN
    private var useJulian = false
    private var day: OrthoDay? = null
    private var loading: Job? = null

    /** What's on screen, so it's only redrawn when it changes. */
    private var shown: Triple<Hour, LocalDate, HourPlan>? = null

    private val hour get() = Hour.entries[tabs.selectedTabPosition]

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_hours)
        findViewById<MaterialToolbar>(R.id.hours_toolbar).setNavigationOnClickListener { finish() }
        tabs = findViewById(R.id.hours_tabs)
        scroll = findViewById(R.id.hours_scroll)
        blocks = findViewById(R.id.hours_blocks)
        applyEdgeToEdgeInsets()

        val name = savedInstanceState?.getString(EXTRA_HOUR) ?: intent.getStringExtra(EXTRA_HOUR)
        val start = Hour.entries.find { it.name == name } ?: Reminders.create(this).latestHour()
        tabs.selectTab(tabs.getTabAt(start.ordinal))
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                render()
                scroll.scrollTo(0, 0)
            }
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = scroll.smoothScrollTo(0, 0)
        })
        load()
    }

    override fun onResume() {
        super.onResume()
        // Left open overnight, back from Settings, or back online.
        val changed = date != LocalDate.now() || useJulian != repository.useJulian
        if (changed || day == null && loading?.isActive != true) load()
        if (changed) scroll.scrollTo(0, 0)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(EXTRA_HOUR, hour.name)
    }

    private fun load() {
        loading?.cancel()
        date = LocalDate.now()
        useJulian = repository.useJulian
        day = null
        loading = lifecycleScope.launch {
            day = repository.load(date, useJulian)
            render(loaded = true)
        }
        render()
    }

    private fun render(loaded: Boolean = loading?.isCompleted == true) {
        val plan = hourPlan(hour, date, useJulian, day)

        val season = when (plan.form) {
            HourForm.LENTEN -> getString(R.string.hours_lent)
            HourForm.PASCHAL -> getString(R.string.hours_bright_week)
            // A named day says so instead of its week, and without a connection.
            HourForm.ORDINARY, HourForm.HOLY_WEEK -> plan.title ?: day?.headline
        }
        findViewById<TextView>(R.id.hours_day).text = listOfNotNull(
            date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
            day?.julianDate(date)?.let { getString(R.string.home_julian_date, it) },
            season,
            plan.saint?.name,
        ).filter { it.isNotBlank() }.joinToString("\n")

        val notes = listOfNotNull(
            getString(R.string.hours_royal).takeIf { plan.royalHours },
            getString(R.string.hours_no_saint).takeIf { loaded && plan.saintMissing },
        )
        findViewById<TextView>(R.id.hours_note).apply {
            text = notes.joinToString("\n")
            isVisible = notes.isNotEmpty()
        }

        val showing = Triple(hour, date, plan.copy(saintMissing = false))
        if (showing == shown) return
        shown = showing
        blocks.removeAllViews()
        // ponytail: reads the 75 KB of text on the main thread the first time, a few milliseconds.
        HourText.load(this).blocks(hour, plan, date).forEach { blocks.addView(view(it)) }
    }

    private fun view(block: HourBlock): View {
        val layout = if (block.kind == BlockKind.HEADING) R.layout.item_hour_heading else R.layout.item_hour_block
        val view = layoutInflater.inflate(layout, blocks, false) as TextView
        view.text = block.text
        if (block.kind == BlockKind.INSTRUCTION) {
            view.setTypeface(view.typeface, Typeface.ITALIC)
            view.setTextColor(MaterialColors.getColor(view, com.google.android.material.R.attr.colorOnSurfaceVariant))
        }
        return view
    }

    /** targetSdk 36 forces edge-to-edge; pad the app bar (top) and content (bottom). */
    private fun applyEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.hours_appbar)) { v, insets ->
            v.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            v.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }
    }

    companion object {
        private const val EXTRA_HOUR = "extra_hour"

        /** Opens [hour], or the latest one whose time has passed. */
        fun intent(context: Context, hour: Hour? = null): Intent =
            Intent(context, HoursActivity::class.java).putExtra(EXTRA_HOUR, hour?.name)
    }
}
