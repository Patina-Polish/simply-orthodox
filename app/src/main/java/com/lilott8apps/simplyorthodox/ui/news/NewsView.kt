package com.lilott8apps.simplyorthodox.ui.news

import android.content.Context
import android.text.format.DateUtils
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.lilott8apps.simplyorthodox.R
import com.lilott8apps.simplyorthodox.data.NewsFeed
import com.lilott8apps.simplyorthodox.data.NewsItem
import java.time.Instant

/**
 * The News pane: a list of headlines with its own loading and message states.
 * Text only by design. Loading images would send every install to the outlets.
 */
class NewsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    var onItemClick: ((NewsItem) -> Unit)? = null
    var onRetry: (() -> Unit)? = null

    /** Whether headlines are showing, so a refresh can happen quietly behind them. */
    val hasContent: Boolean get() = content.visibility == View.VISIBLE

    private val adapter = NewsAdapter(resources.getIntArray(R.array.news_accents)) { onItemClick?.invoke(it) }
    private val progress: View
    private val messagePanel: View
    private val message: TextView
    private val content: View
    private val updated: TextView

    init {
        LayoutInflater.from(context).inflate(R.layout.content_news, this, true)
        progress = findViewById(R.id.news_progress)
        messagePanel = findViewById(R.id.news_message_panel)
        message = findViewById(R.id.news_message)
        content = findViewById(R.id.news_content)
        updated = findViewById(R.id.news_updated)
        findViewById<View>(R.id.news_retry_button).setOnClickListener { onRetry?.invoke() }
        findViewById<RecyclerView>(R.id.news_list).let {
            it.layoutManager = LinearLayoutManager(context)
            it.adapter = adapter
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
        updated.text = context.getString(R.string.news_updated, relativeTime(feed.updated))
        adapter.submit(feed.items)
        show(content)
    }

    private fun show(state: View) {
        for (view in listOf(progress, messagePanel, content)) {
            view.visibility = if (view === state) View.VISIBLE else View.GONE
        }
    }
}

/** "5 minutes ago", or a date once it's over a week old. */
private fun relativeTime(time: Instant): CharSequence {
    val now = System.currentTimeMillis()
    // Outlets sometimes date a post slightly ahead; "in 3 hours" would read oddly.
    val shown = time.toEpochMilli().coerceAtMost(now)
    return DateUtils.getRelativeTimeSpanString(shown, now, DateUtils.MINUTE_IN_MILLIS)
}

private class NewsAdapter(
    private val accents: IntArray,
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
        // By position, not outlet: one outlet often has several posts in a row.
        holder.accent.setBackgroundColor(accents[position % accents.size])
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
        val meta: TextView = view.findViewById(R.id.news_meta)
        val excerpt: TextView = view.findViewById(R.id.news_excerpt)
    }
}
