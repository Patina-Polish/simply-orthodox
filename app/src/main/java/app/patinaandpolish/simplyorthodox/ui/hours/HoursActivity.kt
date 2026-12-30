package app.patinaandpolish.simplyorthodox.ui.hours

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.PopupMenu
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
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
    private lateinit var section: TextView

    /** Each section's name and heading, in order. */
    private var sections = emptyList<Pair<String, View>>()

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
        section = findViewById(R.id.hours_section)
        section.setOnClickListener { showContents() }
        scroll.setOnScrollChangeListener(NestedScrollView.OnScrollChangeListener { _, _, _, _, _ -> showSection() })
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
        sections = HourText.load(this).blocks(hour, plan, date).mapNotNull { block ->
            val view = view(block).also(blocks::addView)
            (block.text to view).takeIf { block.kind == BlockKind.HEADING }
        }
        blocks.doOnLayout { showSection() }
    }

    private fun currentSection(): Int = when {
        // The last ones may be too short to reach the top.
        !scroll.canScrollVertically(1) -> sections.lastIndex
        else -> sections.indexOfLast { (_, heading) -> top(heading) <= scroll.scrollY }.coerceAtLeast(0)
    }

    private fun top(heading: View) = blocks.top + heading.top

    private fun showSection() {
        val name = sections.getOrNull(currentSection())?.first ?: return
        if (section.text.toString() == name) return
        section.text = name
        section.contentDescription = getString(R.string.hours_section_desc, name)
    }

    private fun showContents() {
        PopupMenu(this, section).apply {
            sections.forEachIndexed { index, (name, _) -> menu.add(0, index, index, name) }
            menu.setGroupCheckable(0, true, true)
            menu.findItem(currentSection())?.isChecked = true
            setOnMenuItemClickListener {
                val heading = sections[it.itemId].second
                scroll.scrollTo(0, top(heading))
                heading.findViewById<View>(R.id.block_text)
                    .performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
                true
            }
        }.show()
    }

    private fun view(block: HourBlock): View {
        val noted = block.count != null || block.action != null
        val layout = when {
            block.kind == BlockKind.HEADING -> R.layout.item_hour_heading
            noted -> R.layout.item_hour_noted
            else -> R.layout.item_hour_block
        }
        val view = layoutInflater.inflate(layout, blocks, false)
        view.findViewById<TextView>(R.id.block_text).text = block.text
        if (noted) {
            view.findViewById<TextView>(R.id.block_count).showOrHide(block.count)
            view.findViewById<TextView>(R.id.block_action).showOrHide(block.action)
        }
        return view
    }

    private fun TextView.showOrHide(value: String?) {
        text = value
        isVisible = value != null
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
