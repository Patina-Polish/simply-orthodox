package app.patinaandpolish.simplyorthodox.ui.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.button.MaterialButton
import app.patinaandpolish.simplyorthodox.OrthoWidgetConfigureActivity
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.WidgetConfig
import app.patinaandpolish.simplyorthodox.data.WidgetPreferences
import app.patinaandpolish.simplyorthodox.data.WidgetTheme
import app.patinaandpolish.simplyorthodox.widget.OrthoGlanceWidgetReceiver

/**
 * The Widgets pane: adds a widget and edits existing ones. Create it in the [activity]'s
 * `onCreate`, once its layout is set; it needs nothing after that.
 */
class WidgetsPane(private val activity: AppCompatActivity) : DefaultLifecycleObserver {

    private val manager = AppWidgetManager.getInstance(activity)
    private val existingHeader: TextView = activity.findViewById(R.id.existing_widgets_header)
    private val existingContainer: LinearLayout = activity.findViewById(R.id.existing_widgets_container)

    init {
        val addButton = activity.findViewById<MaterialButton>(R.id.add_widget_button)
        val hint = activity.findViewById<TextView>(R.id.add_widget_hint)

        if (manager.isRequestPinAppWidgetSupported) {
            addButton.setOnClickListener {
                val provider = ComponentName(activity, OrthoGlanceWidgetReceiver::class.java)
                manager.requestPinAppWidget(provider, null, configureAddedWidget())
            }
        } else {
            // Some launchers don't support programmatic pinning.
            addButton.isEnabled = false
            hint.setText(R.string.main_pin_unsupported)
        }
        activity.lifecycle.addObserver(this)
    }

    /** Opens the settings of a widget the launcher just added; it fills in which one. */
    private fun configureAddedWidget() = PendingIntent.getActivity(
        activity, 0,
        Intent(activity, OrthoWidgetConfigureActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    )

    /** Rebuilds the edit list, as widgets come and go on the home screen. */
    override fun onResume(owner: LifecycleOwner) {
        existingContainer.removeAllViews()

        val ids = manager.getAppWidgetIds(
            ComponentName(activity, OrthoGlanceWidgetReceiver::class.java)
        )
        val hasWidgets = ids.isNotEmpty()
        existingHeader.visibility = if (hasWidgets) View.VISIBLE else View.GONE

        ids.sorted().forEachIndexed { index, id ->
            val config = WidgetPreferences.load(activity, id)
            val button = MaterialButton(
                activity, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle,
            ).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
                text = activity.getString(R.string.main_edit_widget, index + 1, summary(config))
                setOnClickListener { editWidget(id) }
            }
            existingContainer.addView(button)
        }
    }

    private fun summary(config: WidgetConfig): String {
        val calendar = activity.getString(
            if (config.useJulian) R.string.config_calendar_julian
            else R.string.config_calendar_gregorian
        )
        val theme = activity.getString(
            when (config.theme) {
                WidgetTheme.LIGHT -> R.string.config_theme_light
                WidgetTheme.DARK -> R.string.config_theme_dark
                WidgetTheme.TRANSPARENT -> R.string.config_theme_transparent
                WidgetTheme.SYSTEM -> R.string.config_theme_system
            }
        )
        return "$calendar · $theme"
    }

    private fun editWidget(widgetId: Int) {
        val intent = Intent(activity, OrthoWidgetConfigureActivity::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
        activity.startActivity(intent)
    }
}
