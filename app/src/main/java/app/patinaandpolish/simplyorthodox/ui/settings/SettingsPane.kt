package app.patinaandpolish.simplyorthodox.ui.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import app.patinaandpolish.simplyorthodox.OrthoApp
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.Hour
import app.patinaandpolish.simplyorthodox.data.OrthoRepository
import app.patinaandpolish.simplyorthodox.data.WidgetPreferences
import app.patinaandpolish.simplyorthodox.notify.ReminderJob
import app.patinaandpolish.simplyorthodox.notify.ReminderKind
import app.patinaandpolish.simplyorthodox.notify.Reminders
import app.patinaandpolish.simplyorthodox.widget.OrthoGlanceWidget
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.time.LocalTime
import java.util.Calendar

/**
 * The Settings pane: the app's calendar and the reminders. Create it in the [activity]'s
 * `onCreate`, once its layout is set; it needs nothing after that. [onCalendarChange] is for
 * whoever else in the activity is showing a day.
 */
class SettingsPane(
    private val activity: AppCompatActivity,
    private val onCalendarChange: () -> Unit,
) : DefaultLifecycleObserver {

    private val repository = OrthoRepository.create(activity)
    private val reminders = Reminders.create(activity)

    /** One per kind, so the answer reaches the right switch even after a rotation. */
    private val notificationPermission = ReminderKind.entries.associateWith { kind ->
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            reminderSwitch(kind).isChecked = granted
            if (granted) {
                reminders.setOn(kind, true)
                showExactAlarmsCard()
            } else {
                Toast.makeText(activity, R.string.main_notif_denied, Toast.LENGTH_LONG).show()
            }
        }
    }

    init {
        setupCalendar()
        setupReminders()
        activity.lifecycle.addObserver(this)
    }

    /** The user may be back from Android's settings. */
    override fun onResume(owner: LifecycleOwner) = showExactAlarmsCard()

    private fun setupCalendar() {
        val group = activity.findViewById<RadioGroup>(R.id.app_calendar_group)
        group.check(if (repository.useJulian) R.id.app_radio_julian else R.id.app_radio_gregorian)
        group.setOnCheckedChangeListener { _, checkedId ->
            val useJulian = checkedId == R.id.app_radio_julian
            if (useJulian == repository.useJulian) return@setOnCheckedChangeListener
            repository.useJulian = useJulian
            onCalendarChange()
            WidgetPreferences.onAppCalendarChanged()
            // Not the activity's scope: rotating right after the tap would cancel it.
            OrthoApp.appScope.launch { OrthoGlanceWidget().updateAll(activity.applicationContext) }
        }
    }

    private fun reminderSwitch(kind: ReminderKind): MaterialSwitch = activity.findViewById(
        when (kind) {
            ReminderKind.DAILY -> R.id.switch_notifications
            ReminderKind.FOLLOW -> R.id.switch_follow_notify
            ReminderKind.HOURS -> R.id.switch_hours_notify
        }
    )

    private fun setupReminders() {
        for (kind in ReminderKind.entries) {
            val switch = reminderSwitch(kind)
            switch.isChecked = reminders.isOn(kind)
            switch.setOnCheckedChangeListener { _, checked ->
                if (checked && !canNotify()) {
                    notificationPermission.getValue(kind).launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    reminders.setOn(kind, checked)
                    showExactAlarmsCard()
                }
            }
        }
        activity.findViewById<View>(R.id.exact_alarms_button).setOnClickListener {
            activity.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", activity.packageName, null))
            )
        }

        bindTimeButton(activity.findViewById(R.id.notif_time_button), ReminderJob.DAILY) {
            activity.getString(R.string.main_notif_time, it)
        }
        val hoursContainer = activity.findViewById<LinearLayout>(R.id.hours_container)
        for (job in ReminderJob.entries) {
            if (job.hour != null) hoursContainer.addView(hourRow(job, job.hour))
        }
    }

    private fun showExactAlarmsCard() {
        activity.findViewById<View>(R.id.exact_alarms_card).isVisible = reminders.needExactAlarms()
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** Shows [job]'s time on [button], and changes it on a tap. */
    private fun bindTimeButton(
        button: MaterialButton,
        job: ReminderJob,
        label: (String) -> String = { it },
    ) {
        fun show() {
            button.text = label(formatTime(reminders.time(job)))
        }
        show()
        button.setOnClickListener {
            val current = reminders.time(job)
            TimePickerDialog(
                activity,
                { _, hour, minute ->
                    reminders.setTime(job, LocalTime.of(hour, minute))
                    show()
                },
                current.hour,
                current.minute,
                false,
            ).show()
        }
    }

    /** A row: the Hour's name on the left, a time button on the right. */
    private fun hourRow(job: ReminderJob, hour: Hour): View {
        val row = LinearLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val label = TextView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f,
            )
            setText(hour.label)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
        }

        val timeButton = MaterialButton(
            activity, null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle,
        )
        bindTimeButton(timeButton, job)

        row.addView(label)
        row.addView(timeButton)
        return row
    }

    private fun formatTime(time: LocalTime): String {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, time.hour)
            set(Calendar.MINUTE, time.minute)
        }
        return DateFormat.getTimeInstance(DateFormat.SHORT).format(calendar.time)
    }
}
