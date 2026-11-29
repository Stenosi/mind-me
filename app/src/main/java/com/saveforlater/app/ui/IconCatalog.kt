package com.saveforlater.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DirectionsBike
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SentimentVerySatisfied
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Icons a collection can use, all from Material Icons Extended in the outlined style.
 * The key is what is stored in the database, so a key must never be renamed or reused;
 * unknown keys fall back to the folder icon.
 */
object IconCatalog {
    const val DEFAULT_KEY = "folder"

    /** Icons shown before the picker is expanded: two rows of 8, the last slot being the "..." tile. */
    const val COLLAPSED_COUNT = 15

    /** Sorted by key, which is the English name of the icon. */
    val all: List<Pair<String, ImageVector>> = listOf(
        "book" to Icons.Outlined.Book,
        "bookmark" to Icons.Outlined.BookmarkBorder,
        "briefcase" to Icons.Outlined.WorkOutline,
        "calendar" to Icons.Outlined.CalendarMonth,
        "camera" to Icons.Outlined.PhotoCamera,
        "car" to Icons.Outlined.DirectionsCar,
        "cart" to Icons.Outlined.ShoppingCart,
        "clothing" to Icons.Outlined.Checkroom,
        "cloud" to Icons.Outlined.Cloud,
        "code" to Icons.Outlined.Code,
        "computer" to Icons.Outlined.DesktopWindows,
        "deployed_code" to DeployedCodeIcon,
        "fitness" to Icons.Outlined.FitnessCenter,
        "folder" to Icons.Outlined.Folder,
        "game" to Icons.Outlined.SportsEsports,
        "gift" to Icons.Outlined.CardGiftcard,
        "globe" to Icons.Outlined.Language,
        "headphones" to Icons.Outlined.Headphones,
        "health" to Icons.Outlined.MedicalServices,
        "heart" to Icons.Outlined.FavoriteBorder,
        "home" to Icons.Outlined.Home,
        "idea" to Icons.Outlined.Lightbulb,
        "laptop" to Icons.Outlined.Laptop,
        "laugh" to Icons.Outlined.SentimentVerySatisfied,
        "moon" to Icons.Outlined.DarkMode,
        "palette" to Icons.Outlined.Palette,
        "phone" to Icons.Outlined.Smartphone,
        "plane" to Icons.Outlined.Flight,
        "restaurant" to Icons.Outlined.Restaurant,
        "school" to Icons.Outlined.School,
        "star" to Icons.Outlined.StarBorder,
        "sun" to Icons.Outlined.LightMode,
    )

    /** Keys that existing collections may still use but the picker no longer offers: they keep showing their icon. */
    private val legacy: Map<String, ImageVector> = mapOf(
        "travel" to Icons.Outlined.Luggage,
        "window" to Icons.Outlined.Window,
        "flag" to Icons.Outlined.Flag,
        "bike" to Icons.Outlined.DirectionsBike,
        "money" to Icons.Outlined.Payments,
        "music" to Icons.Outlined.LibraryMusic,
        "film" to Icons.Outlined.Movie,
        "partner" to Icons.Outlined.People,
        "pin" to Icons.Outlined.Place,
        "leaf" to Icons.Outlined.Eco,
        "coffee" to Icons.Outlined.Coffee,
    )

    private val byKey = all.toMap() + legacy

    fun get(key: String): ImageVector = byKey[key] ?: byKey.getValue(DEFAULT_KEY)

    /** True when [key] sits in the part of the list that the picker hides until expanded. */
    fun isHiddenWhenCollapsed(key: String): Boolean = all.indexOfFirst { it.first == key } >= COLLAPSED_COUNT
}
