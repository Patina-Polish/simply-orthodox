package com.lilott8apps.simpleorthodoxy.ui.catalog

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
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
import com.google.android.material.button.MaterialButton
import com.lilott8apps.simpleorthodoxy.R
import com.lilott8apps.simpleorthodoxy.data.FollowPreferences
import com.lilott8apps.simpleorthodoxy.data.catalog.CatalogItemDetail
import com.lilott8apps.simpleorthodoxy.data.catalog.CatalogRepository
import com.lilott8apps.simpleorthodoxy.notify.FollowAlertScheduler
import kotlinx.coroutines.launch

/**
 * Shows a single catalog item (icon or saint). The view inflates immediately
 * and shows the meditative orans loading state; the content is fetched/cached
 * off the main thread by [CatalogRepository] and rendered when it arrives.
 */
class CatalogDetailActivity : AppCompatActivity() {

    private lateinit var loadingView: View
    private lateinit var loadingImage: ImageView
    private lateinit var scrollView: View
    private lateinit var errorView: View
    private lateinit var bodyText: TextView
    private lateinit var image: ImageView

    private lateinit var repository: CatalogRepository
    private lateinit var itemId: String
    private var followMenuItem: MenuItem? = null

    private val pulse = AlphaAnimation(0.45f, 1f).apply {
        duration = 1100
        repeatMode = Animation.REVERSE
        repeatCount = Animation.INFINITE
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_catalog_detail)

        repository = CatalogRepository.create(this)
        itemId = intent.getStringExtra(EXTRA_ID).orEmpty()
        val name = intent.getStringExtra(EXTRA_NAME).orEmpty()

        val toolbar = findViewById<MaterialToolbar>(R.id.detail_toolbar)
        toolbar.title = name
        toolbar.setNavigationOnClickListener { finish() }
        toolbar.inflateMenu(R.menu.catalog_detail_menu)
        toolbar.setOnMenuItemClickListener(::onMenuItem)
        followMenuItem = toolbar.menu.findItem(R.id.action_follow)
        renderFollowState()

        loadingView = findViewById(R.id.detail_loading)
        loadingImage = findViewById(R.id.detail_loading_image)
        scrollView = findViewById(R.id.detail_scroll)
        errorView = findViewById(R.id.detail_error)
        bodyText = findViewById(R.id.detail_body)
        image = findViewById(R.id.detail_image)

        findViewById<MaterialButton>(R.id.detail_retry).setOnClickListener { load() }
        applyEdgeToEdgeInsets()

        load()
    }

    private fun onMenuItem(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_follow -> { toggleFollow(); true }
        else -> false
    }

    private fun toggleFollow() {
        val nowFollowed = !FollowPreferences.isFollowed(this, itemId)
        FollowPreferences.setFollowed(this, itemId, nowFollowed)
        renderFollowState()
        // A new follow may need the daily check armed (no-op if alerts are off).
        FollowAlertScheduler.reschedule(this)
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

    private fun load() {
        showLoading()
        lifecycleScope.launch {
            runCatching { repository.detail(itemId) }
                .onSuccess { render(it) }
                .onFailure { showError() }
        }
    }

    private fun render(detail: CatalogItemDetail) {
        bodyText.text = detail.content
        if (detail.imageUrl.isNullOrBlank()) {
            image.isVisible = false
        } else {
            image.isVisible = true
            image.load(detail.imageUrl)
        }
        loadingImage.clearAnimation()
        loadingView.isVisible = false
        errorView.isVisible = false
        scrollView.isVisible = true
    }

    private fun showLoading() {
        scrollView.isVisible = false
        errorView.isVisible = false
        loadingView.isVisible = true
        loadingImage.startAnimation(pulse)
    }

    private fun showError() {
        loadingImage.clearAnimation()
        loadingView.isVisible = false
        scrollView.isVisible = false
        errorView.isVisible = true
    }

    /** targetSdk 36 forces edge-to-edge; pad the app bar (top) and content (bottom). */
    private fun applyEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.detail_appbar)) { v, insets ->
            v.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.detail_content_frame)) { v, insets ->
            v.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }
    }

    companion object {
        private const val EXTRA_ID = "extra_id"
        private const val EXTRA_NAME = "extra_name"

        fun start(context: Context, id: String, name: String) {
            context.startActivity(
                Intent(context, CatalogDetailActivity::class.java)
                    .putExtra(EXTRA_ID, id)
                    .putExtra(EXTRA_NAME, name),
            )
        }
    }
}
