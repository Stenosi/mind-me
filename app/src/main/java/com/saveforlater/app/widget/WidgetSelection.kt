package com.saveforlater.app.widget

import com.saveforlater.app.data.CollectionEntity
import com.saveforlater.app.data.ItemEntity

/**
 * What the widgets show. A widget is visible to anyone looking at the phone, so nothing saved in a private collection
 * ever appears on one. A pinned private collection does have its tile (name, icon and colour, as in the app).
 */

private fun privateIds(collections: List<CollectionEntity>) = collections.filter { it.isPrivate }.map { it.id }.toSet()

/** Below this height (dp) a widget is one home screen cell tall. */
private const val ONE_CELL_BELOW = 140

/**
 * The height (dp) of each tile of the pinned collections, for a widget [height] dp tall.
 * - One cell tall: a row fills the card, with a dp to spare so that it never moves; only that row is shown (see [collectionsShown]).
 * - Taller, up to three rows: all of them fit, with smaller tiles if needed, and nothing scrolls.
 * - More rows: they share the room down to the usual smallest tile, then the widget scrolls.
 */
internal fun collectionTileHeight(height: Int, collections: Int): Int {
    // 10 dp of see-through frame and 20 of card padding.
    val room = height - 30
    if (height < ONE_CELL_BELOW) return (room - 1).coerceIn(24, 96)
    val rows = if (collections <= 1) 1 else (collections + 1) / 2
    val gaps = (rows - 1) * 8 // 8 dp between rows
    // A dp to spare when they must fit: rounding to pixels would otherwise leave the list able to move a little.
    return if (rows <= 3) ((room - 1 - gaps) / rows).coerceIn(32, 96) else ((room - gaps) / rows).coerceIn(44, 96)
}

/** How many pinned collections a widget [height] dp tall shows: one cell tall, the single row that fits (nothing scrolls or is cut). */
internal fun collectionsShown(height: Int, collections: Int): Int =
    if (height in 1 until ONE_CELL_BELOW) minOf(collections, if (collections == 1) 1 else 2) else collections

/** The pinned collections, private ones too (opening one asks who you are), in the order of their names. */
internal fun pinnedCollections(collections: List<CollectionEntity>): List<CollectionEntity> =
    collections.filter { it.isPinned }.sortedBy { it.name.lowercase() }

/** "To review": pinned saves first (last pinned on top), then the ones never opened (newest on top). */
internal fun reviewList(items: List<ItemEntity>, collections: List<CollectionEntity>, limit: Int = 30): List<ItemEntity> {
    val hidden = privateIds(collections)
    val visible = items.filter { it.collectionId !in hidden }
    val pinned = visible.filter { it.isPinned }.sortedByDescending { it.pinnedAt ?: it.createdAt }
    val unopened = visible.filter { !it.isPinned && it.isPending }.sortedByDescending { it.createdAt }
    return (pinned + unopened).take(limit)
}

/** A save younger than this is not "old" yet. */
private const val OLD_AFTER_MS = 7L * 24 * 60 * 60 * 1000

/**
 * "Rediscover": one save for the day. Old saves never opened come first; without any, any old save; in a new library,
 * any save. The same [day] always gives the same one, and the next day moves to the next.
 */
internal fun rediscover(items: List<ItemEntity>, collections: List<CollectionEntity>, now: Long, day: Long): ItemEntity? {
    val hidden = privateIds(collections)
    val visible = items.filter { it.collectionId !in hidden }
    val old = visible.filter { now - it.createdAt >= OLD_AFTER_MS }
    val pool = old.filter { it.isPending }.ifEmpty { old }.ifEmpty { visible }
    if (pool.isEmpty()) return null
    return pool.sortedWith(compareBy({ it.createdAt }, { it.id }))[Math.floorMod(day, pool.size.toLong()).toInt()]
}
