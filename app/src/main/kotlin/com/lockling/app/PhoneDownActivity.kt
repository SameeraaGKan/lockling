package com.lockling.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.RingtoneManager
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView

/** Counts down only while the phone lies on its face. */
class DownTimer(var leftMs: Long) {
    private var downAt: Long? = null

    fun update(down: Boolean, now: Long) {
        downAt?.let { if (down) leftMs = (leftMs - (now - it)).coerceAtLeast(0) }
        downAt = if (down) now else null
    }
}

/**
 * Stays open and dark during the session, because Android gives no motion updates to apps in the background.
 * Leaving it pauses the session too, but videos stay blocked until it is finished or given up.
 */
class PhoneDownActivity : Activity(), SensorEventListener {
    private val minutes by lazy { intent.getIntExtra(MINUTES, 25) }
    // shortcut: kept in memory only, so a session is lost if Android closes the app halfway.
    private val timer by lazy { DownTimer(minutes * 60_000L) }
    private val sensors by lazy { getSystemService(SensorManager::class.java) }
    private var finished = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.phone_down)
        session = timer
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        findViewById<SceneView>(R.id.guard).alone = true
        val stop = findViewById<Button>(R.id.stop)
        stop.background = PixelBox(this, Look.current(this).quiet, raised = true)
        stop.setOnClickListener { finish() }
        show(down = false)
    }

    override fun onResume() {
        super.onResume()
        if (!finished) sensors.registerListener(this, sensor(this), SensorManager.SENSOR_DELAY_NORMAL)
    }

    override fun onPause() {
        super.onPause()
        sensors.unregisterListener(this)
        timer.update(down = false, now = SystemClock.elapsedRealtime())
        if (isFinishing) endSession()
    }

    /** Also runs when the app is swiped away, so nobody stays blocked by a session that is gone. */
    override fun onDestroy() {
        super.onDestroy()
        endSession()
    }

    /** Android can close an old screen after a new one opened, so only this screen's own session ends. */
    private fun endSession() {
        if (session === timer) session = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        // Gravity pulls at about 9.8, and points out of the screen when the phone is on its face.
        val down = event.values[2] < -8
        timer.update(down, SystemClock.elapsedRealtime())
        if (timer.leftMs == 0L) complete() else show(down)
    }

    private fun complete() {
        if (finished) return
        finished = true
        endSession()
        sensors.unregisterListener(this)
        val store = ProgressStore(this)
        store.save(store.load().focused(minutes))
        RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        show(down = false)
    }

    private fun show(down: Boolean) {
        val seconds = (timer.leftMs + 999) / 1000
        findViewById<TextView>(R.id.time).text = getString(R.string.balance_part, seconds / 60, seconds % 60)
        findViewById<TextView>(R.id.hint).setText(
            when {
                finished -> R.string.down_done
                timer.leftMs == minutes * 60_000L -> R.string.down_start
                else -> R.string.down_paused
            },
        )
        findViewById<View>(R.id.guard).visibility =
            if (resources.configuration.screenHeightDp < SHORT_SCREEN) View.GONE else View.VISIBLE
        findViewById<SceneView>(R.id.guard).mood = if (finished) Mood.HAPPY else if (down) Mood.ASLEEP else Mood.WATCHING
        val stop = findViewById<Button>(R.id.stop)
        stop.setText(if (finished) R.string.close else R.string.down_stop)
        // The table could press it.
        stop.visibility = if (down) View.INVISIBLE else View.VISIBLE
        val brightness = if (down) 0f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (window.attributes.screenBrightness != brightness) {
            window.attributes = window.attributes.apply { screenBrightness = brightness }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    companion object {
        private const val MINUTES = "minutes"
        private var session: DownTimer? = null

        /** True from start until finished or given up, also while paused. */
        val inSession get() = session != null

        /** Null on the rare phone that cannot tell which way is down. */
        fun sensor(context: Context): Sensor? =
            context.getSystemService(SensorManager::class.java).getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        /** Videos stay blocked during a session, so there must always be a way back to finish it or give up. */
        fun reopen(context: Context) {
            if (inSession) context.startActivity(
                Intent(context, PhoneDownActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            )
        }

        fun open(context: Context, minutes: Int) =
            context.startActivity(Intent(context, PhoneDownActivity::class.java).putExtra(MINUTES, minutes))
    }
}
