package com.reelblocker.app

/** A visible element on screen. [id] is the full name, like "com.instagram.android:id/clips_tab". */
data class ScreenNode(val id: String, val selected: Boolean)

// These names belong to Instagram and YouTube and can change in any of their updates.
private const val INSTAGRAM_REELS_TAB = "com.instagram.android:id/clips_tab"
private val PLAYER_IDS = setOf(
    "com.instagram.android:id/clips_viewer_view_pager",
    "com.google.android.youtube:id/reel_recycler",
    "com.google.android.youtube:id/reel_player_page_container",
    "com.google.android.youtube:id/reel_progress_bar",
)

/** The normal video player, on its own page or floating over other apps. */
private const val LONG_VIDEO = "com.google.android.youtube:id/watch_player"
/** In the mini player at the bottom of YouTube, the player itself is hidden from us but its close button is not. */
const val CLOSE_MINI_PLAYER = "com.google.android.youtube:id/modern_miniplayer_close"

fun isLongVideo(nodes: List<ScreenNode>): Boolean = nodes.any { it.id == LONG_VIDEO || it.id == CLOSE_MINI_PLAYER }

fun isReelsScreen(nodes: List<ScreenNode>): Boolean = nodes.any {
    // The Reels tab button is visible all over Instagram, so it only counts when selected.
    it.id in PLAYER_IDS || (it.id == INSTAGRAM_REELS_TAB && it.selected)
}
