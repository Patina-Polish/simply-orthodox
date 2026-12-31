package app.patinaandpolish.simplyorthodox.ui.reading

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.color.MaterialColors
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.NumberedVerse
import app.patinaandpolish.simplyorthodox.data.OrthoRepository
import app.patinaandpolish.simplyorthodox.data.Reading
import app.patinaandpolish.simplyorthodox.data.label
import app.patinaandpolish.simplyorthodox.data.paragraphs
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The text of one of a day's readings. */
class ReadingActivity : AppCompatActivity() {

    private val date by lazy { LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_DATE, 0)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reading)
        findViewById<MaterialToolbar>(R.id.reading_toolbar).setNavigationOnClickListener { finish() }
        findViewById<View>(R.id.reading_retry).setOnClickListener { load() }
        applyEdgeToEdgeInsets()
        load()
    }

    /** Home has just loaded the day, so this is instant unless Android closed the app since. */
    private fun load() {
        findViewById<View>(R.id.reading_error).isVisible = false
        lifecycleScope.launch {
            val reading = OrthoRepository.create(this@ReadingActivity).load(date)
                ?.readings?.getOrNull(intent.getIntExtra(EXTRA_INDEX, 0))
            if (reading == null) findViewById<View>(R.id.reading_error).isVisible = true else show(reading)
        }
    }

    private fun show(reading: Reading) {
        findViewById<MaterialToolbar>(R.id.reading_toolbar).title = reading.label
        findViewById<TextView>(R.id.reading_day).text =
            date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
        findViewById<TextView>(R.id.reading_title).text = reading.display
        findViewById<View>(R.id.reading_note).isVisible = "LXX" in reading.display
        val text = findViewById<ViewGroup>(R.id.reading_text)
        text.removeAllViews()
        for (paragraph in reading.paragraphs()) {
            val view = layoutInflater.inflate(R.layout.item_hour_block, text, false) as TextView
            view.text = styled(paragraph)
            text.addView(view)
        }
        findViewById<View>(R.id.reading_scroll).isVisible = true
    }

    private fun styled(paragraph: List<NumberedVerse>) = SpannableStringBuilder().apply {
        val color = MaterialColors.getColor(this@ReadingActivity, androidx.appcompat.R.attr.colorPrimary, 0)
        for (verse in paragraph) {
            if (isNotEmpty()) append(" ")
            val start = length
            // A no-break space keeps the number with its verse.
            append(verse.number).append("\u00A0")
            for (span in listOf(ForegroundColorSpan(color), RelativeSizeSpan(0.75f), StyleSpan(Typeface.BOLD))) {
                setSpan(span, start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            append(verse.text)
        }
    }

    /** targetSdk 36 forces edge-to-edge; pad the app bar (top) and content (bottom). */
    private fun applyEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.reading_appbar)) { v, insets ->
            v.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.reading_scroll)) { v, insets ->
            v.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }
    }

    companion object {
        private const val EXTRA_DATE = "extra_date"
        private const val EXTRA_INDEX = "extra_index"

        /** The reading at [index] in [date]'s readings, on the app's calendar. */
        fun intent(context: Context, date: LocalDate, index: Int): Intent =
            Intent(context, ReadingActivity::class.java)
                .putExtra(EXTRA_DATE, date.toEpochDay())
                .putExtra(EXTRA_INDEX, index)
    }
}
