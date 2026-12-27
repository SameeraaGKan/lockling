package com.reelblocker.app

private const val WORK_PER_REEL_MINUTE = 5
private const val MS_PER_MINUTE = 60_000L

const val UNLOCKS_PER_WEEK = 2
const val UNLOCK_MINUTES = 5

// Tasks the user adds use the time they were made as their id, so these never clash.
const val POMODORO_ID = 0L
const val REST_ID = -1L

// shortcut: uses the phone's clock, so changing the time skips the wait; fine while the app trusts the user.
data class Task(val id: Long, val name: String, val minutes: Int, val startedAt: Long? = null) {
    /** Minutes of reels this earns. */
    val reward get() = minutes / WORK_PER_REEL_MINUTE
    val lengthMs get() = minutes * MS_PER_MINUTE
    val endsAt get() = startedAt?.plus(lengthMs)

    fun remainingMs(now: Long): Long =
        if (startedAt == null) lengthMs else (startedAt + lengthMs - now).coerceIn(0, lengthMs)

    fun isReady(now: Long) = startedAt != null && remainingMs(now) == 0L
    fun isRunning(now: Long) = startedAt != null && !isReady(now)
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
) {
    val unlocksLeft get() = UNLOCKS_PER_WEEK - unlocksUsed

    /** Reel time only lasts until midnight, and unlocks come back every Monday. */
    fun on(today: Long) = if (today == day) this else copy(
        day = today, reelMs = 0, unlocksUsed = if (week(today) == week(day)) unlocksUsed else 0,
    )

    /** Day 0 (1 January 1970) was a Thursday, so adding 3 makes weeks start on Monday. */
    private fun week(day: Long) = (day + 3) / 7

    fun unlock() = if (unlocksLeft <= 0) this else
        copy(reelMs = reelMs + UNLOCK_MINUTES * MS_PER_MINUTE, unlocksUsed = unlocksUsed + 1)

    fun spend(ms: Long) = copy(reelMs = (reelMs - ms).coerceAtLeast(0))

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
        if (anyRunning(now)) this else update(id) { it.copy(startedAt = it.startedAt ?: now) }

    fun stop(id: Long) = update(id) { it.copy(startedAt = null) }

    fun collect(id: Long, now: Long): Progress {
        val task = work.find { it.id == id && it.isReady(now) } ?: return this
        val paid = copy(reelMs = reelMs + task.reward * MS_PER_MINUTE)
        return if (id == POMODORO_ID) paid.stop(id).copy(rest = rest.copy(startedAt = now)) else paid.remove(id)
    }

    private fun update(id: Long, change: (Task) -> Task) = when (id) {
        POMODORO_ID -> copy(pomodoro = change(pomodoro))
        REST_ID -> copy(rest = change(rest))
        else -> copy(tasks = tasks.map { if (it.id == id) change(it) else it })
    }
}
