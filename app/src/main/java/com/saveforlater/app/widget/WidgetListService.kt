package com.saveforlater.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.saveforlater.app.R
import com.saveforlater.app.SaveForLaterApp
import com.saveforlater.app.data.CollectionEntity
import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.ui.IconCatalog
import com.saveforlater.app.ui.displayTitle
import com.saveforlater.app.ui.subtitle
import com.saveforlater.app.ui.theme.onCollectionColor
import com.saveforlater.app.util.AppText
import com.saveforlater.app.util.plural
import com.saveforlater.app.util.s
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Feeds the scrolling widgets, one row (or tile) at a time. */
class WidgetListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val widget = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        return if (intent.getStringExtra(EXTRA_KIND) == COLLECTIONS) Collections(applicationContext, widget) else Review(applicationContext)
    }

    companion object {
        const val EXTRA_KIND = "kind"
        const val COLLECTIONS = "collections"
        const val REVIEW = "review"
    }
}

private abstract class Rows<T>(protected val context: Context) : RemoteViewsService.RemoteViewsFactory {
    protected val container get() = (context.applicationContext as SaveForLaterApp).container
    protected var rows: List<T> = emptyList()
    protected lateinit var style: WidgetStyle

    abstract suspend fun load(): List<T>
    abstract fun view(row: T): RemoteViews

    // Called off the main thread, and the home screen waits for it.
    override fun onDataSetChanged() {
        // The language and the theme may have changed since the last time.
        AppText.wrap((context.applicationContext as SaveForLaterApp).baseContext)
        style = WidgetStyle(context)
        rows = if (container.preferences.appLock.value) emptyList() else runBlocking { load() }
    }

    override fun getViewAt(position: Int): RemoteViews? = rows.getOrNull(position)?.let(::view)
    override fun getCount() = rows.size
    override fun onCreate() = Unit
    override fun onDestroy() = Unit
    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount() = 1
    override fun getItemId(position: Int) = position.toLong()
    override fun hasStableIds() = false
}

/** The pinned collections as tiles in their colour, icon and name inside: one per row, or two. */
private class Collections(context: Context, private val widget: Int) : Rows<Pair<CollectionEntity, Int>>(context) {
    override suspend fun load(): List<Pair<CollectionEntity, Int>> {
        val counts = container.repository.allItems.first().groupingBy { it.collectionId }.eachCount()
        return pinnedCollections(container.repository.allCollections.first()).map { it to (counts[it.id] ?: 0) }
    }

    private fun widgetHeight() = AppWidgetManager.getInstance(context).getAppWidgetOptions(widget).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)

    /** Tall enough to fill the widget with the rows there are, so a widget with room for all of them never scrolls. */
    private fun tileHeight() = collectionTileHeight(widgetHeight(), rows.size)

    /** One cell tall, only the row that fits is offered, so there is nothing to scroll to. */
    override fun getCount() = collectionsShown(widgetHeight(), rows.size)

    override fun view(row: Pair<CollectionEntity, Int>): RemoteViews {
        val (collection, count) = row
        val onColor = onCollectionColor(Color(collection.color)).toArgb()
        return RemoteViews(context.packageName, R.layout.widget_collection_cell).apply {
            if (Build.VERSION.SDK_INT >= 31) {
                setViewLayoutHeight(R.id.widget_row, tileHeight().toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                setColorStateList(R.id.widget_tile_fill, "setBackgroundTintList", ColorStateList.valueOf(collection.color))
            } else {
                setInt(R.id.widget_tile_fill, "setBackgroundColor", collection.color)
            }
            style.tileBorder(this, R.id.widget_tile_border)
            setImageViewBitmap(R.id.widget_picture, iconPicture(IconCatalog.get(collection.icon), onColor, 96))
            setTextViewText(R.id.widget_item_title, collection.name)
            setTextColor(R.id.widget_item_title, onColor)
            // A private collection carries a lock, and does not tell how much is inside.
            setViewVisibility(R.id.widget_tile_lock, if (collection.isPrivate) View.VISIBLE else View.GONE)
            if (collection.isPrivate) setImageViewBitmap(R.id.widget_tile_lock, iconPicture(Icons.Outlined.Lock, onColor, 48))
            val inside = if (collection.isPrivate) s(R.string.private_label) else plural(R.plurals.saves_short, count)
            setContentDescription(R.id.widget_row, "${collection.name}, $inside")
            setOnClickFillInIntent(R.id.widget_row, WidgetLinks.intent(context, WidgetLinks.collection(collection.id)))
        }
    }
}

private class Review(context: Context) : Rows<ItemEntity>(context) {
    override suspend fun load() = reviewList(container.repository.allItems.first(), container.repository.allCollections.first())

    override fun view(row: ItemEntity) = RemoteViews(context.packageName, R.layout.widget_review_row).apply {
        setImageViewBitmap(R.id.widget_picture, itemPicture(row, 132, 132, style.dark))
        setTextViewText(R.id.widget_item_title, row.displayTitle())
        setTextViewText(R.id.widget_item_source, row.subtitle())
        style.title(this, R.id.widget_item_title)
        style.quiet(this, R.id.widget_item_source)
        setTextViewText(R.id.widget_badge, if (row.isPinned) s(R.string.widget_pinned) else s(R.string.new_badge))
        setViewVisibility(R.id.widget_badge, View.VISIBLE)
        setOnClickFillInIntent(R.id.widget_row, WidgetLinks.intent(context, WidgetLinks.item(row.id)))
    }
}
