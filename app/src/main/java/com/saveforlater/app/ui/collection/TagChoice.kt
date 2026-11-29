package com.saveforlater.app.ui.collection

/**
 * Tags for several saves at once. For each tag the user either leaves things as they are (null), gives it to every
 * selected save (true) or takes it away from all of them (false).
 */

/** What the tag will look like on the selection: on all of them, on none, or still only on some. */
internal enum class TagMark { ALL, SOME, NONE }

internal fun tagMark(having: Int, selected: Int, choice: Boolean?): TagMark = when {
    choice == true -> TagMark.ALL
    choice == false -> TagMark.NONE
    having <= 0 -> TagMark.NONE
    having >= selected -> TagMark.ALL
    else -> TagMark.SOME
}

/**
 * The choice after one more tap. A tag on some of the saves goes: all, none, as it was. A tag on all of them or on
 * none goes: the opposite, as it was.
 */
internal fun nextTagChoice(having: Int, selected: Int, choice: Boolean?): Boolean? = when {
    having <= 0 -> if (choice == null) true else null
    having >= selected -> if (choice == null) false else null
    choice == null -> true
    choice -> false
    else -> null
}
