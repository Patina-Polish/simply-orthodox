package app.patinaandpolish.simplyorthodox

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.navigation.NavigationView
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogCategory
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogRepository
import app.patinaandpolish.simplyorthodox.ui.catalog.AlphabetScrollView
import app.patinaandpolish.simplyorthodox.ui.catalog.CatalogDetailActivity
import app.patinaandpolish.simplyorthodox.ui.catalog.CatalogPane
import app.patinaandpolish.simplyorthodox.ui.dateHeading
import app.patinaandpolish.simplyorthodox.ui.fastText
import app.patinaandpolish.simplyorthodox.ui.home.HomeView
import app.patinaandpolish.simplyorthodox.ui.hours.HoursActivity
import app.patinaandpolish.simplyorthodox.ui.home.HomeViewModel
import app.patinaandpolish.simplyorthodox.ui.month.MonthActivity
import app.patinaandpolish.simplyorthodox.ui.news.NewsPane
import app.patinaandpolish.simplyorthodox.ui.news.NewsView
import app.patinaandpolish.simplyorthodox.ui.reading.ReadingActivity
import app.patinaandpolish.simplyorthodox.ui.settings.SettingsPane
import app.patinaandpolish.simplyorthodox.ui.widgets.WidgetsPane
import app.patinaandpolish.simplyorthodox.data.OrthoRepository
import app.patinaandpolish.simplyorthodox.data.asText
import app.patinaandpolish.simplyorthodox.data.coming
import app.patinaandpolish.simplyorthodox.notify.FollowMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Entry point for the app. A navigation drawer (hamburger) switches between
 * six panes:
 *  - **Home** — a day's Orthodox calendar content ([HomeView], [HomeViewModel]).
 *  - **News** — headlines from Orthodox outlets ([NewsPane]).
 *  - **Widgets** — pin a widget and edit existing ones ([WidgetsPane]).
 *  - **Icons** and **Saints** — browsable catalogs ([CatalogPane]).
 *  - **Settings** — the calendar and the reminders ([SettingsPane]).
 *
 * The panes look after themselves; this only shows one at a time and runs the toolbar.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var toolbar: MaterialToolbar

    private lateinit var contentHome: HomeView
    private lateinit var contentIcons: AlphabetScrollView
    private lateinit var contentSaints: AlphabetScrollView
    private lateinit var news: NewsPane

    /** A pane of the drawer. [onShow] runs whenever it comes into view, also on returning to the app. */
    private class Pane(val view: View, val onShow: () -> Unit = {})

    /** By drawer item. */
    private lateinit var panes: Map<Int, Pane>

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

    /** The month view, which answers with the day that was tapped. */
    private val chooseDay = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        MonthActivity.chosenDate(it.data)?.let(home::show)
    }

    /** Which pane is visible; drives whether the Home date actions show. */
    private var currentPaneId: Int = R.id.nav_home

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        setupPanes(savedInstanceState)
        setupNavigation()
        setupHome()

        // Rotating, or coming back after the system closed us, returns to the same pane.
        showPane(savedInstanceState?.getInt(KEY_PANE)?.takeIf(panes::containsKey) ?: R.id.nav_home)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_PANE, currentPaneId)
        news.save(outState)
    }

    /** A new pane needs a view in `activity_main`, an item in `drawer_menu`, and an entry here. */
    private fun setupPanes(state: Bundle?) {
        contentHome = findViewById(R.id.content_home)
        contentIcons = findViewById(R.id.content_icons)
        contentSaints = findViewById(R.id.content_saints)
        val contentNews = findViewById<NewsView>(R.id.content_news)
        news = NewsPane(this, contentNews, state)
        WidgetsPane(this)
        SettingsPane(this, onCalendarChange = { home.retry() }) // the same date, on the other calendar
        panes = mapOf(
            R.id.nav_home to Pane(contentHome, ::showComing),
            R.id.nav_news to Pane(contentNews, news::load),
            R.id.nav_widgets to Pane(findViewById(R.id.content_widgets)),
            R.id.nav_icons to Pane(contentIcons, CatalogPane(this, contentIcons, CatalogCategory.ICONS)::show),
            R.id.nav_saints to Pane(contentSaints, CatalogPane(this, contentSaints, CatalogCategory.SAINTS)::show),
            R.id.nav_settings to Pane(findViewById(R.id.content_settings)),
        )
    }

    // --- Navigation drawer ----------------------------------------------------

    private fun setupNavigation() {
        drawerLayout = findViewById(R.id.drawer_layout)
        toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)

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
            // The Hours are a page of their own, so the pane behind stays selected.
            val isPane = item.itemId != R.id.nav_hours
            if (isPane) showPane(item.itemId) else startActivity(HoursActivity.intent(this))
            drawerLayout.closeDrawer(GravityCompat.START)
            isPane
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
        val covered = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.appbar)) { v, insets ->
            val bars = insets.getInsets(covered)
            v.updatePadding(left = bars.left, top = bars.top, right = bars.right)
            navHeader.updatePadding(top = navHeaderBaseTop + bars.top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.content_frame)) { v, insets ->
            val bars = insets.getInsets(covered or WindowInsetsCompat.Type.ime())
            v.updatePadding(left = bars.left, right = bars.right, bottom = bars.bottom)
            insets
        }
    }

    /** Reveals the pane for [itemId] and updates the toolbar title + checked item. */
    private fun showPane(itemId: Int) {
        toolbar.collapseActionView() // ends a search in the pane being left
        currentPaneId = itemId
        for ((id, pane) in panes) pane.view.isVisible = id == itemId
        panes.getValue(itemId).onShow()

        val navView = findViewById<NavigationView>(R.id.nav_view)
        toolbar.title = navView.menu.findItem(itemId).title
        navView.setCheckedItem(itemId)
        // Each action belongs to certain panes.
        invalidateOptionsMenu()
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
        menu.findItem(R.id.action_month)?.isVisible = onHome
        menu.findItem(R.id.action_share)?.isVisible = onHome && home.state.value.day != null
        menu.findItem(R.id.action_search)?.isVisible = catalogPane() != null
        // "Today" only makes sense on Home and when not already showing today.
        menu.findItem(R.id.action_today)?.isVisible = onHome && home.state.value.date != LocalDate.now()
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean =
        when (item.itemId) {
            R.id.action_month -> { chooseDay.launch(MonthActivity.intent(this, home.state.value.date)); true }
            R.id.action_share -> { shareDay(); true }
            R.id.action_today -> { home.show(LocalDate.now()); true }
            else -> super.onOptionsItemSelected(item)
        }

    // --- Home -----------------------------------------------------------------

    private fun setupHome() {
        contentHome.onRetry = home::retry
        contentHome.onStep = home::step
        contentHome.onItemClick = { CatalogDetailActivity.start(this, it.id, it.name) }
        contentHome.onReadingClick = { startActivity(ReadingActivity.intent(this, home.state.value.date, it)) }
        lifecycleScope.launch {
            home.state.collect {
                contentHome.show(it, repository.useJulian)
                showComing()
                // "Today" depends on the date. Elsewhere this would close an open search.
                if (currentPaneId == R.id.nav_home) invalidateOptionsMenu()
            }
        }
    }

    /** Only for today, which may have changed since the app was last open. */
    private fun showComing() {
        val today = LocalDate.now()
        contentHome.showComing(if (home.state.value.date == today) coming(today, repository.useJulian) else null)
    }

    private fun shareDay() {
        val (date, day) = home.state.value
        val text = day?.asText(
            heading = dateHeading(date, repository.useJulian),
            sectionTitle = { getString(it.title) },
            fastText = { fastText(it) },
        ) ?: return
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, null))
    }

    override fun onResume() {
        super.onResume()
        panes.getValue(currentPaneId).onShow()
    }

    private companion object {
        const val KEY_PANE = "pane"
    }
}
