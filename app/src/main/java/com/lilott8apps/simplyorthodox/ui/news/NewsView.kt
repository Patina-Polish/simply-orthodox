package com.lilott8apps.simplyorthodox.ui.news

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.text.format.DateUtils
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.MenuCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.color.MaterialColors
import com.lilott8apps.simplyorthodox.R
import com.lilott8apps.simplyorthodox.data.NewsFeed
import com.lilott8apps.simplyorthodox.data.NewsFilter
import com.lilott8apps.simplyorthodox.data.NewsItem
import com.lilott8apps.simplyorthodox.data.NewsPeriod
import com.lilott8apps.simplyorthodox.data.NewsSort
import com.lilott8apps.simplyorthodox.data.NewsSource
import com.lilott8apps.simplyorthodox.data.matching
import java.time.Instant
import java.time.ZoneId

/**
 * The News pane: a list of headlines with its own filters, loading and message states.
 * Text only by design. Loading images would send every install to the outlets.
 */
class NewsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    var onItemClick: ((NewsItem) -> Unit)? = null
    var onRetry: (() -> Unit)? = null

    /** Called when the user changes the filter, not when [filter] is set. */
    var onFilterChange: ((NewsFilter) -> Unit)? = null

    var filter = NewsFilter()
        set(value) {
            field = value
            render()
            list.scrollToPosition(0)
        }

    /** Whether headlines are showing, so a refresh can happen quietly behind them. */
    val hasContent: Boolean get() = content.visibility == View.VISIBLE

    private val adapter = NewsAdapter { onItemClick?.invoke(it) }
    private val progress: View
    private val messagePanel: View
    private val message: TextView
    private val content: View
    private val updated: TextView
    private val chips: ChipGroup
    private val list: RecyclerView
    private val noMatch: View

    private var feed: NewsFeed? = null
    private var chipSources = emptyList<NewsSource>()

    init {
        LayoutInflater.from(context).inflate(R.layout.content_news, this, true)
        progress = findViewById(R.id.news_progress)
        messagePanel = findViewById(R.id.news_message_panel)
        message = findViewById(R.id.news_message)
        content = findViewById(R.id.news_content)
        updated = findViewById(R.id.news_updated)
        findViewById<View>(R.id.news_retry_button).setOnClickListener { onRetry?.invoke() }
        chips = findViewById(R.id.news_chips)
        noMatch = findViewById(R.id.news_no_match)
        list = findViewById(R.id.news_list)
        list.layoutManager = LinearLayoutManager(context)
        list.adapter = adapter
        findViewById<View>(R.id.news_sort_button).setOnClickListener(::showMenu)
        findViewById<View>(R.id.news_clear_button).setOnClickListener {
            change(NewsFilter(sort = filter.sort))
        }
    }

    fun showLoading() = show(progress)

    fun showError() {
        message.setText(R.string.news_error)
        show(messagePanel)
    }

    fun submit(feed: NewsFeed) {
        if (feed.items.isEmpty()) {
            message.setText(R.string.news_empty)
            show(messagePanel)
            return
        }
        this.feed = feed
        render()
        show(content)
    }

    private fun change(new: NewsFilter) {
        filter = new
        onFilterChange?.invoke(new)
    }

    private fun render() {
        val feed = feed ?: return
        val items = feed.matching(filter, Instant.now(), ZoneId.systemDefault())
        adapter.submit(items)
        list.isVisible = items.isNotEmpty()
        noMatch.isVisible = items.isEmpty()
        renderChips(feed)
        // The menu hides these choices, so say here when they aren't the defaults.
        updated.text = listOfNotNull(
            context.getString(R.string.news_updated, relativeTime(feed.updated)),
            context.getString(filter.period.label).takeIf { filter.period != NewsPeriod.ANY },
            context.getString(filter.sort.label).takeIf { filter.sort != NewsSort.NEWEST },
        ).joinToString(" · ")
    }

    private fun renderChips(feed: NewsFeed) {
        // An outlet with no posts gets no chip, unless it's picked and needs unpicking.
        val withPosts = feed.items.mapTo(HashSet()) { it.source.id }
        val sources = feed.sources.filter { it.id in withPosts || it.id in filter.sources }
        if (sources != chipSources || chips.childCount == 0) {
            chipSources = sources
            chips.removeAllViews()
            addChip(context.getString(R.string.news_all_sources)) { change(filter.copy(sources = emptySet())) }
            for (source in sources) {
                addChip(source.short) { toggle(source.id) }.apply {
                    contentDescription = source.name
                    setChipIconResource(R.drawable.news_badge)
                    chipIconTint = ColorStateList.valueOf(sourceColor(source))
                }
            }
        }
        val picked = sources.map { it.id in filter.sources }
        (chips.getChildAt(0) as Chip).isChecked = picked.none { it }
        picked.forEachIndexed { i, on -> (chips.getChildAt(i + 1) as Chip).isChecked = on }
    }

    private fun addChip(label: String, onClick: () -> Unit): Chip {
        val chip = LayoutInflater.from(context).inflate(R.layout.chip_news, chips, false) as Chip
        chip.text = label
        chip.setOnClickListener { onClick() }
        chips.addView(chip)
        return chip
    }

    private fun toggle(id: String) {
        // Going by the chips also forgets outlets that are no longer listed.
        val picked = chipSources.map { it.id }.filterTo(HashSet()) { it in filter.sources }
        if (!picked.remove(id)) picked.add(id)
        change(filter.copy(sources = picked))
    }

    private fun showMenu(anchor: View) {
        val popup = PopupMenu(context, anchor)
        popup.inflate(R.menu.news_menu)
        MenuCompat.setGroupDividerEnabled(popup.menu, true)
        popup.menu.findItem(filter.sort.menuId).isChecked = true
        popup.menu.findItem(filter.period.menuId).isChecked = true
        popup.setOnMenuItemClickListener { item ->
            val sort = NewsSort.entries.find { it.menuId == item.itemId } ?: filter.sort
            val period = NewsPeriod.entries.find { it.menuId == item.itemId } ?: filter.period
            change(filter.copy(sort = sort, period = period))
            true
        }
        popup.show()
    }

    private fun show(state: View) {
        for (view in listOf(progress, messagePanel, content)) {
            view.visibility = if (view === state) View.VISIBLE else View.GONE
        }
    }
}

private val NewsSort.menuId
    get() = when (this) {
        NewsSort.NEWEST -> R.id.news_sort_newest
        NewsSort.OLDEST -> R.id.news_sort_oldest
        NewsSort.SOURCE -> R.id.news_sort_source
    }

private val NewsSort.label
    get() = when (this) {
        NewsSort.NEWEST -> R.string.news_sort_newest
        NewsSort.OLDEST -> R.string.news_sort_oldest
        NewsSort.SOURCE -> R.string.news_sort_source
    }

private val NewsPeriod.menuId
    get() = when (this) {
        NewsPeriod.ANY -> R.id.news_period_any
        NewsPeriod.TODAY -> R.id.news_period_today
        NewsPeriod.WEEK -> R.id.news_period_week
    }

private val NewsPeriod.label
    get() = when (this) {
        NewsPeriod.ANY -> R.string.news_period_any
        NewsPeriod.TODAY -> R.string.news_period_today
        NewsPeriod.WEEK -> R.string.news_period_week
    }

private fun View.isNight() =
    resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

/** The outlet's color, lightened in dark mode. White text reads on it in light, black in dark. */
private fun View.sourceColor(source: NewsSource): Int {
    val color = source.color
        ?: return MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary)
    return if (isNight()) ColorUtils.blendARGB(color, Color.WHITE, 0.45f) else color
}

/** "5 minutes ago", or a date once it's over a week old. */
private fun relativeTime(time: Instant): CharSequence {
    val now = System.currentTimeMillis()
    // Outlets sometimes date a post slightly ahead; "in 3 hours" would read oddly.
    val shown = time.toEpochMilli().coerceAtMost(now)
    return DateUtils.getRelativeTimeSpanString(shown, now, DateUtils.MINUTE_IN_MILLIS)
}

private class NewsAdapter(
    private val onClick: (NewsItem) -> Unit,
) : RecyclerView.Adapter<NewsAdapter.Holder>() {

    private var items = emptyList<NewsItem>()

    fun submit(newItems: List<NewsItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_news, parent, false)
    )

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val color = holder.itemView.sourceColor(item.source)
        holder.accent.setBackgroundColor(color)
        // No color means a copy saved before outlets had badges.
        holder.badge.isVisible = item.source.color != null
        holder.badge.text = item.source.short
        holder.badge.backgroundTintList = ColorStateList.valueOf(color)
        holder.badge.setTextColor(if (holder.itemView.isNight()) Color.BLACK else Color.WHITE)
        holder.title.text = item.title
        holder.meta.text = holder.itemView.context.getString(
            R.string.news_meta, item.source.name, relativeTime(item.published),
        )
        holder.excerpt.text = item.excerpt
        holder.excerpt.visibility = if (item.excerpt.isBlank()) View.GONE else View.VISIBLE
        holder.itemView.setOnClickListener { onClick(item) }
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val accent: View = view.findViewById(R.id.news_accent)
        val title: TextView = view.findViewById(R.id.news_title)
        val badge: TextView = view.findViewById(R.id.news_badge)
        val meta: TextView = view.findViewById(R.id.news_meta)
        val excerpt: TextView = view.findViewById(R.id.news_excerpt)
    }
}
