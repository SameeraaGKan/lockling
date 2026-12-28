package com.lockling.app

private const val WORK_PER_REEL_MINUTE = 5
private const val MS_PER_MINUTE = 60_000L

const val UNLOCKS_PER_WEEK = 2
const val UNLOCK_MINUTES = 5

/** Points a side quest adds to the village. A minute of focus adds one. */
const val QUEST_POINTS = 5

// Tasks the user adds use the time they were made as their id, so these never clash.
const val POMODORO_ID = 0L
const val REST_ID = -1L

// shortcut: uses the phone's clock, so changing the time skips the wait; fine while the app trusts the user.
data class Task(
    val id: Long, val name: String, val minutes: Int, val startedAt: Long? = null,
    /** Comes back every day instead of disappearing once it is done. */
    val daily: Boolean = false, val doneToday: Boolean = false,
) {
    /** Minutes of reels this earns. */
    val reward get() = minutes / WORK_PER_REEL_MINUTE
    val lengthMs get() = minutes * MS_PER_MINUTE
    val endsAt get() = startedAt?.plus(lengthMs)

    fun remainingMs(now: Long): Long =
        if (startedAt == null) lengthMs else (startedAt + lengthMs - now).coerceIn(0, lengthMs)

    fun isReady(now: Long) = startedAt != null && remainingMs(now) == 0L
    fun isRunning(now: Long) = startedAt != null && !isReady(now)
}

/** What happened in one week, for the recap. [days] is the reel time watched each day, Monday first. */
data class Week(val days: List<Long> = List(7) { 0L }, val finished: Int = 0, val blocks: Int = 0) {
    val watchedMs get() = days.sum()
}

/** When reels stay blocked no matter what, in minutes after midnight. Can run past midnight. */
data class Bedtime(val start: Int, val end: Int) {
    fun contains(minute: Int) = if (start < end) minute in start until end else minute >= start || minute < end
}

data class Progress(
    val tasks: List<Task> = emptyList(),
    /** Reel time left, earned on [day] (counted in days since 1970). */
    val reelMs: Long = 0,
    val day: Long = 0,
    /** Emergency unlocks used in the week of [day]. */
    val unlocksUsed: Int = 0,
    val pomodoro: Task = Task(POMODORO_ID, "", 25),
    /** The break after a Pomodoro. It earns nothing, and other work can run during it. */
    val rest: Task = Task(REST_ID, "", 5),
    val thisWeek: Week = Week(),
    val lastWeek: Week = Week(),
    val bedtime: Bedtime? = null,
    /** Minutes of reels given each day instead of earning them, or 0 to earn them. */
    val dailyLimit: Int = 0,
    /** Everything the village has grown from. It never goes down. */
    val grown: Int = 0,
    /** How often something was blocked in each hour of the day. */
    val blockHours: List<Int> = List(24) { 0 },
) {
    val unlocksLeft get() = UNLOCKS_PER_WEEK - unlocksUsed

    /** Reel time only lasts until midnight, and unlocks come back every Monday. */
    fun on(today: Long): Progress {
        if (today == day) return this
        val newDay = copy(
            day = today, reelMs = dailyLimit * MS_PER_MINUTE,
            tasks = tasks.map { it.copy(doneToday = false) },
        )
        val weeks = week(today) - week(day)
        return if (weeks == 0L) newDay else
            // Old habits count less each week, so the craving map follows what you do now.
            newDay.copy(blockHours = blockHours.map { it / 2 }, unlocksUsed = 0, thisWeek = Week(), lastWeek = if (weeks == 1L) thisWeek else Week())
    }

    /** Day 0 (1 January 1970) was a Thursday, so adding 3 makes weeks start on Monday. */
    private fun week(day: Long) = (day + 3) / 7

    /** 0 on Monday to 6 on Sunday. */
    val weekday get() = ((day + 3) % 7).toInt()

    fun unlock() = if (unlocksLeft <= 0) this else
        copy(reelMs = reelMs + UNLOCK_MINUTES * MS_PER_MINUTE, unlocksUsed = unlocksUsed + 1)

    fun spend(ms: Long): Progress {
        val watched = ms.coerceAtMost(reelMs)
        return copy(
            reelMs = reelMs - watched,
            thisWeek = thisWeek.copy(
                days = thisWeek.days.mapIndexed { i, ms -> if (i == weekday) ms + watched else ms },
            ),
        )
    }

    fun blocked(hour: Int) = copy(
        thisWeek = thisWeek.copy(blocks = thisWeek.blocks + 1),
        blockHours = blockHours.mapIndexed { i, n -> if (i == hour) n + 1 else n },
    )

    /** The hour with the most blocks, once there are enough to mean something. */
    val cravingHour get() = if (blockHours.sum() < 5) null else blockHours.indexOf(blockHours.max())

    /** Whether the blocker has ever done anything. If it is off now, someone or something switched it off. */
    val hasBlocked get() = thisWeek.watchedMs > 0 || lastWeek.watchedMs > 0 || blockHours.any { it > 0 }

    fun questDone() = copy(grown = grown + QUEST_POINTS)

    /** Pays for finished work. With a daily limit there are no minutes to earn, only the village grows. */
    fun focused(minutes: Int) = copy(
        reelMs = if (dailyLimit > 0) reelMs else reelMs + minutes / WORK_PER_REEL_MINUTE * MS_PER_MINUTE,
        thisWeek = thisWeek.copy(finished = thisWeek.finished + 1), grown = grown + minutes,
    )

    /** What was watched today counts, so switching back and forth never gives extra time. Timers stop. */
    fun limitTo(minutes: Int) = copy(
        dailyLimit = minutes, reelMs = (minutes * MS_PER_MINUTE - thisWeek.days[weekday]).coerceAtLeast(0),
        tasks = tasks.map { it.copy(startedAt = null) },
        pomodoro = pomodoro.copy(startedAt = null), rest = rest.copy(startedAt = null),
    )

    /** Everything that earns reel time. */
    val work get() = tasks + pomodoro

    fun anyRunning(now: Long) = work.any { it.isRunning(now) }
    fun anyReady(now: Long) = work.any { it.isReady(now) }

    /** The work that finished most recently and is still waiting to be collected. */
    fun lastFinished(now: Long) = work.filter { it.isReady(now) }.maxByOrNull { it.endsAt!! }

    fun add(task: Task) = copy(tasks = tasks + task)

    fun remove(id: Long) = copy(tasks = tasks.filter { it.id != id })

    /** Only one task runs at a time, or the same minutes of work would be paid twice. */
    fun start(id: Long, now: Long) =
        if (anyRunning(now)) this else update(id) { if (it.doneToday) it else it.copy(startedAt = it.startedAt ?: now) }

    fun stop(id: Long) = update(id) { it.copy(startedAt = null) }

    fun collect(id: Long, now: Long): Progress {
        val task = work.find { it.id == id && it.isReady(now) } ?: return this
        val paid = focused(task.minutes)
        return when {
            id == POMODORO_ID -> paid.stop(id).copy(rest = rest.copy(startedAt = now))
            task.daily -> paid.update(id) { it.copy(startedAt = null, doneToday = true) }
            else -> paid.remove(id)
        }
    }

    private fun update(id: Long, change: (Task) -> Task) = when (id) {
        POMODORO_ID -> copy(pomodoro = change(pomodoro))
        REST_ID -> copy(rest = change(rest))
        else -> copy(tasks = tasks.map { if (it.id == id) change(it) else it })
    }
}
