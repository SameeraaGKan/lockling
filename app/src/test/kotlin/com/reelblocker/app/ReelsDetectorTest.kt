package com.reelblocker.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelsDetectorTest {
    private fun ig(id: String, selected: Boolean = false) = ScreenNode("com.instagram.android:id/$id", selected)
    private fun yt(id: String) = ScreenNode("com.google.android.youtube:id/$id", false)

    @Test fun blocksReelsAndShorts() {
        assertTrue(isReelsScreen(listOf(ig("feed_tab"), ig("clips_tab", selected = true))))
        assertTrue(isReelsScreen(listOf(ig("clips_viewer_view_pager"))))
        assertTrue(isReelsScreen(listOf(yt("reel_recycler"))))
    }

    @Test fun leavesOtherScreensAlone() {
        assertFalse(isReelsScreen(emptyList()))
        assertFalse(isReelsScreen(listOf(ig("feed_tab", selected = true), ig("clips_tab"))))
        assertFalse(isReelsScreen(listOf(ig("direct_tab", selected = true), ig("clips_tab"))))
        assertFalse(isReelsScreen(listOf(yt("watch_player"), yt("reel_time_bar"))))
    }

    @Test fun tellsLongVideosFromTheRestOfYouTube() {
        assertTrue(isLongVideo(listOf(yt("watch_player"))))
        assertTrue(isLongVideo(listOf(yt("modern_miniplayer_close"))))
        assertFalse(isLongVideo(listOf(yt("reel_time_bar"), yt("results"))))
    }
}
