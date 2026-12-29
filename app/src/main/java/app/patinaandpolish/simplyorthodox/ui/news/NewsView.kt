package app.patinaandpolish.simplyorthodox.ui.news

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
import androidx.annotation.StringRes
import androidx.core.graphics.ColorUtils
import androidx.core.view.MenuCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.color.MaterialColors
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.NewsFeed
import app.patinaandpolish.simplyorthodox.data.NewsFilter
import app.patinaandpolish.simplyorthodox.data.NewsItem
import app.patinaandpolish.simplyorthodox.data.NewsPeriod
import app.patinaandpolish.simplyorthodox.data.NewsSort
import app.patinaandpolish.simplyorthodox.data.NewsSource
import app.patinaandpolish.simplyorthodox.data.NewsTopic
import app.patinaandpolish.simplyorthodox.data.UNLABELED
import app.patinaandpolish.simplyorthodox.data.matching
import app.patinaandpolish.simplyorthodox.data.topicIds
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
    private val sourceChips: ChipGroup
    private val topicRow: View
    private val topicChips: ChipGroup
    private val list: RecyclerView
    private val noMatch: View

    private var feed: NewsFeed? = null

    init {
        LayoutInflater.from(context).inflate(R.layout.content_news, this, true)
        progress = findViewById(R.id.news_progress)
        messagePanel = findViewById(R.id.news_message_panel)
        message = findViewById(R.id.news_message)
        content = findViewById(R.id.news_content)
        updated = findViewById(R.id.news_updated)
        findViewById<View>(R.id.news_retry_button).setOnClickListener { onRetry?.invoke() }
        sourceChips = findViewById(R.id.news_chips)
        topicRow = findViewById(R.id.news_topic_row)
        topicChips = findViewById(R.id.news_topic_chips)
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

    /** One filter chip. [name] is what TalkBack reads; [color] is its dot, if it has one. */
    private data class Option(val id: String, val label: String, val name: String, val color: Int? = null)

    private fun renderChips(feed: NewsFeed) {
        // Nothing to show means no chip, unless it's picked and needs unpicking.
        val sourceIds = feed.items.mapTo(HashSet()) { it.source.id } + filter.sources
        renderRow(
            sourceChips, R.string.news_all_sources,
            feed.sources.filter { it.id in sourceIds }
                .map { Option(it.id, it.short, it.name, sourceColor(it)) },
            picked = { it.sources }, pick = { copy(sources = it) },
        )
        topicRow.isVisible = feed.topics.isNotEmpty()
        val topicIds = feed.items.flatMapTo(HashSet()) { it.topicIds() } + filter.topics
        val unlabeled = NewsTopic(UNLABELED, context.getString(R.string.news_unlabeled))
        renderRow(
            topicChips, R.string.news_all_topics,
            (feed.topics + unlabeled).filter { it.id in topicIds }.map { Option(it.id, it.name, it.name) },
            picked = { it.topics }, pick = { copy(topics = it) },
        )
    }

    private fun renderRow(
        group: ChipGroup,
        @StringRes allLabel: Int,
        options: List<Option>,
        picked: (NewsFilter) -> Set<String>,
        pick: NewsFilter.(Set<String>) -> NewsFilter,
    ) {
        // Rebuilding loses the row's scroll position, so only do it when the chips differ.
        if (group.tag != options) {
            group.tag = options
            group.removeAllViews()
            addChip(group, context.getString(allLabel)) { change(filter.pick(emptySet())) }
            for (option in options) {
                val chip = addChip(group, option.label) {
                    // Going by the chips also forgets ids that are no longer listed.
                    val now = options.map { it.id }.filterTo(HashSet()) { it in picked(filter) }
                    if (!now.remove(option.id)) now.add(option.id)
                    change(filter.pick(now))
                }
                chip.contentDescription = option.name
                if (option.color != null) {
                    chip.setChipIconResource(R.drawable.news_badge)
                    chip.chipIconTint = ColorStateList.valueOf(option.color)
                }
            }
        }
        val on = options.map { it.id in picked(filter) }
        (group.getChildAt(0) as Chip).isChecked = on.none { it }
        on.forEachIndexed { i, checked -> (group.getChildAt(i + 1) as Chip).isChecked = checked }
    }

    private fun addChip(group: ChipGroup, label: String, onClick: () -> Unit): Chip {
        val chip = LayoutInflater.from(context).inflate(R.layout.chip_news, group, false) as Chip
        chip.text = label
        chip.setOnClickListener { onClick() }
        group.addView(chip)
        return chip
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
            R.string.news_meta,
            (listOf(item.source.name) + item.topics.map { it.name }).joinToString(" · "),
            relativeTime(item.published),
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
