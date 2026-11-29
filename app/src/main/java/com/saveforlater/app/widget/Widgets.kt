package com.saveforlater.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.saveforlater.app.MainActivity
import com.saveforlater.app.R
import com.saveforlater.app.SaveForLaterApp
import com.saveforlater.app.ui.displayTitle
import com.saveforlater.app.ui.subtitle
import com.saveforlater.app.util.AppText
import com.saveforlater.app.util.s
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Where a tap on a widget leads inside the app (see MainActivity). */
object WidgetLinks {
    const val EXTRA_OPEN = "com.saveforlater.app.OPEN"
    const val HOME = "home"
    const val SEARCH = "search"
    fun item(id: String) = "item/$id"
    fun collection(id: String) = "collection/$id"

    fun intent(context: Context, target: String) = Intent(context, MainActivity::class.java)
        // The address only tells two otherwise equal intents apart.
        .setData(Uri.parse("mindme://widget/$target"))
        .putExtra(EXTRA_OPEN, target)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    fun open(context: Context, target: String): PendingIntent =
        PendingIntent.getActivity(context, 0, intent(context, target), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}

/** Common part of the four widgets: they are redrawn off the main thread, with the app's chosen language. */
abstract class MindWidget : AppWidgetProvider() {
    internal abstract suspend fun render(context: Context, manager: AppWidgetManager, id: Int)

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = redraw(context, manager, ids)

    /** The user resized the widget. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        redraw(context, manager, intArrayOf(id))

    private fun redraw(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext as SaveForLaterApp
        AppText.wrap(app.baseContext)
        val pending = goAsync()
        app.container.appScope.launch {
            try {
                ids.forEach { render(app, manager, it) }
            } finally {
                pending.finish()
            }
        }
    }

    /** The widget's width in dp as the home screen reports it (in portrait). */
    protected fun width(manager: AppWidgetManager, id: Int) = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)

    protected fun height(manager: AppWidgetManager, id: Int) = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)

    /** With the app lock on, a widget must not show what is inside the app. */
    protected fun locked(context: Context) = (context.applicationContext as SaveForLaterApp).container.preferences.appLock.value
}

/** "Quick save": save the copied link, or search. Narrow, it keeps only the two icons. */
class QuickSaveWidget : MindWidget() {
    override suspend fun render(context: Context, manager: AppWidgetManager, id: Int) {
        val narrow = width(manager, id) in 1 until 200
        val views = RemoteViews(context.packageName, R.layout.widget_quick_save)
        val style = WidgetStyle(context)
        style.card(views)
        style.shadow(views, R.id.widget_paste_shadow)
        style.shadow(views, R.id.widget_search_shadow)
        style.accentFace(views, R.id.widget_paste)
        style.face(views, R.id.widget_search)
        style.icon(views, R.id.widget_search_icon)
        views.setTextViewText(R.id.widget_paste_label, s(R.string.widget_paste))
        views.setViewVisibility(R.id.widget_paste_label, if (narrow) View.GONE else View.VISIBLE)
        views.setContentDescription(R.id.widget_paste, s(R.string.widget_paste))
        views.setContentDescription(R.id.widget_search, s(R.string.widget_search))
        val paste = Intent(context, PasteSaveActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        views.setOnClickPendingIntent(R.id.widget_paste, PendingIntent.getActivity(context, 1, paste, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        views.setOnClickPendingIntent(R.id.widget_search, WidgetLinks.open(context, WidgetLinks.SEARCH))
        manager.updateAppWidget(id, views)
    }
}

/** A widget made of a scrolling list or grid, with a message when there is nothing to show. */
abstract class ListWidget(private val kind: String) : MindWidget() {
    internal abstract suspend fun layout(context: Context): Int

    internal open fun title(): String? = null
    internal abstract fun emptyText(): String

    override suspend fun render(context: Context, manager: AppWidgetManager, id: Int) {
        val views = RemoteViews(context.packageName, layout(context))
        val style = WidgetStyle(context)
        style.card(views)
        style.quiet(views, R.id.widget_empty)
        title()?.let {
            views.setTextViewText(R.id.widget_title, it)
            style.title(views, R.id.widget_title)
        }
        val locked = locked(context)
        views.setTextViewText(R.id.widget_empty, if (locked) s(R.string.widget_locked) else emptyText())
        views.setOnClickPendingIntent(R.id.widget_empty, WidgetLinks.open(context, WidgetLinks.HOME))
        val service = Intent(context, WidgetListService::class.java)
            .putExtra(WidgetListService.EXTRA_KIND, kind)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .setData(Uri.parse("mindme://list/$kind/$id"))
        @Suppress("DEPRECATION")
        views.setRemoteAdapter(R.id.widget_list, service)
        views.setEmptyView(R.id.widget_list, R.id.widget_empty)
        // Each row fills in its own target; the template has to stay changeable for that.
        val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val template = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        views.setPendingIntentTemplate(R.id.widget_list, PendingIntent.getActivity(context, 2, template, mutable or PendingIntent.FLAG_UPDATE_CURRENT))
        manager.updateAppWidget(id, views)
        @Suppress("DEPRECATION")
        manager.notifyAppWidgetViewDataChanged(id, R.id.widget_list)
    }
}

class CollectionsWidget : ListWidget(WidgetListService.COLLECTIONS) {
    /** One collection takes the whole width; more share it two by two. */
    override suspend fun layout(context: Context): Int {
        val repository = (context.applicationContext as SaveForLaterApp).container.repository
        return if (pinnedCollections(repository.allCollections.first()).size == 1) R.layout.widget_collections_one else R.layout.widget_collections
    }

    override fun emptyText() = s(R.string.widget_pin_a_collection)
}

class ReviewWidget : ListWidget(WidgetListService.REVIEW) {
    override suspend fun layout(context: Context) = R.layout.widget_review

    override fun title() = s(R.string.widget_review_title)
    override fun emptyText() = s(R.string.widget_nothing_to_review)
}

/** "Rediscover": one old save a day, picture above the text, or beside it when the widget is wide and low. */
class RediscoverWidget : MindWidget() {
    override suspend fun render(context: Context, manager: AppWidgetManager, id: Int) {
        val repository = (context.applicationContext as SaveForLaterApp).container.repository
        val wide = width(manager, id) >= 250 && height(manager, id) < width(manager, id)
        val views = RemoteViews(context.packageName, if (wide) R.layout.widget_rediscover_wide else R.layout.widget_rediscover)
        views.setTextViewText(R.id.widget_title, s(R.string.widget_rediscover_title))
        val style = WidgetStyle(context)
        style.card(views, R.id.widget_root)
        style.title(views, R.id.widget_title, R.id.widget_item_title)
        style.quiet(views, R.id.widget_item_source)
        val item = if (locked(context)) {
            null
        } else {
            rediscover(repository.allItems.first(), repository.allCollections.first(), System.currentTimeMillis(), LocalDate.now().toEpochDay())
        }
        val shown = if (item == null) View.GONE else View.VISIBLE
        views.setViewVisibility(R.id.widget_picture, shown)
        views.setViewVisibility(R.id.widget_item_source, shown)
        views.setTextViewText(R.id.widget_item_title, item?.displayTitle() ?: s(if (locked(context)) R.string.widget_locked else R.string.widget_nothing_saved))
        if (item != null) {
            views.setImageViewBitmap(R.id.widget_picture, itemPicture(item, 360, if (wide) 360 else 240, style.dark))
            views.setTextViewText(R.id.widget_item_source, item.subtitle())
        }
        views.setOnClickPendingIntent(R.id.widget_root, WidgetLinks.open(context, item?.let { WidgetLinks.item(it.id) } ?: WidgetLinks.HOME))
        manager.updateAppWidget(id, views)
    }
}

/** Redraws every widget on the home screen after the library or a setting has changed. */
fun refreshWidgets(context: Context) {
    val manager = AppWidgetManager.getInstance(context) ?: return
    listOf(QuickSaveWidget::class.java, CollectionsWidget::class.java, ReviewWidget::class.java, RediscoverWidget::class.java).forEach { type ->
        val ids = manager.getAppWidgetIds(ComponentName(context, type))
        if (ids.isNotEmpty()) {
            context.sendBroadcast(
                Intent(context, type).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }
    }
}
