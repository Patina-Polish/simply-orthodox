package app.patinaandpolish.simplyorthodox.ui.month

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.color.MaterialColors
import com.google.android.material.datepicker.MaterialDatePicker
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.FastKind
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.OrthoRepository
import app.patinaandpolish.simplyorthodox.data.fastKind
import app.patinaandpolish.simplyorthodox.data.greatFeast
import app.patinaandpolish.simplyorthodox.ui.fastText
import app.patinaandpolish.simplyorthodox.ui.ruleLines
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import com.google.android.material.R as MaterialR

/** A month's fasts and great feasts. Tapping a day hands it back to Home. */
class MonthActivity : AppCompatActivity() {

    private lateinit var grid: LinearLayout
    private lateinit var key: LinearLayout

    private val locale: Locale get() = resources.configuration.locales[0]
    private val opened by lazy { LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_DATE, LocalDate.now().toEpochDay())) }

    private val model by lazy {
        // The model outlives this activity, so it mustn't hold on to it.
        val repository = OrthoRepository.create(this)
        val start = YearMonth.from(opened)
        val factory = viewModelFactory { initializer { MonthViewModel({ repository.loadMonth(it) }, start) } }
        ViewModelProvider(this, factory)[MonthViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_month)
        grid = findViewById(R.id.month_grid)
        key = findViewById(R.id.month_key)
        findViewById<MaterialToolbar>(R.id.month_toolbar).apply {
            setNavigationOnClickListener { finish() }
            inflateMenu(R.menu.month_menu)
            setOnMenuItemClickListener { pickDate(); true }
        }
        findViewById<View>(R.id.month_previous).setOnClickListener { model.step(-1) }
        findViewById<View>(R.id.month_next).setOnClickListener { model.step(1) }
        findViewById<View>(R.id.month_retry).setOnClickListener { model.retry() }
        findViewById<View>(R.id.month_julian).isVisible = OrthoRepository.create(this).useJulian
        listenToPicker() // one left open through a rotation
        applyEdgeToEdgeInsets()
        lifecycleScope.launch { model.state.collect(::show) }
    }

    private fun show(state: MonthState) {
        findViewById<TextView>(R.id.month_name).text =
            state.month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
        findViewById<View>(R.id.month_progress).isInvisible = state.days != null || state.failed
        findViewById<View>(R.id.month_error).isVisible = state.failed
        showGrid(state)
        showKey(state.days)
    }

    private fun showGrid(state: MonthState) {
        grid.removeAllViews()
        val weekStart = WeekFields.of(locale).firstDayOfWeek
        val header = addWeek()
        for (offset in 0L..6L) {
            val name = weekStart.plus(offset).getDisplayName(TextStyle.NARROW_STANDALONE, locale)
            (layoutInflater.inflate(R.layout.item_month_weekday, header, false) as TextView)
                .also { it.text = name }.let(header::addView)
        }

        val first = state.month.atDay(1)
        val before = (first.dayOfWeek.value - weekStart.value + 7) % 7
        val cells = before + state.month.lengthOfMonth()
        for (start in 0 until cells step 7) {
            val week = addWeek()
            for (cell in start until start + 7) {
                val index = cell - before
                val view = layoutInflater.inflate(R.layout.item_month_day, week, false)
                if (index in 0 until state.month.lengthOfMonth()) {
                    showDay(view, first.plusDays(index.toLong()), state.days?.get(index))
                } else {
                    view.visibility = View.INVISIBLE
                }
                week.addView(view)
            }
        }
    }

    private fun addWeek() = LinearLayout(this).also(grid::addView)

    private fun showDay(view: View, date: LocalDate, day: OrthoDay?) {
        val today = date == LocalDate.now()
        val feast = day?.greatFeast
        val ink = mark(view, day?.fastKind, today)
        view.findViewById<TextView>(R.id.day_number).apply {
            text = String.format(locale, "%d", date.dayOfMonth)
            // Gray until its fast is known, so it can't pass for a day without one.
            setTextColor(if (day == null) color(MaterialR.attr.colorOutline) else ink)
            if (today) setTypeface(typeface, Typeface.BOLD)
        }
        view.findViewById<ImageView>(R.id.day_feast).apply {
            isVisible = feast != null
            imageTintList = ColorStateList.valueOf(ink)
        }
        view.contentDescription = listOfNotNull(
            getString(R.string.home_today).takeIf { today },
            date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
            if (day == null) getString(R.string.month_not_loaded) else fastText(day),
            feast?.let { getString(R.string.month_great_feast, it) },
        ).joinToString(".\n")
        view.setOnClickListener { choose(date) }
    }

    /** What the marks stand for: only those in this month, and its great feasts by name. */
    private fun showKey(days: List<OrthoDay>?) {
        key.removeAllViews()
        findViewById<View>(R.id.month_source).isVisible = days != null
        if (days == null) return
        for (kind in days.map { it.fastKind }.distinct().sorted()) {
            addKey(
                when (kind) {
                    FastKind.NONE -> getString(R.string.month_no_mark)
                    FastKind.OTHER -> getString(R.string.month_other_rule)
                    else -> ruleLines(checkNotNull(kind.rule)).joinToString("\n")
                },
            ) { mark(it, kind) }
        }
        days.forEachIndexed { index, day ->
            val feast = day.greatFeast ?: return@forEachIndexed
            addKey(getString(R.string.month_feast, index + 1, feast)) {
                it.findViewById<View>(R.id.day_feast).isVisible = true
            }
        }
    }

    private fun addKey(text: String, draw: (View) -> Unit) {
        val row = layoutInflater.inflate(R.layout.item_month_key, key, false)
        row.findViewById<TextView>(R.id.key_text).text = text
        draw(row.findViewById(R.id.key_mark))
        key.addView(row)
    }

    /** Gives [view] the shape and color of [kind], and returns the color to draw on it. */
    private fun mark(view: View, kind: FastKind?, today: Boolean = false): Int {
        // The theme's colors, strictest darkest. Liturgical colors have other meanings.
        val (fill, on) = when (kind) {
            FastKind.STRICT -> androidx.appcompat.R.attr.colorPrimary to MaterialR.attr.colorOnPrimary
            FastKind.OIL -> MaterialR.attr.colorPrimaryContainer to MaterialR.attr.colorOnPrimaryContainer
            FastKind.FISH -> MaterialR.attr.colorTertiaryContainer to MaterialR.attr.colorOnTertiaryContainer
            FastKind.MEAT_ONLY, FastKind.OTHER -> MaterialR.attr.colorSurfaceContainerHighest to MaterialR.attr.colorOnSurface
            FastKind.NONE, null -> null to MaterialR.attr.colorOnSurface
        }
        val ink = color(on)
        val density = resources.displayMetrics.density
        val shape = GradientDrawable().apply {
            cornerRadius = 10 * density
            fill?.let { setColor(color(it)) }
            if (today) setStroke((2 * density).toInt(), color(MaterialR.attr.colorOnSurface))
        }
        val mask = GradientDrawable().apply { cornerRadius = 10 * density; setColor(ink) }
        view.background = InsetDrawable(
            RippleDrawable(ColorStateList.valueOf(color(androidx.appcompat.R.attr.colorControlHighlight)), shape, mask),
            (2 * density).toInt(),
        )
        view.findViewById<ImageView>(R.id.day_fast).apply {
            isVisible = kind?.icon != null
            kind?.icon?.let(::setImageResource)
            imageTintList = ColorStateList.valueOf(ink)
        }
        return ink
    }

    private fun color(@AttrRes attr: Int) = MaterialColors.getColor(grid, attr)

    private fun choose(date: LocalDate) {
        setResult(RESULT_OK, Intent().putExtra(EXTRA_DATE, date.toEpochDay()))
        finish()
    }

    // --- Any date, however far -------------------------------------------------

    /** The picker works in UTC midnights, which are whole epoch days. */
    private val dayMillis = Duration.ofDays(1).toMillis()

    private fun pickDate() {
        MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.home_pick_date)
            .setSelection(opened.toEpochDay() * dayMillis)
            .build()
            .showNow(supportFragmentManager, PICKER)
        listenToPicker()
    }

    @Suppress("UNCHECKED_CAST") // only pickDate uses this tag
    private fun listenToPicker() {
        val picker = supportFragmentManager.findFragmentByTag(PICKER) as? MaterialDatePicker<Long>
        picker?.addOnPositiveButtonClickListener { choose(LocalDate.ofEpochDay(Math.floorDiv(it, dayMillis))) }
    }

    /** targetSdk 36 forces edge-to-edge; pad the app bar (top) and content (bottom). */
    private fun applyEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.month_appbar)) { v, insets ->
            v.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.month_scroll)) { v, insets ->
            v.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }
    }

    companion object {
        private const val EXTRA_DATE = "extra_date"
        private const val PICKER = "month_date_picker"

        /** Opens the month [date] is in. */
        fun intent(context: Context, date: LocalDate): Intent =
            Intent(context, MonthActivity::class.java).putExtra(EXTRA_DATE, date.toEpochDay())

        /** The day tapped, from this activity's result, or null if it was closed. */
        fun chosenDate(result: Intent?): LocalDate? =
            result?.getLongExtra(EXTRA_DATE, Long.MIN_VALUE)?.takeIf { it != Long.MIN_VALUE }?.let(LocalDate::ofEpochDay)
    }
}
