package com.reelblocker.app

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

private const val CHECK_EVERY_MS = 1000L

class BlockerService : AccessibilityService() {
    private val store by lazy { ProgressStore(this) }
    private val consent by lazy { Consent(this) }
    private val timer = Handler(Looper.getMainLooper())
    private var lastBlock = 0L
    private var lastLogged = emptySet<ScreenNode>()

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
        val focusing = before.anyRunning(System.currentTimeMillis())
        val video = findVideo { isReelsScreen(it) || focusing && isLongVideo(it) }
        if (video == null) {
            chargedAt = null
            return
        }
        val message = when {
            focusing -> R.string.blocked_focus
            before.isBedtime() -> R.string.blocked_bedtime
            else -> null
        }
        // During a timer or bedtime nothing plays, not even on saved time, so nothing is charged.
        val after = if (message != null) before else before.spend(now - (chargedAt ?: now))
        if (after != before) store.save(after)
        if (message == null && after.reelMs > 0) {
            chargedAt = now
        } else {
            chargedAt = null
            block(video, now, message ?: if (after.dailyLimit > 0) R.string.blocked_limit else R.string.blocked)
        }
        // Also after a block, in case Back did not leave the reels.
        timer.postDelayed(::check, CHECK_EVERY_MS)
    }

    private fun block(video: AccessibilityWindowInfo, now: Long, message: Int) {
        val closeMiniPlayer = video.root?.findAccessibilityNodeInfosByViewId(CLOSE_MINI_PLAYER)
            ?.firstOrNull { it.isVisibleToUser }
        // Back goes to the app in front, so it only works if that is the one showing the video.
        val closed = when {
            video.isInPictureInPictureMode ->
                video.root?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_DISMISS.id) == true
            closeMiniPlayer != null -> closeMiniPlayer.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            video.isFocused -> performGlobalAction(GLOBAL_ACTION_BACK)
            else -> performGlobalAction(GLOBAL_ACTION_HOME)
        }
        if (!closed) return
        lastBlock = now
        store.save(store.load().blocked())
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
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
        if (found != lastLogged) Log.d("ReelBlocker", found.joinToString())
        lastLogged = found
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        timer.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
