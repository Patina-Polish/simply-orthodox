package app.patinaandpolish.simplyorthodox

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.drawerlayout.widget.DrawerLayout
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.navigation.NavigationView
import app.patinaandpolish.simplyorthodox.data.FollowPreferences
import app.patinaandpolish.simplyorthodox.data.Hour
import app.patinaandpolish.simplyorthodox.data.HourText
import app.patinaandpolish.simplyorthodox.data.NewsFilter
import app.patinaandpolish.simplyorthodox.data.NewsItem
import app.patinaandpolish.simplyorthodox.data.NewsPeriod
import app.patinaandpolish.simplyorthodox.data.NewsRepository
import app.patinaandpolish.simplyorthodox.data.NewsSort
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogCategory
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogRepository
import app.patinaandpolish.simplyorthodox.ui.catalog.AlphabetScrollView
import app.patinaandpolish.simplyorthodox.ui.catalog.CatalogDetailActivity
import app.patinaandpolish.simplyorthodox.ui.home.HomeView
import app.patinaandpolish.simplyorthodox.ui.home.HomeViewModel
import app.patinaandpolish.simplyorthodox.ui.news.NewsView
import app.patinaandpolish.simplyorthodox.data.OrthoRepository
import app.patinaandpolish.simplyorthodox.data.WidgetConfig
import app.patinaandpolish.simplyorthodox.data.WidgetPreferences
import app.patinaandpolish.simplyorthodox.data.WidgetTheme
import app.patinaandpolish.simplyorthodox.notify.FollowMatcher
import app.patinaandpolish.simplyorthodox.notify.ReminderJob
import app.patinaandpolish.simplyorthodox.notify.ReminderKind
import app.patinaandpolish.simplyorthodox.notify.Reminders
import app.patinaandpolish.simplyorthodox.widget.OrthoGlanceWidget
import app.patinaandpolish.simplyorthodox.widget.OrthoGlanceWidgetReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.util.Calendar

/**
 * Entry point for the app. A navigation drawer (hamburger) switches between
 * six panes:
 *  - **Home** — today's Orthodox calendar content, shown by [HomeView]
 *    from [HomeViewModel].
 *  - **News** — headlines from Orthodox outlets ([NewsRepository]).
 *  - **Widgets** — pin a widget and edit existing ones.
 *  - **Icons** and **Saints** — browsable catalogs ([CatalogRepository]).
 *  - **Settings** — the calendar and the reminders.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var manager: AppWidgetManager
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var toolbar: MaterialToolbar

    private lateinit var contentHome: HomeView
    private lateinit var contentWidgets: View
    private lateinit var contentSettings: View
    private lateinit var contentIcons: AlphabetScrollView
    private lateinit var contentSaints: AlphabetScrollView
    private lateinit var contentNews: NewsView
    private var newsJob: Job? = null
    private val newsRepository by lazy { NewsRepository.create(this) }

    /** Catalog panes load lazily on first reveal; tracks which have loaded. */
    private val loadedCatalogs = mutableSetOf<CatalogCategory>()

    private lateinit var existingHeader: TextView
    private lateinit var existingContainer: LinearLayout

    private val repository by lazy { OrthoRepository.create(this) }

    private val home by lazy {
        // The model outlives this activity, so it mustn't hold on to it.
        val repository = repository
        val catalog = CatalogRepository.create(this)
        val factory = viewModelFactory { initializer {
            HomeViewModel(
                load = { repository.load(it) },
                links = { day ->
                    withContext(Dispatchers.Default) {
                        FollowMatcher.byCommemoration(catalog.list(CatalogCategory.SAINTS), day)
                    }
                },
            )
        } }
        ViewModelProvider(this, factory)[HomeViewModel::class.java]
    }

    /** Which pane is visible; drives whether the Home date actions show. */
    private var currentPaneId: Int = R.id.nav_home

    private val reminders by lazy { Reminders.create(this) }

    /** One per kind, so the answer reaches the right switch even after a rotation. */
    private val notificationPermission = ReminderKind.entries.associateWith { kind ->
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            reminderSwitch(kind).isChecked = granted
            if (granted) {
                reminders.setOn(kind, true)
                showExactAlarmsCard()
            } else {
                Toast.makeText(this, R.string.main_notif_denied, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        manager = AppWidgetManager.getInstance(this)

        setupNavigation()
        setupHome()
        setupWidgets()
        setupCalendar()
        setupReminders()
        setupNewsFilter(savedInstanceState)

        // Rotating, or coming back after the system closed us, returns to the same pane.
        showPane(savedInstanceState?.getInt(KEY_PANE) ?: R.id.nav_home)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_PANE, currentPaneId)
        outState.putString(KEY_NEWS_SORT, contentNews.filter.sort.name)
        outState.putString(KEY_NEWS_PERIOD, contentNews.filter.period.name)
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

        val navView = findViewById<NavigationView>(R.id.nav_view)
        navView.itemIconTintList = null // each menu item has its own iconTint
        navView.setNavigationItemSelectedListener { item ->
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
            val covered = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            v.updatePadding(bottom = insets.getInsets(covered).bottom)
            insets
        }
    }

    /** Reveals the pane for [itemId] and updates the toolbar title + checked item. */
    private fun showPane(itemId: Int) {
        toolbar.collapseActionView() // ends a search in the pane being left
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
        // Each action belongs to certain panes.
        invalidateOptionsMenu()
    }

    // --- News -----------------------------------------------------------------

    /** Picked outlets and topics are remembered for good; sort and time only last through a rotation. */
    private fun setupNewsFilter(state: Bundle?) {
        contentNews.filter = NewsFilter(
            sources = newsRepository.selectedSources,
            topics = newsRepository.selectedTopics,
            sort = NewsSort.entries.find { it.name == state?.getString(KEY_NEWS_SORT) } ?: NewsSort.NEWEST,
            period = NewsPeriod.entries.find { it.name == state?.getString(KEY_NEWS_PERIOD) } ?: NewsPeriod.ANY,
        )
        contentNews.onFilterChange = {
            newsRepository.selectedSources = it.sources
            newsRepository.selectedTopics = it.topics
        }
    }

    /**
     * Shows the news, checking for newer if the saved copy is old enough (the
     * repository decides). The saved headlines go up first, so a slow connection
     * never hides them, and they stay up if the check fails.
     */
    private fun loadNews() {
        if (newsJob?.isActive == true) return
        if (!contentNews.hasContent) contentNews.showLoading()
        newsJob = lifecycleScope.launch {
            if (!contentNews.hasContent) {
                withContext(Dispatchers.IO) { newsRepository.saved() }?.let { contentNews.submit(it) }
            }
            runCatching { withContext(Dispatchers.IO) { newsRepository.load() } }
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
     * favorites. Toggling re-sorts the pane (favorites float to the top).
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

    // --- Toolbar actions: Home dates, catalog search ---------------------------

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean {
        menuInflater.inflate(R.menu.home_menu, menu)
        setupSearch(menu.findItem(R.id.action_search))
        return true
    }

    private fun catalogPane(): AlphabetScrollView? = when (currentPaneId) {
        R.id.nav_icons -> contentIcons
        R.id.nav_saints -> contentSaints
        else -> null
    }

    private fun setupSearch(item: android.view.MenuItem) {
        val field = item.actionView as SearchView
        field.queryHint = getString(R.string.catalog_search)
        field.maxWidth = Int.MAX_VALUE
        val onType = object : SearchView.OnQueryTextListener {
            override fun onQueryTextChange(text: String): Boolean {
                catalogPane()?.search(text)
                return true
            }

            override fun onQueryTextSubmit(text: String): Boolean {
                field.clearFocus() // results are already showing; just close the keyboard
                return true
            }
        }
        item.setOnActionExpandListener(object : android.view.MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: android.view.MenuItem): Boolean {
                field.setOnQueryTextListener(onType)
                catalogPane()?.search("")
                return true
            }

            override fun onMenuItemActionCollapse(item: android.view.MenuItem): Boolean {
                field.setOnQueryTextListener(null) // collapsing clears the text, which isn't a search
                catalogPane()?.search(null)
                return true
            }
        })
    }

    override fun onPrepareOptionsMenu(menu: android.view.Menu): Boolean {
        val onHome = currentPaneId == R.id.nav_home
        menu.findItem(R.id.action_pick_date)?.isVisible = onHome
        menu.findItem(R.id.action_search)?.isVisible = catalogPane() != null
        // "Today" only makes sense on Home and when not already showing today.
        menu.findItem(R.id.action_today)?.isVisible = onHome && home.state.value.date != LocalDate.now()
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean =
        when (item.itemId) {
            R.id.action_pick_date -> { pickDate(); true }
            R.id.action_today -> { home.show(LocalDate.now()); true }
            else -> super.onOptionsItemSelected(item)
        }

    // --- Home -----------------------------------------------------------------

    private fun setupHome() {
        contentHome.onRetry = home::retry
        contentHome.onStep = home::step
        contentHome.onItemClick = { CatalogDetailActivity.start(this, it.id, it.name) }
        lifecycleScope.launch {
            home.state.collect {
                contentHome.show(it)
                // "Today" depends on the date. Elsewhere this would close an open search.
                if (currentPaneId == R.id.nav_home) invalidateOptionsMenu()
            }
        }
    }

    /** Opens a calendar picker at the date Home is showing. */
    private fun pickDate() {
        // The picker works in UTC midnights, which are whole epoch days.
        val dayMillis = Duration.ofDays(1).toMillis()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.home_pick_date)
            .setSelection(home.state.value.date.toEpochDay() * dayMillis)
            .build()
        picker.addOnPositiveButtonClickListener {
            home.show(LocalDate.ofEpochDay(Math.floorDiv(it, dayMillis)))
        }
        picker.show(supportFragmentManager, "home_date_picker")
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
                manager.requestPinAppWidget(provider, null, configureAddedWidget())
            }
        } else {
            // Some launchers don't support programmatic pinning.
            addButton.isEnabled = false
            hint.setText(R.string.main_pin_unsupported)
        }
    }

    /** Opens the settings of a widget the launcher just added; it fills in which one. */
    private fun configureAddedWidget() = PendingIntent.getActivity(
        this, 0,
        Intent(this, OrthoWidgetConfigureActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    )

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

    // --- Settings: calendar -----------------------------------------------------

    private fun setupCalendar() {
        val group = findViewById<RadioGroup>(R.id.app_calendar_group)
        group.check(if (repository.useJulian) R.id.app_radio_julian else R.id.app_radio_gregorian)
        group.setOnCheckedChangeListener { _, checkedId ->
            val useJulian = checkedId == R.id.app_radio_julian
            if (useJulian == repository.useJulian) return@setOnCheckedChangeListener
            repository.useJulian = useJulian
            home.retry() // the same date, on the other calendar
            WidgetPreferences.onAppCalendarChanged()
            lifecycleScope.launch { OrthoGlanceWidget().updateAll(applicationContext) }
        }
    }

    // --- Settings: reminders ----------------------------------------------------

    private fun reminderSwitch(kind: ReminderKind): MaterialSwitch = findViewById(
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
        findViewById<View>(R.id.exact_alarms_button).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", packageName, null))
            )
        }

        bindTimeButton(findViewById(R.id.notif_time_button), ReminderJob.DAILY) {
            getString(R.string.main_notif_time, it)
        }
        val hoursContainer = findViewById<LinearLayout>(R.id.hours_container)
        for (job in ReminderJob.entries) {
            if (job.hour != null) hoursContainer.addView(hourRow(job, job.hour))
        }
    }

    /** Runs on resume too, as this is allowed and taken back in Android's settings. */
    private fun showExactAlarmsCard() {
        val allowed = getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        findViewById<View>(R.id.exact_alarms_card).isVisible =
            !allowed && ReminderKind.entries.any(reminders::isOn)

        // Allowing it re-arms by broadcast. Taking it back only drops the alarms.
        val prefs = getPreferences(MODE_PRIVATE)
        if (prefs.getBoolean(KEY_EXACT_ALARMS, false) && !allowed) reminders.rearmAll()
        prefs.edit().putBoolean(KEY_EXACT_ALARMS, allowed).apply()
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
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
                this,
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

    /** A row: "<Hour name> — <provider text>" on the left, a time button on the right. */
    private fun hourRow(job: ReminderJob, hour: Hour): View {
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
        )
        bindTimeButton(timeButton, job)

        row.addView(label)
        row.addView(timeButton)
        return row
    }

    private fun hourLabelRes(hour: Hour): Int = when (hour) {
        Hour.FIRST -> R.string.hour_first
        Hour.THIRD -> R.string.hour_third
        Hour.SIXTH -> R.string.hour_sixth
        Hour.NINTH -> R.string.hour_ninth
    }

    private fun formatTime(time: LocalTime): String {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, time.hour)
            set(Calendar.MINUTE, time.minute)
        }
        return DateFormat.getTimeInstance(DateFormat.SHORT).format(calendar.time)
    }

    override fun onResume() {
        super.onResume()
        // Rebuild the edit list each time so it reflects newly added/removed widgets.
        populateExistingWidgets()
        showExactAlarmsCard()
        if (currentPaneId == R.id.nav_news) loadNews()
        // A follow toggled on the detail screen should show on return.
        if (currentPaneId == R.id.nav_icons) contentIcons.refresh()
        if (currentPaneId == R.id.nav_saints) contentSaints.refresh()
    }

    private companion object {
        const val KEY_PANE = "pane"
        const val KEY_EXACT_ALARMS = "exact_alarms"
        const val KEY_NEWS_SORT = "news_sort"
        const val KEY_NEWS_PERIOD = "news_period"
    }
}
