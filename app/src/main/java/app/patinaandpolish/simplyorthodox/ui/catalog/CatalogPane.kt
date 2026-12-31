package app.patinaandpolish.simplyorthodox.ui.catalog

import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.lifecycle.lifecycleScope
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.FollowPreferences
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogCategory
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogRepository
import kotlinx.coroutines.launch

/** Fills [view] with one catalog, Icons or Saints, and handles its favorites. */
class CatalogPane(
    private val activity: AppCompatActivity,
    private val view: AlphabetScrollView,
    private val category: CatalogCategory,
) {
    private var loaded = false

    init {
        view.onItemClick = { CatalogDetailActivity.start(activity, it.id, it.name) }
        view.isFollowed = { FollowPreferences.isFollowed(activity, it) }
        view.onItemLongClick = ::showFavoriteMenu
    }

    /**
     * Call each time the pane shows. The first loads the list, straight from the shipped
     * catalog; later ones pick up favorites changed on an item's page.
     */
    fun show() {
        if (loaded) return view.refresh()
        loaded = true
        view.showLoading()
        activity.lifecycleScope.launch {
            runCatching { CatalogRepository.create(activity).list(category) }
                .onSuccess(view::submit)
                .onFailure {
                    loaded = false // so the next show retries
                    view.showMessage(activity.getString(R.string.catalog_error))
                }
        }
    }

    /**
     * Long-press affordance: a one-item popup to add/remove the item from
     * favorites. Toggling re-sorts the pane (favorites float to the top).
     */
    private fun showFavoriteMenu(item: CatalogListItem, anchor: View) {
        val wasFollowed = FollowPreferences.isFollowed(activity, item.id)
        val popup = PopupMenu(activity, anchor)
        popup.menu.add(
            0, 1, 0,
            if (wasFollowed) R.string.catalog_remove_favorite else R.string.catalog_add_favorite,
        )
        popup.setOnMenuItemClickListener {
            FollowPreferences.setFollowed(activity, item.id, !wasFollowed)
            view.refresh()
            Toast.makeText(
                activity,
                if (wasFollowed) R.string.catalog_unfollowed_toast else R.string.catalog_followed_toast,
                Toast.LENGTH_SHORT,
            ).show()
            true
        }
        popup.show()
    }
}
