package app.patinaandpolish.simplyorthodox.ui.news

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.NewsFilter
import app.patinaandpolish.simplyorthodox.data.NewsItem
import app.patinaandpolish.simplyorthodox.data.NewsPeriod
import app.patinaandpolish.simplyorthodox.data.NewsRepository
import app.patinaandpolish.simplyorthodox.data.NewsSort
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Fills [view] with the news and remembers its filter. Picked outlets and topics are kept for
 * good; sort and time only last through a rotation, in the [state] that [save] writes.
 */
class NewsPane(private val activity: AppCompatActivity, private val view: NewsView, state: Bundle?) {

    private val repository = NewsRepository.create(activity)
    private var loading: Job? = null

    init {
        view.onRetry = ::load
        view.onItemClick = ::openArticle
        view.filter = NewsFilter(
            sources = repository.selectedSources,
            topics = repository.selectedTopics,
            sort = NewsSort.entries.find { it.name == state?.getString(KEY_NEWS_SORT) } ?: NewsSort.NEWEST,
            period = NewsPeriod.entries.find { it.name == state?.getString(KEY_NEWS_PERIOD) } ?: NewsPeriod.ANY,
        )
        view.onFilterChange = {
            repository.selectedSources = it.sources
            repository.selectedTopics = it.topics
        }
    }

    fun save(state: Bundle) {
        state.putString(KEY_NEWS_SORT, view.filter.sort.name)
        state.putString(KEY_NEWS_PERIOD, view.filter.period.name)
    }

    /**
     * Shows the news, checking for newer if the saved copy is old enough (the
     * repository decides). The saved headlines go up first, so a slow connection
     * never hides them, and they stay up if the check fails.
     */
    fun load() {
        if (loading?.isActive == true) return
        if (!view.hasContent) view.showLoading()
        loading = activity.lifecycleScope.launch {
            if (!view.hasContent) {
                repository.saved()?.let { view.submit(it) }
            }
            runCatching { repository.load() }
                .onSuccess { view.submit(it) }
                .onFailure { if (!view.hasContent) view.showError() }
        }
    }

    private fun openArticle(item: NewsItem) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(activity, R.string.news_no_browser, Toast.LENGTH_LONG).show()
        }
    }

    private companion object {
        const val KEY_NEWS_SORT = "news_sort"
        const val KEY_NEWS_PERIOD = "news_period"
    }
}
