package com.lockling.app

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.animation.ValueAnimator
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
import android.text.InputFilter
import android.text.InputType
import android.text.format.DateFormat
import android.text.method.LinkMovementMethod
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

private val LENGTHS = listOf(5, 10, 15, 20, 25, 30, 45, 60, 90, 120, 180)
private val LIMITS = listOf(5, 10, 15, 20, 30, 45, 60, 90, 120)
private const val DAY_MINUTES = 24 * 60
private const val BEDTIME_STEP = 30
private const val MAX_COLUMN = 600
private val COLUMN = listOf(
    R.id.page_title, R.id.score, R.id.switch_look, R.id.speech, R.id.blocking_off, R.id.pomodoro,
    R.id.tasks_title, R.id.no_tasks, R.id.tasks, R.id.add, R.id.cards, R.id.privacy,
)
private const val LINES =
    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
private const val PIN = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD

/** The pages behind the buttons at the bottom. */
private enum class Page(val button: Int) {
    HOME(R.id.page_home), PROGRESS(R.id.page_progress), SETTINGS(R.id.page_settings)
}

class MainActivity : Activity() {
    private var page = Page.HOME
    private val store by lazy { ProgressStore(this) }
    private val consent by lazy { Consent(this) }
    private val extras by lazy { Extras(this) }
    private val look by lazy { Look.current(this) }
    private var progress = Progress()
    private val clock = Handler(Looper.getMainLooper())
    private var shownMs: Long? = null
    private var countUp: ValueAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(look.theme)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.main)

        val root = findViewById<View>(R.id.root)
        root.setBackgroundColor(look.sky[0])
        val scroll = findViewById<View>(R.id.scroll)
        scroll.setBackgroundColor(look.ground)
        val pages = findViewById<View>(R.id.pages)
        pages.setBackgroundColor(look.ground)
        @Suppress("DEPRECATION") // The replacement needs Android 11; this app supports 10.
        root.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, 0)
            pages.setPadding(pages.paddingLeft, pages.paddingTop, pages.paddingRight, insets.systemWindowInsetBottom + dp(10))
            insets
        }
        // Runs again when a phone unfolds, a tablet turns or the window is resized.
        root.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) root.post { fitWidth(right - left) }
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

    /** On wide screens everything stays in a column in the middle, and only the sky fills the width. */
    private fun fitWidth(width: Int) {
        val side = ((width - dp(MAX_COLUMN)) / 2).coerceAtLeast(0)
        for (id in COLUMN) {
            val view = findViewById<View>(id)
            val margins = view.layoutParams as ViewGroup.MarginLayoutParams
            margins.leftMargin = dp(20) + side
            margins.rightMargin = dp(20) + side
            view.layoutParams = margins
        }
        val pages = findViewById<View>(R.id.pages)
        pages.setPadding(dp(14) + side, pages.paddingTop, dp(14) + side, pages.paddingBottom)
        findViewById<SceneView>(R.id.scene).side = side
    }

    override fun onResume() {
        super.onResume()
        PhoneDownActivity.reopen(this)
        progress = store.load()
        TimerAlert.clear(this)
        showBlockingPanel()
        render()
    }

    private fun showPages() {
        for (it in Page.entries) {
            val tab = findViewById<Button>(it.button)
            tab.isSelected = it == page
            button(tab, if (it == page) look.primary else look.quiet) {
                page = it
                render()
                findViewById<View>(R.id.scroll).scrollTo(0, 0)
            }
        }
        val title = findViewById<TextView>(R.id.page_title)
        title.text = findViewById<Button>(page.button).text
        title.visibility = if (page == Page.HOME) View.GONE else View.VISIBLE
        findViewById<View>(R.id.home_top).visibility = if (page == Page.HOME) View.VISIBLE else View.GONE
        findViewById<View>(R.id.privacy).visibility = if (page == Page.SETTINGS) View.VISIBLE else View.GONE
    }

    /** Asks for consent first, then for the permission. "Not now" shrinks the question until it is wanted. */
    private fun showBlockingPanel(declined: Boolean = false) {
        val permitted = getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo.serviceInfo.packageName == packageName }
        val agreed = consent.given
        findViewById<View>(R.id.blocking_off).visibility = if (agreed && permitted) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.disclosure).setText(
            if (declined) R.string.declined else if (agreed && progress.hasBlocked) R.string.switched_off else R.string.disclosure,
        )

        // Leaves room to see the answers together with the question.
        for (it in Page.entries) findViewById<View>(it.button).visibility = if (agreed || declined) View.VISIBLE else View.GONE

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

        showPages()
        showBalance()
        findViewById<TextView>(R.id.speech).setText(
            when {
                ready -> R.string.guard_ready
                running -> R.string.guard_working
                progress.isBedtime() -> R.string.guard_bedtime
                progress.rest.isRunning(now) -> R.string.guard_resting
                progress.reelMs > 0 -> R.string.guard_balance
                progress.dailyLimit > 0 -> R.string.guard_limit
                else -> R.string.guard_idle
            },
        )
        findViewById<SceneView>(R.id.scene).mood =
            if (ready) Mood.HAPPY else if (running) Mood.WATCHING else Mood.ASLEEP
        // With a daily limit there is nothing to earn, so the work part of the screen goes away.
        val earning = progress.dailyLimit == 0 && page == Page.HOME
        for (id in listOf(R.id.pomodoro, R.id.tasks_title, R.id.tasks, R.id.add)) {
            findViewById<View>(id).visibility = if (earning) View.VISIBLE else View.GONE
        }
        findViewById<View>(R.id.no_tasks).visibility =
            if (earning && progress.tasks.isEmpty()) View.VISIBLE else View.GONE

        val pomodoro = findViewById<ViewGroup>(R.id.pomodoro)
        pomodoro.removeAllViews()
        pomodoro.addView(taskRow(progress.pomodoro, now, running, pomodoro))

        val list = findViewById<LinearLayout>(R.id.tasks)
        list.removeAllViews()
        for (task in progress.tasks) list.addView(taskRow(task, now, running, list))

        val cards = findViewById<LinearLayout>(R.id.cards)
        cards.removeAllViews()
        when (page) {
            Page.HOME -> {
                addPhoneDownCard(cards, running)
                addUnlockCard(cards)
            }
            Page.PROGRESS -> {
                addVillageCard(cards)
                addRecapCard(cards)
                addCravingCard(cards)
            }
            Page.SETTINGS -> {
                addBedtimeCard(cards)
                addLimitCard(cards)
                addQuestsCard(cards)
                addNoteCard(cards)
                addAskCard(cards)
                addBuddyCard(cards)
            }
        }
    }

    private fun addPhoneDownCard(cards: ViewGroup, running: Boolean) {
        if (PhoneDownActivity.sensor(this) == null) return
        val detail = if (progress.dailyLimit > 0) R.string.down_detail_limit else R.string.down_detail
        val start = addCard(cards, getString(R.string.down), getString(detail)).findViewById<Button>(R.id.primary)
        // Two timers at once would pay twice for the same minutes.
        start.isEnabled = !running
        action(start, R.string.start) {
            pick(R.string.down, R.string.down_pick, LENGTHS, 25, R.string.start, { getString(R.string.minutes, it) }) {
                PhoneDownActivity.open(this, it)
            }
        }
    }

    private fun addVillageCard(cards: ViewGroup) {
        val things = (progress.grown / POINTS_PER_THING).coerceAtMost(VILLAGE_SIZE)
        val left = POINTS_PER_THING - progress.grown % POINTS_PER_THING
        val next = when (thingAt(things)) {
            Thing.FLOWER -> R.string.next_flower
            Thing.TREE -> R.string.next_tree
            Thing.HOUSE -> R.string.next_house
        }
        val detail = if (things == VILLAGE_SIZE) getString(R.string.village_full) else getString(next, left)
        val village = VillageView(this, null)
        village.things = things
        addPicture(addCard(cards, getString(R.string.village), detail), village)
    }

    private fun addCravingCard(cards: ViewGroup) {
        val hour = progress.cravingHour ?: return
        val card = addCard(cards, getString(R.string.craving), getString(R.string.craving_detail, clockText(hour * 60)))
        val chart = BarsView(this, null)
        chart.showHours(progress.blockHours, hour) { clockText(it * 60) }
        addPicture(card, chart)
        if (progress.bedtime == null) action(card.findViewById(R.id.primary), R.string.craving_bedtime) {
            guarded { showBedtime(start = hour * 60) }
        }
    }

    private fun addQuestsCard(cards: ViewGroup) {
        val quests = extras.quests
        val detail = if (quests.isEmpty()) getString(R.string.quests_none)
        else getString(R.string.quests_detail) + "\n\n" + quests.joinToString("\n")
        val card = addCard(cards, getString(R.string.quests), detail)
        action(card.findViewById(R.id.primary), R.string.change) {
            prompt(R.string.quests, R.string.quests_body, R.string.save, quests.joinToString("\n"), LINES) { text ->
                extras.quests = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
                render()
                null
            }
        }
    }

    private fun addNoteCard(cards: ViewGroup) {
        val note = extras.note
        val detail = if (note.isEmpty()) getString(R.string.note_none) else getString(R.string.note_quote, note)
        val card = addCard(cards, getString(R.string.note), detail)
        action(card.findViewById(R.id.primary), if (note.isEmpty()) R.string.note_write else R.string.change) {
            prompt(R.string.note, R.string.note_body, R.string.save, note, LINES) { text ->
                extras.note = text.trim()
                render()
                null
            }
        }
    }

    private fun addAskCard(cards: ViewGroup) {
        val on = extras.ask
        val card = addCard(cards, getString(R.string.ask_title), getString(if (on) R.string.ask_on else R.string.ask_off))
        action(card.findViewById(R.id.primary), if (on) R.string.turn_off else R.string.turn_on_ask) {
            extras.ask = !on
            render()
        }
    }

    private fun addBuddyCard(cards: ViewGroup) {
        val locked = extras.hasPin
        val detail = if (locked) R.string.buddy_on else R.string.buddy_off
        val card = addCard(cards, getString(R.string.buddy), getString(detail))
        action(card.findViewById(R.id.primary), if (locked) R.string.turn_off else R.string.set) {
            if (locked) guarded {
                extras.removePin()
                render()
            } else showNewPin()
        }
    }

    private fun showNewPin() = prompt(R.string.buddy, R.string.pin_new, R.string.next, "", PIN) { pin ->
        if (pin.length < 4) R.string.pin_short else {
            prompt(R.string.buddy, R.string.pin_again, R.string.save, "", PIN) { again ->
                if (again != pin) R.string.pin_different else {
                    extras.setPin(pin)
                    render()
                    null
                }
            }
            null
        }
    }

    /** Runs [action] right away, or after the buddy's PIN if there is one. */
    private fun guarded(action: () -> Unit) {
        if (!extras.hasPin) return action()
        prompt(R.string.buddy, R.string.pin_ask, R.string.next, "", PIN) { pin ->
            if (!extras.isPin(pin)) R.string.pin_wrong else {
                action()
                null
            }
        }
    }

    /** Asks for text. [onSave] returns what is wrong with it, or null to close. */
    private fun prompt(title: Int, body: Int, save: Int, old: String, type: Int, onSave: (String) -> Int?) {
        val dialog = dialog(R.layout.prompt)
        dialog.findViewById<TextView>(R.id.title).setText(title)
        dialog.findViewById<TextView>(R.id.body).setText(body)
        val input = dialog.findViewById<EditText>(R.id.name)
        input.background = panel()
        input.inputType = type
        input.typeface = resources.getFont(R.font.pixelify)
        input.filters = arrayOf(InputFilter.LengthFilter(if (type == PIN) 8 else 500))
        input.setText(old)
        val saveButton = dialog.findViewById<Button>(R.id.save)
        saveButton.setText(save)
        button(saveButton, look.primary) {
            val problem = onSave(input.text.toString())
            if (problem == null) dialog.dismiss() else input.error = getString(problem)
        }
        button(dialog.findViewById(R.id.cancel), look.quiet) { dialog.dismiss() }
        dialog.show()
    }

    /** Puts [picture] between the text and the buttons of a card. */
    private fun addPicture(card: View, picture: View) {
        val size = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(130))
        size.topMargin = dp(12)
        (card as ViewGroup).addView(picture, 2, size)
    }

    private fun dp(size: Int) = (size * resources.displayMetrics.density).toInt()

    private fun addUnlockCard(cards: ViewGroup) {
        val asleep = progress.isBedtime()
        val detail = when {
            progress.unlocksLeft <= 0 -> getString(R.string.unlock_none, UNLOCKS_PER_WEEK)
            asleep -> getString(R.string.unlock_bedtime, progress.unlocksLeft)
            else -> getString(R.string.unlock_detail, UNLOCK_MINUTES, progress.unlocksLeft)
        }
        val use = addCard(cards, getString(R.string.unlock), detail).findViewById<Button>(R.id.primary)
        use.isEnabled = progress.unlocksLeft > 0 && !asleep
        action(use, R.string.unlock_use) { showUnlock() }
    }

    private fun addRecapCard(cards: ViewGroup) {
        val week = progress.thisWeek
        val last = progress.lastWeek
        val card = layoutInflater.inflate(R.layout.week, cards, false)
        card.background = panel()
        card.findViewById<TextView>(R.id.total).text =
            if (last == Week()) getString(R.string.week_total, week.watchedMs / 60_000)
            else getString(R.string.week_totals, week.watchedMs / 60_000, last.watchedMs / 60_000)
        card.findViewById<BarsView>(R.id.chart).showWeek(week.days, progress.weekday)
        card.findViewById<TextView>(R.id.finished).text = getString(R.string.week_finished, week.finished)
        card.findViewById<TextView>(R.id.blocks).text = getString(R.string.week_blocks, week.blocks)
        cards.addView(card)
    }

    private fun addBedtimeCard(cards: ViewGroup) {
        val bedtime = progress.bedtime
        val detail = if (bedtime == null) getString(R.string.bedtime_off)
        else getString(R.string.bedtime_on, clockText(bedtime.start), clockText(bedtime.end))
        val card = addCard(cards, getString(R.string.bedtime), detail)
        action(card.findViewById(R.id.primary), if (bedtime == null) R.string.set else R.string.change) {
            guarded { showBedtime() }
        }
        if (bedtime != null) action(card.findViewById(R.id.secondary), R.string.turn_off) {
            guarded { change { it.copy(bedtime = null) } }
        }
    }

    private fun addLimitCard(cards: ViewGroup) {
        val limit = progress.dailyLimit
        val detail = if (limit == 0) getString(R.string.limit_off) else getString(R.string.limit_on, limit)
        val card = addCard(cards, getString(R.string.limit), detail)
        action(card.findViewById(R.id.primary), if (limit == 0) R.string.set else R.string.change) {
            guarded { showLimit() }
        }
        if (limit > 0) action(card.findViewById(R.id.secondary), R.string.turn_off) {
            guarded { change { it.limitTo(0) } }
        }
    }

    /** A card without buttons; [action] turns on the ones it needs. */
    private fun addCard(cards: ViewGroup, name: String, detail: String): View {
        val card = layoutInflater.inflate(R.layout.task, cards, false)
        card.background = panel()
        card.findViewById<TextView>(R.id.name).text = name
        card.findViewById<TextView>(R.id.detail).text = detail
        for (id in listOf(R.id.bar, R.id.primary, R.id.secondary)) card.findViewById<View>(id).visibility = View.GONE
        cards.addView(card)
        return card
    }

    private fun action(view: Button, label: Int, onClick: () -> Unit) {
        view.visibility = View.VISIBLE
        view.setText(label)
        button(view, look.quiet, onClick)
    }

    private fun clockText(minute: Int): String {
        val time = Calendar.getInstance()
        time.set(Calendar.HOUR_OF_DAY, minute / 60)
        time.set(Calendar.MINUTE, minute % 60)
        return DateFormat.getTimeFormat(this).format(time.time)
    }

    private fun showBedtime(start: Int = 23 * 60) {
        val old = progress.bedtime ?: Bedtime(start, end = 7 * 60)
        val starts = List(DAY_MINUTES / BEDTIME_STEP) { it * BEDTIME_STEP }
        pick(R.string.bedtime_start, R.string.bedtime_start_body, starts, old.start, R.string.next, ::clockText) { start ->
            // Every time except the start itself, beginning right after it.
            val ends = List(starts.size - 1) { (start + (it + 1) * BEDTIME_STEP) % DAY_MINUTES }
            pick(R.string.bedtime_end, R.string.bedtime_end_body, ends, old.end, R.string.save, ::clockText) { end ->
                change { it.copy(bedtime = Bedtime(start, end)) }
            }
        }
    }

    private fun showLimit() = pick(
        R.string.limit_title, R.string.limit_body, LIMITS, progress.dailyLimit.takeIf { it > 0 } ?: 20, R.string.save,
        { getString(R.string.minutes, it) },
    ) { minutes ->
        change { it.limitTo(minutes) }
        findViewById<View>(R.id.scroll).scrollTo(0, 0)
    }

    /** Asks for one of [options] with the - and + buttons. */
    private fun pick(
        title: Int, body: Int, options: List<Int>, selected: Int, save: Int, text: (Int) -> String, onPick: (Int) -> Unit,
    ) {
        val dialog = dialog(R.layout.pick)
        dialog.findViewById<TextView>(R.id.title).setText(title)
        dialog.findViewById<TextView>(R.id.body).setText(body)
        val choice = stepper(dialog, options, selected, text)
        val saveButton = dialog.findViewById<Button>(R.id.save)
        saveButton.setText(save)
        button(saveButton, look.primary) {
            dialog.dismiss()
            onPick(choice())
        }
        button(dialog.findViewById(R.id.cancel), look.quiet) { dialog.dismiss() }
        dialog.show()
    }

    /** Sets up the - and + buttons and returns how to read the current choice. */
    private fun stepper(dialog: Dialog, options: List<Int>, selected: Int, text: (Int) -> String): () -> Int {
        val less = dialog.findViewById<Button>(R.id.less)
        val more = dialog.findViewById<Button>(R.id.more)
        var index = options.indexOf(selected).coerceAtLeast(0)
        fun show(new: Int) {
            index = new
            dialog.findViewById<TextView>(R.id.minutes).text = text(options[index])
            less.isEnabled = index > 0
            more.isEnabled = index < options.lastIndex
        }
        button(less, look.secondary) { show(index - 1) }
        button(more, look.secondary) { show(index + 1) }
        show(index)
        return { options[index] }
    }

    /** New minutes count up instead of just appearing. */
    private fun showBalance() {
        val balance = findViewById<TextView>(R.id.balance)
        countUp?.cancel()
        val from = shownMs
        shownMs = progress.reelMs
        balance.text = balanceText(progress.reelMs)
        if (from == null || from >= progress.reelMs || !ValueAnimator.areAnimatorsEnabled()) return
        countUp = ValueAnimator.ofFloat(from.toFloat(), progress.reelMs.toFloat()).apply {
            duration = 900
            addUpdateListener { balance.text = balanceText((it.animatedValue as Float).toLong()) }
            start()
        }
    }

    private fun balanceText(ms: Long): String {
        val seconds = (ms + 999) / 1000
        return if (seconds % 60 == 0L) getString(R.string.balance, seconds / 60)
        else getString(R.string.balance_part, seconds / 60, seconds % 60)
    }

    private fun taskRow(task: Task, now: Long, anyRunning: Boolean, parent: ViewGroup): View {
        val row = layoutInflater.inflate(R.layout.task, parent, false)
        row.background = panel()
        val isPomodoro = task.id == POMODORO_ID
        row.findViewById<TextView>(R.id.name).text = if (isPomodoro) getString(R.string.pomodoro) else task.name
        val detail = row.findViewById<TextView>(R.id.detail)
        val deal = when {
            isPomodoro -> R.string.pomodoro_deal
            task.doneToday -> R.string.done_today_detail
            task.daily -> R.string.daily_deal
            else -> R.string.deal
        }
        detail.text = getString(deal, task.minutes, task.reward)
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
                primary.setText(if (task.doneToday) R.string.done_today else R.string.start)
                primary.isEnabled = !anyRunning && !task.doneToday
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
        val length = stepper(dialog, LENGTHS, 25) { minutes ->
            dialog.findViewById<TextView>(R.id.deal).text =
                getString(R.string.deal, minutes, Task(0, "", minutes).reward)
            getString(R.string.minutes, minutes)
        }
        name.background = panel()
        button(dialog.findViewById(R.id.save), look.primary) {
            val text = name.text.toString().trim()
            if (text.isEmpty()) {
                name.error = getString(R.string.what_missing)
                name.requestFocus()
            } else {
                val daily = dialog.findViewById<CheckBox>(R.id.daily).isChecked
                change { it.add(Task(System.currentTimeMillis(), text, length(), daily = daily)) }
                dialog.dismiss()
            }
        }
        button(dialog.findViewById(R.id.cancel), look.quiet) { dialog.dismiss() }
        dialog.show()
    }

    private fun showStopTask(task: Task) = confirm(
        getString(R.string.stop_title), getString(R.string.stop_body),
        no = getString(R.string.keep_going), yes = getString(R.string.stop),
    ) { change { it.stop(task.id) } }

    private fun showUnlock() = confirm(
        getString(R.string.unlock_title),
        (if (extras.note.isEmpty()) "" else getString(R.string.note_past, extras.note) + "\n\n") +
            getString(R.string.unlock_body, UNLOCKS_PER_WEEK, UNLOCK_MINUTES),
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
            (resources.displayMetrics.widthPixels * 0.92).toInt().coerceAtMost(dp(MAX_DIALOG)),
            WindowManager.LayoutParams.WRAP_CONTENT,
        )
    }

    private fun panel() = PixelBox(this, look.panel, raised = false)

    private fun button(view: Button, color: Int, onClick: () -> Unit) {
        view.background = PixelBox(this, color, raised = true)
        view.setOnClickListener { onClick() }
    }
}
