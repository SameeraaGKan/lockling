package com.reelblocker.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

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
            )
        }
        val new = Progress()
        return Progress(
            tasks, prefs.getLong("reelMs", 0), prefs.getLong("day", 0), prefs.getInt("unlocksUsed", 0),
            new.pomodoro.copy(startedAt = time("pomodoroStartedAt")), new.rest.copy(startedAt = time("restStartedAt")),
        ).on(LocalDate.now().toEpochDay())
    }

    private fun time(key: String) = if (prefs.contains(key)) prefs.getLong(key, 0) else null

    fun save(progress: Progress) {
        val tasks = JSONArray()
        progress.tasks.forEach {
            // JSONObject leaves out keys whose value is null.
            tasks.put(
                JSONObject().put("id", it.id).put("name", it.name)
                    .put("minutes", it.minutes).put("startedAt", it.startedAt),
            )
        }
        val edit = prefs.edit().putString("tasks", tasks.toString())
            .putLong("reelMs", progress.reelMs).putLong("day", progress.day)
            .putInt("unlocksUsed", progress.unlocksUsed)
        for ((key, time) in listOf(
            "pomodoroStartedAt" to progress.pomodoro.startedAt, "restStartedAt" to progress.rest.startedAt,
        )) if (time == null) edit.remove(key) else edit.putLong(key, time)
        edit.apply()
    }
}
