package app.patinaandpolish.simplyorthodox

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.CompoundButton
import android.widget.RadioGroup
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import app.patinaandpolish.simplyorthodox.data.DateStyle
import app.patinaandpolish.simplyorthodox.data.FontScale
import app.patinaandpolish.simplyorthodox.data.WidgetConfig
import app.patinaandpolish.simplyorthodox.data.WidgetPreferences
import app.patinaandpolish.simplyorthodox.data.WidgetTheme
import app.patinaandpolish.simplyorthodox.widget.OrthoGlanceWidget
import androidx.glance.appwidget.updateAll
import androidx.core.view.children
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Lets the user choose the calendar, appearance, and which sections appear.
 *
 * Used both when a widget is first placed and when an existing widget is edited
 * (via the host's reconfigure action or the in-app edit list). It always loads
 * the widget's current settings, so editing pre-fills the existing choices.
 */
class OrthoWidgetConfigureActivity : AppCompatActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    private lateinit var calendarGroup: RadioGroup
    private lateinit var themeGroup: RadioGroup
    private lateinit var fontGroup: RadioGroup
    private lateinit var dateGroup: RadioGroup
    private lateinit var headerSwitch: CompoundButton
    private lateinit var iconsSwitch: CompoundButton
    private lateinit var iconColorsGroup: RadioGroup
    private lateinit var fastingSwitch: CompoundButton
    private lateinit var saintsSwitch: CompoundButton
    private lateinit var feastsSwitch: CompoundButton
    private lateinit var readingsSwitch: CompoundButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // If the user backs out during first placement, don't add the widget.
        setResult(Activity.RESULT_CANCELED)

        setContentView(R.layout.activity_widget_configure)

        widgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        calendarGroup = findViewById(R.id.calendar_group)
        themeGroup = findViewById(R.id.theme_group)
        fontGroup = findViewById(R.id.font_group)
        dateGroup = findViewById(R.id.date_group)
        headerSwitch = findViewById(R.id.switch_header)
        iconsSwitch = findViewById(R.id.switch_icons)
        iconColorsGroup = findViewById(R.id.icon_colors_group)
        // Without icons there is nothing to color.
        iconsSwitch.setOnCheckedChangeListener { _, checked ->
            iconColorsGroup.children.forEach { it.isEnabled = checked }
        }
        fastingSwitch = findViewById(R.id.switch_fasting)
        saintsSwitch = findViewById(R.id.switch_saints)
        feastsSwitch = findViewById(R.id.switch_feasts)
        readingsSwitch = findViewById(R.id.switch_readings)

        // When editing an existing widget, label the button "Save" rather than "Add".
        val saveButton = findViewById<MaterialButton>(R.id.save_button)
        if (isExistingWidget()) {
            saveButton.setText(R.string.config_save_existing)
        }
        saveButton.setOnClickListener { save() }

        bind(WidgetPreferences.load(this, widgetId))
    }

    /** Only a launcher placing a widget waits for a result; otherwise it's already there. */
    private fun isExistingWidget(): Boolean =
        callingActivity == null || WidgetPreferences.exists(this, widgetId)

    private fun bind(config: WidgetConfig) {
        calendarGroup.check(if (config.useJulian) R.id.radio_julian else R.id.radio_gregorian)
        themeGroup.check(
            when (config.theme) {
                WidgetTheme.LIGHT -> R.id.radio_theme_light
                WidgetTheme.DARK -> R.id.radio_theme_dark
                WidgetTheme.TRANSPARENT -> R.id.radio_theme_transparent
                WidgetTheme.SYSTEM -> R.id.radio_theme_system
            }
        )
        dateGroup.check(
            when (config.dateStyle) {
                DateStyle.FULL -> R.id.radio_date_full
                DateStyle.LONG -> R.id.radio_date_long
                DateStyle.MEDIUM -> R.id.radio_date_medium
                DateStyle.SHORT -> R.id.radio_date_short
                DateStyle.NONE -> R.id.radio_date_none
            }
        )
        fontGroup.check(
            when (config.fontScale) {
                FontScale.SMALL -> R.id.radio_font_small
                FontScale.MEDIUM -> R.id.radio_font_medium
                FontScale.LARGE -> R.id.radio_font_large
            }
        )
        headerSwitch.isChecked = config.showHeader
        iconsSwitch.isChecked = config.showIcons
        iconColorsGroup.check(
            if (config.liturgicalColors) R.id.radio_icon_colors_liturgical else R.id.radio_icon_colors_theme
        )
        fastingSwitch.isChecked = config.showFasting
        saintsSwitch.isChecked = config.showSaints
        feastsSwitch.isChecked = config.showFeasts
        readingsSwitch.isChecked = config.showReadings
    }

    private fun currentConfig(): WidgetConfig = WidgetConfig(
        useJulian = calendarGroup.checkedRadioButtonId == R.id.radio_julian,
        theme = when (themeGroup.checkedRadioButtonId) {
            R.id.radio_theme_light -> WidgetTheme.LIGHT
            R.id.radio_theme_dark -> WidgetTheme.DARK
            R.id.radio_theme_transparent -> WidgetTheme.TRANSPARENT
            else -> WidgetTheme.SYSTEM
        },
        fontScale = when (fontGroup.checkedRadioButtonId) {
            R.id.radio_font_small -> FontScale.SMALL
            R.id.radio_font_large -> FontScale.LARGE
            else -> FontScale.MEDIUM
        },
        showHeader = headerSwitch.isChecked,
        dateStyle = when (dateGroup.checkedRadioButtonId) {
            R.id.radio_date_long -> DateStyle.LONG
            R.id.radio_date_medium -> DateStyle.MEDIUM
            R.id.radio_date_short -> DateStyle.SHORT
            R.id.radio_date_none -> DateStyle.NONE
            else -> DateStyle.FULL
        },
        showIcons = iconsSwitch.isChecked,
        liturgicalColors = iconColorsGroup.checkedRadioButtonId == R.id.radio_icon_colors_liturgical,
        showFasting = fastingSwitch.isChecked,
        showSaints = saintsSwitch.isChecked,
        showFeasts = feastsSwitch.isChecked,
        showReadings = readingsSwitch.isChecked,
    )

    private fun save() {
        WidgetPreferences.save(this, widgetId, currentConfig())
        setResult(
            Activity.RESULT_OK,
            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId),
        )

        // Render the widget in-process and only close once it's been pushed, so
        // the change shows immediately. This is fast because the parsed day is
        // cached in memory; the timeout guards the rare case that needs a fetch
        // (e.g. a calendar change) so the screen never appears to hang.
        lifecycleScope.launch {
            withTimeoutOrNull(2_000) { OrthoGlanceWidget().updateAll(applicationContext) }
            finish()
        }
    }
}
