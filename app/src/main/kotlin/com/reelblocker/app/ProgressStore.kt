package com.reelblocker.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

fun Progress.isBedtime() = bedtime?.contains(LocalTime.now().toSecondOfDay() / 60) == true

/** The app and the blocker both change this, so always load right before changing and saving. */
class ProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences("progress", Context.MODE_PRIVATE)

    fun load(): Progress {
        val saved = JSONArray(prefs.getString("tasks", "[]"))
        val tasks = List(saved.length()) {
            val o = saved.getJSONObject(it)
            Task(
                o.getLong("id"), o.getString("name"), o.getInt("minutes"),
                if (o.has("startedAt")) o.getLong("startedAt") else null,
                o.optBoolean("daily"), o.optBoolean("doneToday"),
            )
        }
        val new = Progress()
        return Progress(
            tasks, prefs.getLong("reelMs", 0), prefs.getLong("day", 0), prefs.getInt("unlocksUsed", 0),
            new.pomodoro.copy(startedAt = time("pomodoroStartedAt")), new.rest.copy(startedAt = time("restStartedAt")),
            week("thisWeek"), week("lastWeek"),
            if (prefs.contains("bedtimeStart")) Bedtime(prefs.getInt("bedtimeStart", 0), prefs.getInt("bedtimeEnd", 0))
            else null,
            prefs.getInt("dailyLimit", 0), prefs.getInt("grown", 0),
            prefs.getString("blockHours", null)?.split(",")?.map { it.toInt() } ?: new.blockHours,
        ).on(LocalDate.now().toEpochDay())
    }

    private fun time(key: String) = if (prefs.contains(key)) prefs.getLong(key, 0) else null

    private fun week(key: String) = Week(
        prefs.getString(key + "Days", null)?.split(",")?.map { it.toLong() } ?: Week().days,
        prefs.getInt(key + "Finished", 0), prefs.getInt(key + "Blocks", 0),
    )

    fun save(progress: Progress) {
        val tasks = JSONArray()
        progress.tasks.forEach {
            // JSONObject leaves out keys whose value is null.
            tasks.put(
                JSONObject().put("id", it.id).put("name", it.name)
                    .put("minutes", it.minutes).put("startedAt", it.startedAt)
                    .put("daily", it.daily).put("doneToday", it.doneToday),
            )
        }
        val edit = prefs.edit().putString("tasks", tasks.toString())
            .putLong("reelMs", progress.reelMs).putLong("day", progress.day)
            .putInt("unlocksUsed", progress.unlocksUsed)
            .putInt("dailyLimit", progress.dailyLimit)
            .putInt("grown", progress.grown).putString("blockHours", progress.blockHours.joinToString(","))
        for ((key, week) in listOf("thisWeek" to progress.thisWeek, "lastWeek" to progress.lastWeek)) {
            edit.putString(key + "Days", week.days.joinToString(","))
                .putInt(key + "Finished", week.finished).putInt(key + "Blocks", week.blocks)
        }
        val bedtime = progress.bedtime
        if (bedtime == null) edit.remove("bedtimeStart").remove("bedtimeEnd")
        else edit.putInt("bedtimeStart", bedtime.start).putInt("bedtimeEnd", bedtime.end)
        for ((key, time) in listOf(
            "pomodoroStartedAt" to progress.pomodoro.startedAt, "restStartedAt" to progress.rest.startedAt,
        )) if (time == null) edit.remove(key) else edit.putLong(key, time)
        edit.apply()
    }
}
