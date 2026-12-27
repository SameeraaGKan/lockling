package com.lockling.app

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.Button
import android.widget.TextView

private const val QUEST_MS = 15_000L
private const val BREATH_MS = 4000L

/** The padlock guard on top of other apps. The Accessibility permission allows this, so it needs no other one. */
class Popup(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private val clock = Handler(Looper.getMainLooper())
    private var view: View? = null

    /** True while the question is up, so nothing is charged for reels nobody can see. */
    var asking = false
        private set

    fun close() {
        clock.removeCallbacksAndMessages(null)
        view?.let(windows::removeView)
        view = null
        asking = false
    }

    fun quest(quest: String, onAccept: () -> Unit) {
        val popup = open(service.getString(R.string.quest_title), quest, full = false)
        popup.findViewById<SceneView>(R.id.guard).mood = Mood.WATCHING
        button(popup, R.id.first, R.string.quest_yes, main = true, onAccept)
        button(popup, R.id.second, R.string.quest_no, main = false) {}
        clock.postDelayed(::close, QUEST_MS)
    }

    /** Covers the reels for one slow breath, then asks. */
    fun ask(onStay: () -> Unit, onLeave: () -> Unit) {
        val popup = open(service.getString(R.string.ask_breathe), service.getString(R.string.ask_breathe_body), full = true)
        asking = true
        clock.postDelayed({
            popup.findViewById<TextView>(R.id.title).setText(R.string.ask_title)
            popup.findViewById<TextView>(R.id.body).setText(R.string.ask_body)
            popup.findViewById<SceneView>(R.id.guard).mood = Mood.WATCHING
            button(popup, R.id.first, R.string.ask_nothing, main = true, onLeave)
            button(popup, R.id.second, R.string.ask_specific, main = false, onStay)
            button(popup, R.id.third, R.string.ask_break, main = false, onStay)
        }, BREATH_MS)
    }

    /** The guard strolls past once. Touches go through to the app below. */
    fun lastMinute() {
        val popup = open(service.getString(R.string.last_minute), null, full = false, touchable = false)
        popup.findViewById<SceneView>(R.id.guard).walkStart = SystemClock.uptimeMillis()
        clock.postDelayed(::close, WALK_MS)
    }

    private fun open(title: String, body: String?, full: Boolean, touchable: Boolean = true): View {
        close()
        val look = Look.current(service)
        val popup = LayoutInflater.from(ContextThemeWrapper(service, look.theme)).inflate(R.layout.popup, null)
        if (full) popup.setBackgroundColor(look.ground)
        val screen = service.resources.displayMetrics
        val widest = (MAX_DIALOG * screen.density).toInt()
        if (screen.widthPixels > widest) popup.findViewById<View>(R.id.panel).layoutParams.width = widest
        if (touchable && service.resources.configuration.screenHeightDp < SHORT_SCREEN) {
            popup.findViewById<View>(R.id.guard).visibility = View.GONE
        }
        popup.findViewById<SceneView>(R.id.guard).alone = true
        popup.findViewById<View>(R.id.panel).background = PixelBox(service, look.panel, raised = false)
        popup.findViewById<TextView>(R.id.title).text = title
        val text = popup.findViewById<TextView>(R.id.body)
        text.text = body
        if (body == null) text.visibility = View.GONE
        // Not focusable, so Back still reaches the app below.
        val flags = LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            if (touchable) 0 else LayoutParams.FLAG_NOT_TOUCHABLE
        val params = LayoutParams(
            LayoutParams.MATCH_PARENT, if (full) LayoutParams.MATCH_PARENT else LayoutParams.WRAP_CONTENT,
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT,
        )
        params.gravity = Gravity.BOTTOM
        windows.addView(popup, params)
        view = popup
        return popup
    }

    private fun button(popup: View, id: Int, label: Int, main: Boolean, onClick: () -> Unit) {
        val look = Look.current(service)
        val button = popup.findViewById<Button>(id)
        button.setText(label)
        button.background = PixelBox(service, if (main) look.primary else look.quiet, raised = true)
        button.visibility = View.VISIBLE
        button.setOnClickListener {
            close()
            onClick()
        }
    }
}
