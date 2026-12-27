package com.reelblocker.app

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Html
import android.text.method.LinkMovementMethod
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

private val LENGTHS = listOf(5, 10, 15, 20, 25, 30, 45, 60, 90, 120, 180)

class MainActivity : Activity() {
    private val store by lazy { ProgressStore(this) }
    private val consent by lazy { Consent(this) }
    private val look by lazy { Look.current(this) }
    private var progress = Progress()
    private val clock = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(look.theme)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.main)

        val root = findViewById<View>(R.id.root)
        root.setBackgroundColor(look.sky[0])
        val scroll = findViewById<View>(R.id.scroll)
        scroll.setBackgroundColor(look.ground)
        @Suppress("DEPRECATION") // The replacement needs Android 11; this app supports 10.
        root.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, 0)
            scroll.setPadding(0, 0, 0, insets.systemWindowInsetBottom)
            insets
        }
        button(findViewById(R.id.switch_look), look.quiet) {
            look.next().save(this)
            recreate()
        }
        findViewById<View>(R.id.speech).background = panel()
        findViewById<View>(R.id.blocking_off).background = panel()
        button(findViewById(R.id.add), look.primary) { showAddTask() }
        button(findViewById(R.id.privacy), look.quiet) { showPrivacy() }
    }

    override fun onResume() {
        super.onResume()
        progress = store.load()
        TimerAlert.clear(this)
        showBlockingPanel()
        render()
    }

    /** Asks for consent first, then for the permission. "Not now" shrinks the question until it is wanted. */
    private fun showBlockingPanel(declined: Boolean = false) {
        val permitted = getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo.serviceInfo.packageName == packageName }
        val agreed = consent.given
        findViewById<View>(R.id.blocking_off).visibility = if (agreed && permitted) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.disclosure).setText(if (declined) R.string.declined else R.string.disclosure)

        val yes = findViewById<Button>(R.id.blocking_yes)
        yes.setText(if (declined) R.string.turn_on else if (agreed) R.string.open_settings else R.string.agree)
        button(yes, look.primary) {
            if (!declined) {
                consent.give()
                if (!permitted) startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            showBlockingPanel()
        }
        val no = findViewById<Button>(R.id.blocking_no)
        no.visibility = if (agreed || declined) View.GONE else View.VISIBLE
        button(no, look.quiet) { showBlockingPanel(declined = true) }
    }

    override fun onPause() {
        super.onPause()
        clock.removeCallbacksAndMessages(null)
    }

    private fun change(update: (Progress) -> Progress) {
        progress = update(store.load())
        store.save(progress)
        TimerAlert.schedule(this, progress)
        TimerAlert.clear(this)
        render()
    }

    private fun render() {
        clock.removeCallbacksAndMessages(null)
        val now = System.currentTimeMillis()
        val running = progress.anyRunning(now)
        val ready = progress.anyReady(now)

        findViewById<TextView>(R.id.balance).text = balanceText()
        findViewById<TextView>(R.id.speech).setText(
            when {
                ready -> R.string.guard_ready
                running -> R.string.guard_working
                progress.rest.isRunning(now) -> R.string.guard_resting
                progress.reelMs > 0 -> R.string.guard_balance
                else -> R.string.guard_idle
            },
        )
        findViewById<SceneView>(R.id.scene).mood =
            if (ready) Mood.HAPPY else if (running) Mood.WATCHING else Mood.ASLEEP
        findViewById<View>(R.id.no_tasks).visibility = if (progress.tasks.isEmpty()) View.VISIBLE else View.GONE

        val pomodoro = findViewById<ViewGroup>(R.id.pomodoro)
        pomodoro.removeAllViews()
        pomodoro.addView(taskRow(progress.pomodoro, now, running, pomodoro))

        val list = findViewById<LinearLayout>(R.id.tasks)
        list.removeAllViews()
        for (task in progress.tasks) list.addView(taskRow(task, now, running, list))

        val unlock = findViewById<ViewGroup>(R.id.unlock)
        unlock.removeAllViews()
        unlock.addView(unlockRow(unlock))
    }

    private fun unlockRow(parent: ViewGroup): View {
        val row = layoutInflater.inflate(R.layout.task, parent, false)
        row.background = panel()
        row.findViewById<TextView>(R.id.name).setText(R.string.unlock)
        row.findViewById<TextView>(R.id.detail).text =
            if (progress.unlocksLeft > 0) getString(R.string.unlock_detail, UNLOCK_MINUTES, progress.unlocksLeft)
            else getString(R.string.unlock_none, UNLOCKS_PER_WEEK)
        row.findViewById<View>(R.id.bar).visibility = View.GONE
        row.findViewById<View>(R.id.secondary).visibility = View.GONE
        val use = row.findViewById<Button>(R.id.primary)
        use.setText(R.string.unlock_use)
        use.isEnabled = progress.unlocksLeft > 0
        button(use, look.quiet) { showUnlock() }
        return row
    }

    private fun balanceText(): String {
        val seconds = (progress.reelMs + 999) / 1000
        return if (seconds % 60 == 0L) getString(R.string.balance, seconds / 60)
        else getString(R.string.balance_part, seconds / 60, seconds % 60)
    }

    private fun taskRow(task: Task, now: Long, anyRunning: Boolean, parent: ViewGroup): View {
        val row = layoutInflater.inflate(R.layout.task, parent, false)
        row.background = panel()
        val isPomodoro = task.id == POMODORO_ID
        row.findViewById<TextView>(R.id.name).text = if (isPomodoro) getString(R.string.pomodoro) else task.name
        val detail = row.findViewById<TextView>(R.id.detail)
        detail.text = getString(if (isPomodoro) R.string.pomodoro_deal else R.string.deal, task.minutes, task.reward)
        val bar = row.findViewById<PixelBar>(R.id.bar)
        val primary = row.findViewById<Button>(R.id.primary)
        val secondary = row.findViewById<Button>(R.id.secondary)
        when {
            task.isReady(now) -> {
                bar.progress = 1f
                secondary.visibility = View.GONE
                primary.text = getString(if (isPomodoro) R.string.collect_pomodoro else R.string.collect, task.reward)
                button(primary, look.reward) {
                    change { it.collect(task.id, System.currentTimeMillis()) }
                    findViewById<View>(R.id.scroll).scrollTo(0, 0)
                    findViewById<SceneView>(R.id.scene).celebrate()
                }
            }
            task.isRunning(now) -> {
                secondary.visibility = View.GONE
                primary.setText(R.string.stop)
                button(primary, look.quiet) { showStopTask(task) }
                tick(task, R.string.time_left, detail, bar)
            }
            isPomodoro && progress.rest.isRunning(now) -> {
                secondary.visibility = View.GONE
                primary.setText(R.string.skip_break)
                button(primary, look.quiet) { change { it.stop(REST_ID) } }
                tick(progress.rest, R.string.break_left, detail, bar)
            }
            else -> {
                bar.visibility = View.GONE
                primary.setText(R.string.start)
                primary.isEnabled = !anyRunning
                button(primary, look.primary) {
                    change { it.start(task.id, System.currentTimeMillis()) }
                    // Does nothing if the user has already answered.
                    if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
                }
                if (isPomodoro) secondary.visibility = View.GONE
                secondary.setText(R.string.delete)
                button(secondary, look.quiet) { change { it.remove(task.id) } }
            }
        }
        return row
    }

    /** Updates only the rows with a timer each second, so the rest of the screen stays still. */
    private fun tick(task: Task, label: Int, detail: TextView, bar: PixelBar) {
        val left = task.remainingMs(System.currentTimeMillis())
        if (left == 0L) {
            // Posted, because this can run while render() is still building the list.
            clock.post { render() }
            return
        }
        val seconds = (left + 999) / 1000
        detail.text = getString(label, seconds / 60, seconds % 60)
        bar.progress = 1f - left.toFloat() / task.lengthMs
        clock.postDelayed({ tick(task, label, detail, bar) }, (left - 1) % 1000 + 1)
    }

    private fun showAddTask() {
        val dialog = dialog(R.layout.add_task)
        val name = dialog.findViewById<EditText>(R.id.name)
        val less = dialog.findViewById<Button>(R.id.less)
        val more = dialog.findViewById<Button>(R.id.more)
        var choice = LENGTHS.indexOf(25)
        fun show(index: Int) {
            choice = index
            val task = Task(0, "", LENGTHS[index])
            dialog.findViewById<TextView>(R.id.minutes).text = getString(R.string.minutes, task.minutes)
            dialog.findViewById<TextView>(R.id.deal).text = getString(R.string.deal, task.minutes, task.reward)
            less.isEnabled = index > 0
            more.isEnabled = index < LENGTHS.lastIndex
        }
        name.background = panel()
        button(less, look.secondary) { show(choice - 1) }
        button(more, look.secondary) { show(choice + 1) }
        button(dialog.findViewById(R.id.save), look.primary) {
            val text = name.text.toString().trim()
            if (text.isEmpty()) {
                name.error = getString(R.string.what_missing)
                name.requestFocus()
            } else {
                change { it.add(Task(System.currentTimeMillis(), text, LENGTHS[choice])) }
                dialog.dismiss()
            }
        }
        button(dialog.findViewById(R.id.cancel), look.quiet) { dialog.dismiss() }
        show(choice)
        dialog.show()
    }

    private fun showStopTask(task: Task) = confirm(
        getString(R.string.stop_title), getString(R.string.stop_body),
        no = getString(R.string.keep_going), yes = getString(R.string.stop),
    ) { change { it.stop(task.id) } }

    private fun showUnlock() = confirm(
        getString(R.string.unlock_title), getString(R.string.unlock_body, UNLOCKS_PER_WEEK, UNLOCK_MINUTES),
        no = getString(R.string.unlock_cancel), yes = getString(R.string.unlock_confirm, UNLOCK_MINUTES),
    ) {
        change { it.unlock() }
        findViewById<View>(R.id.scroll).scrollTo(0, 0)
    }

    private fun showPrivacy() {
        val dialog = dialog(R.layout.privacy)
        // The same file is the public web page, so skip its head: fromHtml would show the title and styles as text.
        val page = assets.open("privacy-policy.html").bufferedReader().use { it.readText() }.substringAfter("<body>")
        val policy = dialog.findViewById<TextView>(R.id.policy)
        policy.text = Html.fromHtml(page, Html.FROM_HTML_MODE_LEGACY)
        policy.setLinkTextColor(policy.textColors)
        policy.movementMethod = LinkMovementMethod.getInstance() // Makes links tappable.
        button(dialog.findViewById(R.id.close), look.quiet) { dialog.dismiss() }
        dialog.show()
    }

    private fun confirm(title: String, body: String, no: String, yes: String, onYes: () -> Unit) {
        val dialog = dialog(R.layout.confirm)
        dialog.findViewById<TextView>(R.id.title).text = title
        dialog.findViewById<TextView>(R.id.body).text = body
        val noButton = dialog.findViewById<Button>(R.id.no)
        noButton.text = no
        button(noButton, look.primary) { dialog.dismiss() }
        val yesButton = dialog.findViewById<Button>(R.id.yes)
        yesButton.text = yes
        button(yesButton, look.quiet) {
            onYes()
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun dialog(layout: Int) = Dialog(this).apply {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(layout)
        findViewById<View>(R.id.panel).background = panel()
        window!!.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window!!.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(), WindowManager.LayoutParams.WRAP_CONTENT,
        )
    }

    private fun panel() = PixelBox(this, look.panel, raised = false)

    private fun button(view: Button, color: Int, onClick: () -> Unit) {
        view.background = PixelBox(this, color, raised = true)
        view.setOnClickListener { onClick() }
    }
}
