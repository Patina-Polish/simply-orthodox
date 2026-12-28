package com.lilott8apps.simplyorthodox

import android.Manifest
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.updatePadding
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.navigation.NavigationView
import com.lilott8apps.simplyorthodox.data.FollowPreferences
import com.lilott8apps.simplyorthodox.data.Hour
import com.lilott8apps.simplyorthodox.data.HourText
import com.lilott8apps.simplyorthodox.data.NewsItem
import com.lilott8apps.simplyorthodox.data.NewsRepository
import com.lilott8apps.simplyorthodox.data.catalog.CatalogCategory
import com.lilott8apps.simplyorthodox.data.catalog.CatalogListItem
import com.lilott8apps.simplyorthodox.data.catalog.CatalogRepository
import com.lilott8apps.simplyorthodox.ui.catalog.AlphabetScrollView
import com.lilott8apps.simplyorthodox.ui.catalog.CatalogDetailActivity
import com.lilott8apps.simplyorthodox.ui.news.NewsView
import com.lilott8apps.simplyorthodox.data.HoursPreferences
import com.lilott8apps.simplyorthodox.data.NotificationPreferences
import com.lilott8apps.simplyorthodox.data.OrthoRepository
import com.lilott8apps.simplyorthodox.data.WidgetConfig
import com.lilott8apps.simplyorthodox.data.WidgetPreferences
import com.lilott8apps.simplyorthodox.data.WidgetTheme
import com.lilott8apps.simplyorthodox.notify.FollowAlertScheduler
import com.lilott8apps.simplyorthodox.notify.HoursNotificationScheduler
import com.lilott8apps.simplyorthodox.notify.NotificationScheduler
import com.lilott8apps.simplyorthodox.widget.OrthoGlanceWidgetReceiver
import com.lilott8apps.simplyorthodox.widget.SectionType
import com.lilott8apps.simplyorthodox.widget.WidgetContent
import com.lilott8apps.simplyorthodox.widget.WidgetTextFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Calendar

/**
 * Entry point for the app. A navigation drawer (hamburger) switches between
 * six panes:
 *  - **Home** — today's Orthodox calendar content, fetched from the shared
 *    data pipeline ([OrthoRepository] → [WidgetTextFormatter]).
 *  - **News** — headlines from Orthodox outlets ([NewsRepository]).
 *  - **Widgets** — pin a widget and edit existing ones.
 *  - **Icons** and **Saints** — browsable catalogs ([CatalogRepository]).
 *  - **Settings** — the daily-notification and prayer-hours options.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var manager: AppWidgetManager
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var toolbar: MaterialToolbar

    private lateinit var contentHome: View
    private lateinit var contentWidgets: View
    private lateinit var contentSettings: View
    private lateinit var contentIcons: AlphabetScrollView
    private lateinit var contentSaints: AlphabetScrollView
    private lateinit var contentNews: NewsView
    private var newsJob: Job? = null

    /** Catalog panes load lazily on first reveal; tracks which have loaded. */
    private val loadedCatalogs = mutableSetOf<CatalogCategory>()

    private lateinit var existingHeader: TextView
    private lateinit var existingContainer: LinearLayout
    private lateinit var notifSwitch: MaterialSwitch
    private lateinit var notifTimeButton: MaterialButton
    private lateinit var hoursContainer: LinearLayout
    private lateinit var hoursNotifySwitch: MaterialSwitch
    private lateinit var followNotifySwitch: MaterialSwitch

    // Home states.
    private lateinit var homeProgress: View
    private lateinit var homeError: View
    private lateinit var homeScroll: View
    private lateinit var homeTitle: TextView
    private lateinit var homeSections: LinearLayout

    /** The date the Home pane is currently showing (local time). */
    private val selectedDate: Calendar = Calendar.getInstance()

    /** Which pane is visible; drives whether the Home date actions show. */
    private var currentPaneId: Int = R.id.nav_home

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                finalizeEnableNotifications()
            } else {
                notifSwitch.isChecked = false
                Toast.makeText(this, R.string.main_notif_denied, Toast.LENGTH_LONG).show()
            }
        }

    private val hoursNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                finalizeEnableHoursNotifications()
            } else {
                hoursNotifySwitch.isChecked = false
                Toast.makeText(this, R.string.main_notif_denied, Toast.LENGTH_LONG).show()
            }
        }

    private val followNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                finalizeEnableFollowAlerts()
            } else {
                followNotifySwitch.isChecked = false
                Toast.makeText(this, R.string.main_notif_denied, Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        manager = AppWidgetManager.getInstance(this)

        setupNavigation()
        setupHome()
        setupWidgets()
        setupNotifications()
        setupHours()
        setupFollow()

        // Rotating, or coming back after the system closed us, returns to the same pane.
        showPane(savedInstanceState?.getInt(KEY_PANE) ?: R.id.nav_home)
        loadHomeContent()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_PANE, currentPaneId)
    }

    // --- Navigation drawer ----------------------------------------------------

    private fun setupNavigation() {
        drawerLayout = findViewById(R.id.drawer_layout)
        toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)

        contentHome = findViewById(R.id.content_home)
        contentWidgets = findViewById(R.id.content_widgets)
        contentSettings = findViewById(R.id.content_settings)
        contentIcons = findViewById(R.id.content_icons)
        contentSaints = findViewById(R.id.content_saints)
        contentNews = findViewById(R.id.content_news)
        contentNews.onRetry = { loadNews() }
        contentNews.onItemClick = { openArticle(it) }
        for (pane in listOf(contentIcons, contentSaints)) {
            pane.onItemClick = { CatalogDetailActivity.start(this, it.id, it.name) }
            pane.isFollowed = { FollowPreferences.isFollowed(this, it) }
            pane.onItemLongClick = { item, anchor -> showFavoriteMenu(item, anchor, pane) }
        }

        val toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar, R.string.nav_open, R.string.nav_close,
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        // Back closes the drawer, but only while it is showing; otherwise the
        // system handles back as usual.
        val closeDrawerOnBack = onBackPressedDispatcher.addCallback(this, enabled = false) {
            drawerLayout.closeDrawer(GravityCompat.START)
        }
        drawerLayout.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerSlide(drawerView: View, slideOffset: Float) {
                closeDrawerOnBack.isEnabled = slideOffset > 0f
            }
        })
        // A drawer restored open (e.g. after rotation) never reports a slide.
        drawerLayout.doOnLayout {
            closeDrawerOnBack.isEnabled = drawerLayout.isDrawerOpen(GravityCompat.START)
        }

        findViewById<NavigationView>(R.id.nav_view).setNavigationItemSelectedListener { item ->
            showPane(item.itemId)
            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }

        applyEdgeToEdgeInsets()
    }

    /**
     * targetSdk 36 forces edge-to-edge, so the toolbar would otherwise draw under
     * the status-bar icons. Pad the app bar by the top inset and the content by
     * the bottom inset; the NavigationView handles its own insets via
     * fitsSystemWindows.
     */
    private fun applyEdgeToEdgeInsets() {
        // The DrawerLayout no longer has fitsSystemWindows, so insets now actually
        // reach this listener. NavigationView only insets its menu items, not the
        // header, so we pad the header's top here too (added to its base padding).
        val navHeader = findViewById<NavigationView>(R.id.nav_view).getHeaderView(0)
        val navHeaderBaseTop = navHeader.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.appbar)) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.updatePadding(top = top)
            navHeader.updatePadding(top = navHeaderBaseTop + top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.content_frame)) { v, insets ->
            v.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }
    }

    /** Reveals the pane for [itemId] and updates the toolbar title + checked item. */
    private fun showPane(itemId: Int) {
        currentPaneId = itemId
        contentHome.visibility = if (itemId == R.id.nav_home) View.VISIBLE else View.GONE
        contentNews.visibility = if (itemId == R.id.nav_news) View.VISIBLE else View.GONE
        contentWidgets.visibility = if (itemId == R.id.nav_widgets) View.VISIBLE else View.GONE
        contentSettings.visibility = if (itemId == R.id.nav_settings) View.VISIBLE else View.GONE
        contentIcons.visibility = if (itemId == R.id.nav_icons) View.VISIBLE else View.GONE
        contentSaints.visibility = if (itemId == R.id.nav_saints) View.VISIBLE else View.GONE

        when (itemId) {
            R.id.nav_news -> loadNews()
            R.id.nav_icons -> loadCatalog(CatalogCategory.ICONS, contentIcons)
            R.id.nav_saints -> loadCatalog(CatalogCategory.SAINTS, contentSaints)
        }

        toolbar.setTitle(
            when (itemId) {
                R.id.nav_news -> R.string.nav_news
                R.id.nav_widgets -> R.string.nav_widgets
                R.id.nav_settings -> R.string.nav_settings
                R.id.nav_icons -> R.string.nav_icons
                R.id.nav_saints -> R.string.nav_saints
                else -> R.string.nav_home
            }
        )
        findViewById<NavigationView>(R.id.nav_view).setCheckedItem(itemId)
        // The date actions belong to Home only.
        invalidateOptionsMenu()
    }

    // --- News -----------------------------------------------------------------

    /**
     * Shows the news, checking for newer if the saved copy is old enough (the
     * repository decides). The saved headlines go up first, so a slow connection
     * never hides them, and they stay up if the check fails.
     */
    private fun loadNews() {
        if (newsJob?.isActive == true) return
        if (!contentNews.hasContent) contentNews.showLoading()
        val repository = NewsRepository.create(this)
        newsJob = lifecycleScope.launch {
            if (!contentNews.hasContent) {
                withContext(Dispatchers.IO) { repository.saved() }?.let { contentNews.submit(it) }
            }
            runCatching { withContext(Dispatchers.IO) { repository.load() } }
                .onSuccess { contentNews.submit(it) }
                .onFailure { if (!contentNews.hasContent) contentNews.showError() }
        }
    }

    private fun openArticle(item: NewsItem) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.news_no_browser, Toast.LENGTH_LONG).show()
        }
    }

    // --- Catalog panes (Icons / Saints) ---------------------------------------

    /**
     * Loads a catalog's alphabetical list the first time its pane is shown. The
     * list comes straight from the pre-seeded DB (off the main thread); the view
     * shows its own loading state until [submit] is called.
     */
    private fun loadCatalog(category: CatalogCategory, view: AlphabetScrollView) {
        if (!loadedCatalogs.add(category)) {
            view.refresh() // reflect any follow changes made since last shown
            return
        }
        view.showLoading()
        lifecycleScope.launch {
            runCatching { CatalogRepository.create(this@MainActivity).list(category) }
                .onSuccess { view.submit(it) }
                .onFailure {
                    loadedCatalogs.remove(category) // allow a retry on next reveal
                    view.showMessage(getString(R.string.catalog_error))
                }
        }
    }

    /**
     * Long-press affordance: a one-item popup to add/remove the item from
     * favorites. Toggling re-sorts the pane (favorites float to the top) and
     * re-arms the daily alert check.
     */
    private fun showFavoriteMenu(
        item: CatalogListItem,
        anchor: View,
        pane: AlphabetScrollView,
    ) {
        val wasFollowed = FollowPreferences.isFollowed(this, item.id)
        val popup = androidx.appcompat.widget.PopupMenu(this, anchor)
        popup.menu.add(
            0, 1, 0,
            if (wasFollowed) R.string.catalog_remove_favorite else R.string.catalog_add_favorite,
        )
        popup.setOnMenuItemClickListener {
            FollowPreferences.setFollowed(this, item.id, !wasFollowed)
            FollowAlertScheduler.reschedule(this)
            pane.refresh()
            Toast.makeText(
                this,
                if (wasFollowed) R.string.catalog_unfollowed_toast else R.string.catalog_followed_toast,
                Toast.LENGTH_SHORT,
            ).show()
            true
        }
        popup.show()
    }

    // --- Home date actions in the toolbar -------------------------------------

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean {
        menuInflater.inflate(R.menu.home_menu, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: android.view.Menu): Boolean {
        val onHome = currentPaneId == R.id.nav_home
        menu.findItem(R.id.action_pick_date)?.isVisible = onHome
        // "Today" only makes sense on Home and when not already showing today.
        menu.findItem(R.id.action_today)?.isVisible = onHome && !isToday(selectedDate)
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean =
        when (item.itemId) {
            R.id.action_pick_date -> { pickDate(); true }
            R.id.action_today -> { goToToday(); true }
            else -> super.onOptionsItemSelected(item)
        }

    // --- Home: today's calendar content ---------------------------------------

    private fun setupHome() {
        homeProgress = findViewById(R.id.home_progress)
        homeError = findViewById(R.id.home_error)
        homeScroll = findViewById(R.id.home_scroll)
        homeTitle = findViewById(R.id.home_title)
        homeSections = findViewById(R.id.home_sections)

        findViewById<MaterialButton>(R.id.home_retry_button).setOnClickListener { loadHomeContent() }
        attachDaySwipe(findViewById(R.id.home_scroll))
    }

    /** Steps the shown day on a horizontal fling: swipe left → next, right → prev. */
    private fun attachDaySwipe(target: View) {
        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(
                e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float,
            ): Boolean {
                if (e1 == null) return false
                val dx = e2.x - e1.x
                val dy = e2.y - e1.y
                if (kotlin.math.abs(dx) < SWIPE_MIN_DISTANCE ||
                    kotlin.math.abs(dx) <= kotlin.math.abs(dy) ||
                    kotlin.math.abs(velocityX) < SWIPE_MIN_VELOCITY
                ) {
                    return false
                }
                shiftDay(if (dx < 0) 1 else -1)
                return true
            }
        })
        target.setOnTouchListener { _, event -> detector.onTouchEvent(event) }
    }

    /** Moves the shown date by [days] (e.g. -1 / +1) and reloads. */
    private fun shiftDay(days: Int) {
        selectedDate.add(Calendar.DAY_OF_MONTH, days)
        invalidateOptionsMenu()
        loadHomeContent()
    }

    private fun goToToday() {
        if (isToday(selectedDate)) return
        selectedDate.timeInMillis = System.currentTimeMillis()
        invalidateOptionsMenu()
        loadHomeContent()
    }

    /** Opens a calendar picker initialized to the currently shown date. */
    private fun pickDate() {
        // MaterialDatePicker works in UTC millis, so translate to/from the local
        // date rather than passing the local timestamp directly.
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.home_pick_date)
            .setSelection(localDateToUtcMillis(selectedDate))
            .build()
        picker.addOnPositiveButtonClickListener { utcMillis ->
            utcMillisToLocalDate(utcMillis, selectedDate)
            invalidateOptionsMenu()
            loadHomeContent()
        }
        picker.show(supportFragmentManager, "home_date_picker")
    }

    private fun loadHomeContent() {
        showHomeState(HomeState.LOADING)
        // Snapshot the date fields so a tap mid-load doesn't change what we render.
        val year = selectedDate.get(Calendar.YEAR)
        // Calendar.MONTH is zero-based; the repository/API expect 1-12.
        val month = selectedDate.get(Calendar.MONTH) + 1
        val day = selectedDate.get(Calendar.DAY_OF_MONTH)
        lifecycleScope.launch {
            // ponytail: Home is Gregorian; add a calendar switch here if asked for.
            val config = WidgetConfig()
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val data = OrthoRepository.create(this@MainActivity)
                        .load(config.useJulian, year, month, day)
                    WidgetTextFormatter.format(data, config)
                }
            }
            result.onSuccess { content ->
                renderHome(content)
                showHomeState(HomeState.CONTENT)
            }.onFailure {
                showHomeState(HomeState.ERROR)
            }
        }
    }

    private fun renderHome(content: WidgetContent) {
        homeTitle.text = content.title
        homeSections.removeAllViews()
        if (content.isEmpty) {
            homeSections.addView(TextView(this).apply {
                text = getString(R.string.home_empty)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            })
            return
        }
        content.sections.forEach { section ->
            val card = layoutInflater.inflate(R.layout.item_day_section, homeSections, false)
            val icon = card.findViewById<ImageView>(R.id.section_icon)
            val iconRes = sectionIcon(section.type)
            if (iconRes != null) {
                icon.setImageResource(iconRes)
                icon.visibility = View.VISIBLE
            } else {
                icon.visibility = View.GONE
            }
            card.findViewById<TextView>(R.id.section_header).text = section.header
            card.findViewById<TextView>(R.id.section_body).text = section.body
            homeSections.addView(card)
        }
    }

    private fun sectionIcon(type: SectionType): Int? = when (type) {
        SectionType.FASTING -> R.drawable.ic_section_fasting
        SectionType.FEASTS -> R.drawable.ic_section_feasts
        SectionType.SAINTS -> R.drawable.ic_section_saints
        SectionType.READINGS -> R.drawable.ic_section_readings
    }

    private enum class HomeState { LOADING, ERROR, CONTENT }

    private fun showHomeState(state: HomeState) {
        homeProgress.visibility = if (state == HomeState.LOADING) View.VISIBLE else View.GONE
        homeError.visibility = if (state == HomeState.ERROR) View.VISIBLE else View.GONE
        homeScroll.visibility = if (state == HomeState.CONTENT) View.VISIBLE else View.GONE
    }

    // --- Widgets pane ---------------------------------------------------------

    private fun setupWidgets() {
        existingHeader = findViewById(R.id.existing_widgets_header)
        existingContainer = findViewById(R.id.existing_widgets_container)

        val addButton = findViewById<MaterialButton>(R.id.add_widget_button)
        val hint = findViewById<TextView>(R.id.add_widget_hint)

        if (manager.isRequestPinAppWidgetSupported) {
            addButton.setOnClickListener {
                val provider = ComponentName(this, OrthoGlanceWidgetReceiver::class.java)
                manager.requestPinAppWidget(provider, null, null)
            }
        } else {
            // Some launchers don't support programmatic pinning.
            addButton.isEnabled = false
            hint.setText(R.string.main_pin_unsupported)
        }
    }

    private fun populateExistingWidgets() {
        existingContainer.removeAllViews()

        val ids = manager.getAppWidgetIds(
            ComponentName(this, OrthoGlanceWidgetReceiver::class.java)
        )
        val hasWidgets = ids.isNotEmpty()
        existingHeader.visibility = if (hasWidgets) View.VISIBLE else View.GONE

        ids.sorted().forEachIndexed { index, id ->
            val config = WidgetPreferences.load(this, id)
            val button = MaterialButton(
                this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle,
            ).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
                text = getString(R.string.main_edit_widget, index + 1, summary(config))
                setOnClickListener { editWidget(id) }
            }
            existingContainer.addView(button)
        }
    }

    private fun summary(config: WidgetConfig): String {
        val calendar = getString(
            if (config.useJulian) R.string.config_calendar_julian
            else R.string.config_calendar_gregorian
        )
        val theme = getString(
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
        val intent = Intent(this, OrthoWidgetConfigureActivity::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
        startActivity(intent)
    }

    // --- Settings: daily notification -----------------------------------------

    private fun setupNotifications() {
        notifSwitch = findViewById(R.id.switch_notifications)
        notifTimeButton = findViewById(R.id.notif_time_button)

        notifSwitch.isChecked = NotificationPreferences.isEnabled(this)
        updateNotificationUi()

        notifSwitch.setOnCheckedChangeListener { _, checked ->
            if (checked) enableNotifications() else disableNotifications()
        }
        notifTimeButton.setOnClickListener { pickNotificationTime() }
    }

    private fun enableNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        finalizeEnableNotifications()
    }

    private fun finalizeEnableNotifications() {
        NotificationPreferences.setEnabled(this, true)
        NotificationScheduler.reschedule(this)
        if (!notifSwitch.isChecked) notifSwitch.isChecked = true
        updateNotificationUi()
    }

    private fun disableNotifications() {
        NotificationPreferences.setEnabled(this, false)
        NotificationScheduler.cancel(this)
        updateNotificationUi()
    }

    private fun pickNotificationTime() {
        TimePickerDialog(
            this,
            { _, hour, minute ->
                NotificationPreferences.setTime(this, hour, minute)
                NotificationScheduler.reschedule(this)
                updateNotificationUi()
            },
            NotificationPreferences.hour(this),
            NotificationPreferences.minute(this),
            false,
        ).show()
    }

    private fun updateNotificationUi() {
        val enabled = NotificationPreferences.isEnabled(this)
        notifTimeButton.isEnabled = enabled

        notifTimeButton.text = getString(
            R.string.main_notif_time,
            formatTime(NotificationPreferences.hour(this), NotificationPreferences.minute(this)),
        )
    }

    // --- Settings: prayer hours -----------------------------------------------

    private fun setupHours() {
        hoursContainer = findViewById(R.id.hours_container)
        hoursNotifySwitch = findViewById(R.id.switch_hours_notify)

        buildHourRows()

        hoursNotifySwitch.isChecked = HoursPreferences.isNotifyEnabled(this)
        hoursNotifySwitch.setOnCheckedChangeListener { _, checked ->
            if (checked) enableHoursNotifications() else disableHoursNotifications()
        }
    }

    private fun enableHoursNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            hoursNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        finalizeEnableHoursNotifications()
    }

    private fun finalizeEnableHoursNotifications() {
        HoursPreferences.setNotifyEnabled(this, true)
        HoursNotificationScheduler.reschedule(this)
        if (!hoursNotifySwitch.isChecked) hoursNotifySwitch.isChecked = true
    }

    private fun disableHoursNotifications() {
        HoursPreferences.setNotifyEnabled(this, false)
        HoursNotificationScheduler.cancel(this)
    }

    // --- Followed saints & icons: global alert toggle -------------------------

    private fun setupFollow() {
        followNotifySwitch = findViewById(R.id.switch_follow_notify)
        followNotifySwitch.isChecked = FollowPreferences.alertsEnabled(this)
        followNotifySwitch.setOnCheckedChangeListener { _, checked ->
            if (checked) enableFollowAlerts() else disableFollowAlerts()
        }
    }

    private fun enableFollowAlerts() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            followNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        finalizeEnableFollowAlerts()
    }

    private fun finalizeEnableFollowAlerts() {
        FollowPreferences.setAlertsEnabled(this, true)
        FollowAlertScheduler.reschedule(this)
        if (!followNotifySwitch.isChecked) followNotifySwitch.isChecked = true
    }

    private fun disableFollowAlerts() {
        FollowPreferences.setAlertsEnabled(this, false)
        FollowAlertScheduler.cancel(this)
    }

    private fun buildHourRows() {
        hoursContainer.removeAllViews()
        Hour.entries.forEach { hour -> hoursContainer.addView(hourRow(hour)) }
    }

    /** A row: "<Hour name> — <provider text>" on the left, a time button on the right. */
    private fun hourRow(hour: Hour): View {
        val row = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val label = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f,
            )
            text = getString(hourLabelRes(hour)) + " — " + HourText.provider.textFor(hour)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
        }

        val timeButton = MaterialButton(
            this, null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle,
        ).apply {
            text = formatTime(HoursPreferences.hour(this@MainActivity, hour),
                HoursPreferences.minute(this@MainActivity, hour))
            setOnClickListener { pickHourTime(hour, this) }
        }

        row.addView(label)
        row.addView(timeButton)
        return row
    }

    private fun pickHourTime(hour: Hour, button: MaterialButton) {
        TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                HoursPreferences.setTime(this, hour, hourOfDay, minute)
                button.text = formatTime(hourOfDay, minute)
                // Apply the new time immediately if reminders are on.
                if (HoursPreferences.isNotifyEnabled(this)) {
                    HoursNotificationScheduler.scheduleOne(this, hour)
                }
            },
            HoursPreferences.hour(this, hour),
            HoursPreferences.minute(this, hour),
            false,
        ).show()
    }

    private fun hourLabelRes(hour: Hour): Int = when (hour) {
        Hour.FIRST -> R.string.hour_first
        Hour.THIRD -> R.string.hour_third
        Hour.SIXTH -> R.string.hour_sixth
        Hour.NINTH -> R.string.hour_ninth
    }

    private fun isToday(date: Calendar): Boolean {
        val now = Calendar.getInstance()
        return date.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            date.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    }

    /** Local Y/M/D → the UTC midnight millis the date picker expects. */
    private fun localDateToUtcMillis(date: Calendar): Long =
        Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis

    /** Applies the picker's UTC-millis selection back onto a local [target] date. */
    private fun utcMillisToLocalDate(utcMillis: Long, target: Calendar) {
        val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        target.set(
            utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH),
        )
    }

    private fun formatTime(hourOfDay: Int, minute: Int): String {
        val time = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, minute)
        }.time
        return DateFormat.getTimeInstance(DateFormat.SHORT).format(time)
    }

    override fun onResume() {
        super.onResume()
        // Rebuild the edit list each time so it reflects newly added/removed widgets.
        populateExistingWidgets()
        if (currentPaneId == R.id.nav_news) loadNews()
        // A follow toggled on the detail screen should show on return.
        if (currentPaneId == R.id.nav_icons) contentIcons.refresh()
        if (currentPaneId == R.id.nav_saints) contentSaints.refresh()
    }

    private companion object {
        const val KEY_PANE = "pane"
        /** Minimum horizontal travel (px) before a fling counts as a day swipe. */
        const val SWIPE_MIN_DISTANCE = 120f
        /** Minimum horizontal fling speed (px/s) to step the day. */
        const val SWIPE_MIN_VELOCITY = 200f
    }
}
