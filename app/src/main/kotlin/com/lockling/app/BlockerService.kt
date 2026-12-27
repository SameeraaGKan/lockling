package com.lockling.app

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import java.time.LocalTime

private const val CHECK_EVERY_MS = 1000L
private const val LAST_MINUTE_MS = 60_000L
private const val NEW_VISIT_MS = 5 * 60_000L

class BlockerService : AccessibilityService() {
    private val store by lazy { ProgressStore(this) }
    private val consent by lazy { Consent(this) }
    private val extras by lazy { Extras(this) }
    private val popup by lazy { Popup(this) }
    private val timer = Handler(Looper.getMainLooper())
    private var lastBlock = 0L
    private var lastLogged = emptySet<ScreenNode>()

    /** When reels were last on screen, to ask "What are you here for?" once per visit. */
    private var lastWatched: Long? = null

    /** When reel time was last charged, or null while none is being spent. */
    private var chargedAt: Long? = null

    override fun onServiceConnected() = TimerAlert.schedule(this, store.load())

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // While reel time is being spent the timer checks every second by itself.
        if (consent.given && chargedAt == null) check()
    }

    private fun check() {
        val now = SystemClock.uptimeMillis()
        // Give Back time to finish, or a second press could close the whole app.
        if (now - lastBlock < CHECK_EVERY_MS) return
        timer.removeCallbacksAndMessages(null)

        val before = store.load()
        val focusing = before.anyRunning(System.currentTimeMillis()) || PhoneDownActivity.inSession
        val video = findVideo { isReelsScreen(it) || focusing && isLongVideo(it) }
        if (video == null) {
            chargedAt = null
            if (popup.asking) popup.close()
            return
        }
        if (popup.asking) {
            timer.postDelayed(::check, CHECK_EVERY_MS)
            return
        }
        val message = when {
            focusing -> R.string.blocked_focus
            before.isBedtime() -> R.string.blocked_bedtime
            else -> null
        }
        val newVisit = lastWatched.let { it == null || now - it > NEW_VISIT_MS }
        if (message == null && before.reelMs > 0 && newVisit && extras.ask && video.isFocused) {
            popup.ask(onStay = { lastWatched = SystemClock.uptimeMillis() }, onLeave = ::leave)
            timer.postDelayed(::check, CHECK_EVERY_MS)
            return
        }
        // During a timer or bedtime nothing plays, not even on saved time, so nothing is charged.
        val after = if (message != null) before else before.spend(now - (chargedAt ?: now))
        if (after != before) store.save(after)
        if (message == null && after.reelMs > 0) {
            chargedAt = now
            lastWatched = now
            if (before.reelMs > LAST_MINUTE_MS && after.reelMs <= LAST_MINUTE_MS) popup.lastMinute()
        } else {
            chargedAt = null
            block(video, now, quest = message == null, message ?: if (after.dailyLimit > 0) R.string.blocked_limit else R.string.blocked)
        }
        // Also after a block, in case Back did not leave the reels.
        timer.postDelayed(::check, CHECK_EVERY_MS)
    }

    /** Closes reels because the user chose to, so it does not count as a block. */
    private fun leave() {
        findVideo(::isReelsScreen)?.let(::close)
        lastBlock = SystemClock.uptimeMillis()
    }

    private fun block(video: AccessibilityWindowInfo, now: Long, quest: Boolean, message: Int) {
        if (!close(video)) return
        lastBlock = now
        store.save(store.load().blocked(LocalTime.now().hour))
        val idea = if (quest) extras.quests.randomOrNull() else null
        if (idea == null) Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        else popup.quest(idea) { store.save(store.load().questDone()) }
    }

    private fun close(video: AccessibilityWindowInfo): Boolean {
        val closeMiniPlayer = video.root?.findAccessibilityNodeInfosByViewId(CLOSE_MINI_PLAYER)
            ?.firstOrNull { it.isVisibleToUser }
        // Back goes to the app in front, so it only works if that is the one showing the video.
        return when {
            video.isInPictureInPictureMode ->
                video.root?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_DISMISS.id) == true
            closeMiniPlayer != null -> closeMiniPlayer.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            video.isFocused -> performGlobalAction(GLOBAL_ACTION_BACK)
            else -> performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    /** The window showing a video that [matches], which can also be a small floating one or half of a split screen. */
    private fun findVideo(matches: (List<ScreenNode>) -> Boolean): AccessibilityWindowInfo? {
        if (!getSystemService(PowerManager::class.java).isInteractive) return null
        val watched = serviceInfo.packageNames
        return windows.firstOrNull { window ->
            // Other apps: only their name is checked. Without prefetching, none of their content reaches us.
            val top = if (Build.VERSION.SDK_INT >= 33) window.getRoot(0) else window.root
            val root = top?.takeIf { it.packageName?.toString() in watched } ?: return@firstOrNull false
            val nodes = mutableListOf<ScreenNode>()
            collect(root, nodes)
            if (BuildConfig.DEBUG) logCandidates(nodes)
            matches(nodes)
        }
    }

    private fun collect(node: AccessibilityNodeInfo, out: MutableList<ScreenNode>) {
        if (!node.isVisibleToUser) return
        node.viewIdResourceName?.let { out += ScreenNode(it, node.isSelected) }
        for (i in 0 until node.childCount) node.getChild(i)?.let { collect(it, out) }
    }

    /** Test builds only: logs element names (never text) so the detector can be fixed after an app update. */
    private fun logCandidates(nodes: List<ScreenNode>) {
        val found = nodes.filter { n -> listOf("clips", "reel", "shorts", "watch_player").any { it in n.id } }.toSet()
        if (found != lastLogged) Log.d("Lockling", found.joinToString())
        lastLogged = found
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        timer.removeCallbacksAndMessages(null)
        popup.close()
        super.onDestroy()
    }
}
