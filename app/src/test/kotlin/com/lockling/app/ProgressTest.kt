package com.lockling.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressTest {
    private val min = 60_000L
    private val two = Progress().add(Task(1, "Read", 25)).add(Task(2, "Gym", 60))

    @Test fun fiveMinutesOfWorkEarnsOne() {
        assertEquals(5, Task(1, "Read", 25).reward)
        assertEquals(1, Task(1, "Read", 5).reward)
    }

    @Test fun collectsOnlyOnceTheTimeIsUp() {
        val started = two.start(1, now = 1000)
        assertEquals(two, two.collect(1, now = 99 * min))
        assertEquals(started, started.collect(1, now = 1000 + 25 * min - 1))
        val done = started.collect(1, now = 1000 + 25 * min)
        assertEquals(5 * min, done.reelMs)
        assertEquals(listOf(2L), done.tasks.map { it.id })
        assertEquals(done, done.collect(1, now = 99 * min))
    }

    @Test fun onlyOneTaskRunsAtATime() {
        val started = two.start(1, now = 0)
        assertEquals(started, started.start(2, now = min))
        assertTrue(started.start(2, now = 25 * min).tasks[1].isRunning(25 * min))
    }

    @Test fun stoppingLosesTheTimer() {
        val stopped = two.start(1, now = 0).stop(1)
        assertFalse(stopped.tasks[0].isReady(99 * min))
        assertEquals(two, stopped)
    }

    @Test fun clockMovedBackNeverShowsMoreThanTheTaskLength() {
        assertEquals(25 * min, Task(1, "Read", 25, startedAt = 10 * min).remainingMs(now = 0))
    }

    @Test fun pomodoroEarnsFiveThenStartsABreakThatEarnsNothing() {
        val started = two.start(POMODORO_ID, now = 0)
        assertEquals(started, started.collect(POMODORO_ID, now = 25 * min - 1))
        val done = started.collect(POMODORO_ID, now = 25 * min)
        assertEquals(5 * min, done.reelMs)
        assertEquals(two.tasks, done.tasks)
        assertFalse(done.anyReady(99 * min))
        assertTrue(done.rest.isRunning(30 * min - 1))
        assertFalse(done.rest.isRunning(30 * min))
        assertEquals(done, done.collect(REST_ID, now = 99 * min))
        assertFalse(done.stop(REST_ID).rest.isRunning(26 * min))
    }

    @Test fun pomodoroAndTasksNeverRunTogether() {
        val focusing = two.start(POMODORO_ID, now = 0)
        assertEquals(focusing, focusing.start(1, now = min))
        val working = two.start(1, now = 0)
        assertEquals(working, working.start(POMODORO_ID, now = min))
    }

    @Test fun spendingStopsAtZero() {
        val some = Progress(reelMs = 5 * min)
        assertEquals(4 * min, some.spend(min).reelMs)
        assertEquals(0, some.spend(6 * min).reelMs)
    }

    @Test fun reelTimeIsGoneTheNextDayButTasksStay() {
        val today = two.start(1, now = 0).copy(reelMs = 5 * min, day = 100)
        assertEquals(today, today.on(100))
        assertEquals(0, today.on(101).reelMs)
        assertEquals(today.tasks, today.on(101).tasks)
        assertEquals(5 * min, today.on(101).collect(1, now = 25 * min).on(101).reelMs)
    }

    @Test fun twoUnlocksOfFiveMinutesAndNoMore() {
        val both = Progress(reelMs = min).unlock().unlock()
        assertEquals(11 * min, both.reelMs)
        assertEquals(0, both.unlocksLeft)
        assertEquals(both, both.unlock())
    }

    @Test fun unlocksComeBackOnMondayOnly() {
        val sunday = java.time.LocalDate.of(2026, 12, 27).toEpochDay()
        val used = Progress(day = sunday - 6).unlock().unlock()
        assertEquals(0, used.on(sunday).unlocksLeft)
        assertEquals(0, used.on(sunday).reelMs)
        assertEquals(2, used.on(sunday + 1).unlocksLeft)
    }

    @Test fun alertNamesTheWorkThatFinishedLast() {
        val both = two.start(1, now = 0).start(POMODORO_ID, now = 30 * min)
        assertEquals(null, both.lastFinished(24 * min))
        assertEquals(1L, both.lastFinished(40 * min)?.id)
        assertEquals(POMODORO_ID, both.lastFinished(55 * min)?.id)
    }

    @Test fun dailyTaskPaysOnceADayAndComesBack() {
        val start = Progress(day = 100).add(Task(1, "Read", 25, daily = true))
        val done = start.start(1, now = 0).collect(1, now = 25 * min)
        assertEquals(5 * min, done.reelMs)
        assertTrue(done.tasks[0].doneToday)
        assertEquals(done, done.start(1, now = 30 * min))
        assertTrue(done.on(101).start(1, now = 30 * min).anyRunning(30 * min))
    }

    @Test fun recapCountsTheWeekAndKeepsTheLastOne() {
        val monday = java.time.LocalDate.of(2026, 12, 21).toEpochDay()
        val used = two.copy(day = monday, reelMs = 3 * min).start(1, now = 0).collect(1, now = 25 * min)
            .spend(2 * min).blocked(hour = 9).on(monday + 2).copy(reelMs = 6 * min).spend(99 * min)
        val week = Week(listOf(2 * min, 0, 6 * min, 0, 0, 0, 0), finished = 1, blocks = 1)
        assertEquals(8 * min, week.watchedMs)
        assertEquals(week, used.thisWeek)
        assertEquals(week, used.on(monday + 6).thisWeek)
        assertEquals(Week() to week, used.on(monday + 7).let { it.thisWeek to it.lastWeek })
        assertEquals(Week(), used.on(monday + 14).lastWeek)
    }

    @Test fun bedtimeCanCrossMidnight() {
        val night = Bedtime(start = 23 * 60, end = 7 * 60)
        assertEquals(listOf(false, true, true, false), listOf(1379, 1380, 419, 420).map(night::contains))
        val early = Bedtime(start = 60, end = 120)
        assertEquals(listOf(false, true, false), listOf(59, 60, 120).map(early::contains))
    }

    @Test fun dailyLimitRefillsAtMidnightAndNotByTogglingIt() {
        val limited = two.copy(day = 100, reelMs = 50 * min).start(1, now = 0).limitTo(20)
        assertEquals(20 * min, limited.reelMs)
        assertFalse(limited.anyRunning(min))
        val watched = limited.spend(15 * min)
        assertEquals(0, watched.limitTo(0).reelMs)
        assertEquals(5 * min, watched.limitTo(0).limitTo(20).reelMs)
        assertEquals(0, watched.limitTo(10).reelMs)
        assertEquals(20 * min, watched.on(101).reelMs)
    }

    @Test fun villageGrowsFromFocusAndQuestsAndNeverShrinks() {
        val grown = two.start(1, now = 0).collect(1, now = 25 * min).questDone()
        assertEquals(30, grown.grown)
        assertEquals(30, grown.on(400).grown)
        assertEquals(VILLAGE_SIZE, (0 until VILLAGE_SIZE).map { it * 11 % VILLAGE_SIZE }.toSet().size)
    }

    @Test fun focusPaysNoMinutesWithADailyLimit() {
        assertEquals(5 * min, Progress().focused(25).reelMs)
        val limited = Progress().limitTo(20).focused(25)
        assertEquals(20 * min, limited.reelMs)
        assertEquals(25, limited.grown)
    }

    @Test fun cravingHourNeedsAFewBlocksAndFadesEachWeek() {
        var p = Progress(day = 100).blocked(9)
        repeat(3) { p = p.blocked(23) }
        assertEquals(null, p.cravingHour)
        p = p.blocked(23)
        assertEquals(23, p.cravingHour)
        assertEquals(2, p.on(107).blockHours[23])
    }

    @Test fun phoneDownTimerPausesWhilePickedUp() {
        val timer = DownTimer(10 * min)
        timer.update(down = false, now = 0)
        timer.update(down = true, now = 5 * min)
        timer.update(down = true, now = 7 * min)
        assertEquals(8 * min, timer.leftMs)
        timer.update(down = false, now = 7 * min)
        timer.update(down = true, now = 60 * min)
        assertEquals(8 * min, timer.leftMs)
        timer.update(down = true, now = 99 * min)
        assertEquals(0, timer.leftMs)
    }

    @Test fun hasBlockedOnlyOnceTheBlockerDidSomething() {
        assertFalse(Progress(grown = 30).hasBlocked)
        assertTrue(Progress().blocked(hour = 9).hasBlocked)
        assertTrue(Progress(reelMs = 1000).spend(1000).hasBlocked)
    }
}
