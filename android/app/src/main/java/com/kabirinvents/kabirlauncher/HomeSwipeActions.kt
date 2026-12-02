package com.kabirinvents.kabirlauncher

internal val homeSwipeActions = setOf("drawer", "search", "none")

internal fun configuredHomeSwipeAction(
    swipeUp: Boolean,
    swipeUpAction: String,
    swipeDownAction: String
): String? {
    val action = if (swipeUp) swipeUpAction else swipeDownAction
    return action.takeIf { it == "drawer" || it == "search" }
}
