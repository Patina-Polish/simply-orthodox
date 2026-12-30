package app.patinaandpolish.simplyorthodox.ui.catalog

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.view.MenuItem
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import coil.load
import com.google.android.material.appbar.MaterialToolbar
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.FollowPreferences
import app.patinaandpolish.simplyorthodox.data.OrthoRepository
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogCategory
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogItemDetail
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogRepository
import app.patinaandpolish.simplyorthodox.data.catalog.IMAGE_BASE_URL
import app.patinaandpolish.simplyorthodox.data.nextGregorianDate
import kotlinx.coroutines.launch
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Shows one icon or saint from the shipped catalog, with links to the saints or
 * icons it goes with. Everything but the images works offline; until an image
 * arrives (or if it can't) the praying figure stands in.
 */
class CatalogDetailActivity : AppCompatActivity() {

    private lateinit var itemId: String
    private var followMenuItem: MenuItem? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_catalog_detail)

        itemId = intent.getStringExtra(EXTRA_ID).orEmpty()

        val toolbar = findViewById<MaterialToolbar>(R.id.detail_toolbar)
        toolbar.title = intent.getStringExtra(EXTRA_NAME).orEmpty()
        toolbar.setNavigationOnClickListener { finish() }
        toolbar.inflateMenu(R.menu.catalog_detail_menu)
        toolbar.setOnMenuItemClickListener(::onMenuItem)
        followMenuItem = toolbar.menu.findItem(R.id.action_follow)
        applyEdgeToEdgeInsets()

        lifecycleScope.launch {
            val detail = CatalogRepository.create(this@CatalogDetailActivity).detail(itemId)
            if (detail == null) finish() else render(detail)
        }
    }

    override fun onResume() {
        super.onResume()
        // A linked entry can lead back here, where the star may have changed.
        renderFollowState()
    }

    private fun onMenuItem(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_follow -> { toggleFollow(); true }
        else -> false
    }

    private fun toggleFollow() {
        val nowFollowed = !FollowPreferences.isFollowed(this, itemId)
        FollowPreferences.setFollowed(this, itemId, nowFollowed)
        renderFollowState()
        Toast.makeText(
            this,
            if (nowFollowed) R.string.catalog_followed_toast else R.string.catalog_unfollowed_toast,
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun renderFollowState() {
        val followed = FollowPreferences.isFollowed(this, itemId)
        followMenuItem?.apply {
            setIcon(if (followed) R.drawable.ic_star else R.drawable.ic_star_outline)
            setTitle(if (followed) R.string.catalog_unfollow else R.string.catalog_follow)
        }
    }

    private fun render(detail: CatalogItemDetail) {
        val entry = detail.entry
        findViewById<ImageView>(R.id.detail_image).apply {
            isVisible = detail.image != null
            contentDescription = getString(R.string.catalog_image_desc, entry.name)
            showCatalogImage(detail.image)
        }
        showText(R.id.detail_feasts, formatFeastDays(entry.feastDays))
        showText(R.id.detail_body, entry.body)
        showText(R.id.detail_credit, detail.credit)

        findViewById<TextView>(R.id.detail_linked_heading).apply {
            isVisible = detail.linked.isNotEmpty()
            setText(
                if (entry.category == CatalogCategory.ICONS.storageValue) R.string.catalog_linked_saints
                else R.string.catalog_linked_icons
            )
        }
        val list = findViewById<ViewGroup>(R.id.detail_linked)
        detail.linked.forEach { addLinked(list, it) }
    }

    private fun showText(viewId: Int, value: String) {
        findViewById<TextView>(viewId).apply {
            text = value
            isVisible = value.isNotBlank()
        }
    }

    private fun addLinked(list: ViewGroup, item: CatalogListItem) {
        val row = layoutInflater.inflate(R.layout.item_catalog_linked, list, false)
        row.findViewById<TextView>(R.id.linked_name).text = item.name
        row.findViewById<ImageView>(R.id.linked_image).apply {
            isVisible = item.image != null
            showCatalogImage(item.image)
        }
        row.setOnClickListener { start(this, item.id, item.name) }
        list.addView(row)
    }

    private fun ImageView.showCatalogImage(name: String?) {
        if (name == null) return
        load(IMAGE_BASE_URL + name) {
            placeholder(R.drawable.ic_orans_praying)
            error(R.drawable.ic_orans_praying)
        }
    }

    /**
     * "01-27,09-13" as "January 27 · September 13", in the phone's language. On the Julian
     * calendar each also says which Gregorian day that is, one to a line.
     */
    private fun formatFeastDays(days: String): String {
        val locale = Locale.getDefault()
        val format = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMMd"), locale)
        val feasts = days.split(',').filter { it.isNotBlank() }.map { MonthDay.parse("--$it") }
        if (!OrthoRepository.create(this).useJulian) return feasts.joinToString(" · ") { it.format(format) }
        return feasts.joinToString("\n") {
            getString(R.string.catalog_feast_day_julian, it.format(format), it.nextGregorianDate().format(format))
        }
    }

    /** targetSdk 36 forces edge-to-edge; pad the app bar (top) and content (bottom). */
    private fun applyEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.detail_appbar)) { v, insets ->
            v.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.detail_scroll)) { v, insets ->
            v.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }
    }

    companion object {
        private const val EXTRA_ID = "extra_id"
        private const val EXTRA_NAME = "extra_name"

        fun intent(context: Context, id: String, name: String): Intent =
            Intent(context, CatalogDetailActivity::class.java)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_NAME, name)

        fun start(context: Context, id: String, name: String) =
            context.startActivity(intent(context, id, name))
    }
}
