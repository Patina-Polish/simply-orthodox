package app.patinaandpolish.simplyorthodox.ui.catalog

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem
import app.patinaandpolish.simplyorthodox.data.catalog.matching

/**
 * Catalog list with a "Favorites" section floated to the top. A row tap opens the
 * item; a long-press raises the favorite menu (handled by the host). Favorited
 * rows show a leading star. [isFollowed] decides membership/order, re-derived
 * from the alphabetical base on [resort].
 */
class CatalogAdapter(
    private val isFollowed: (String) -> Boolean,
    private val onLongClick: (CatalogListItem, View) -> Unit,
    private val onClick: (CatalogListItem) -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private sealed interface Row {
        data class Header(val titleRes: Int) : Row
        data class Entry(val item: CatalogListItem) : Row
    }

    /** Alphabetical base (as loaded); display rows are derived from this. */
    private val base = mutableListOf<CatalogListItem>()
    private val rows = mutableListOf<Row>()

    /** Only rows matching this show; blank shows all. */
    var query = ""
        set(value) {
            field = value
            resort()
        }

    fun submit(newItems: List<CatalogListItem>) {
        base.clear()
        base.addAll(newItems)
        resort()
    }

    /** Rebuilds rows: favorites (with header) on top, then the rest. */
    fun resort() {
        val (favorites, rest) = base.matching(query).partition { isFollowed(it.id) }
        rows.clear()
        if (favorites.isNotEmpty()) {
            rows.add(Row.Header(R.string.catalog_favorites_header))
            favorites.forEach { rows.add(Row.Entry(it)) }
        }
        if (rest.isNotEmpty()) {
            rows.add(Row.Header(R.string.catalog_all_header))
            rest.forEach { rows.add(Row.Entry(it)) }
        }
        notifyDataSetChanged()
    }

    /** First display position whose name starts with [letter], or -1 if none. */
    fun firstPositionForLetter(letter: Char): Int =
        rows.indexOfFirst {
            it is Row.Entry && it.item.name.firstOrNull()?.uppercaseChar() == letter
        }

    override fun getItemViewType(position: Int): Int =
        if (rows[position] is Row.Header) TYPE_HEADER else TYPE_ENTRY

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val layout = if (viewType == TYPE_HEADER) R.layout.item_catalog_header
        else R.layout.item_catalog_entry
        val view = LayoutInflater.from(parent.context).inflate(layout, parent, false) as TextView
        return if (viewType == TYPE_HEADER) HeaderHolder(view) else EntryHolder(view)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = rows[position]) {
            is Row.Header -> (holder as HeaderHolder).title.setText(row.titleRes)
            is Row.Entry -> bindEntry(holder as EntryHolder, row.item)
        }
    }

    private fun bindEntry(holder: EntryHolder, item: CatalogListItem) {
        val name = holder.name
        name.text = item.name
        val star = if (isFollowed(item.id)) R.drawable.ic_star else 0
        name.setCompoundDrawablesRelativeWithIntrinsicBounds(star, 0, 0, 0)
        name.setOnClickListener { onClick(item) }
        name.setOnLongClickListener {
            onLongClick(item, name)
            true
        }
    }

    override fun getItemCount(): Int = rows.size

    private class HeaderHolder(val title: TextView) : RecyclerView.ViewHolder(title)
    private class EntryHolder(val name: TextView) : RecyclerView.ViewHolder(name)

    private companion object {
        const val TYPE_HEADER = 0
        const val TYPE_ENTRY = 1
    }
}
