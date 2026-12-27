package com.reelblocker.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper

private const val CHANNEL = "timer"
private const val NOTIFICATION_ID = 1

private enum class Timer { WORK, REST }

/** Tells the user when a task, Pomodoro or break ends, also when the app is closed. */
class TimerAlert : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = ring(context, Timer.valueOf(intent.action!!))

    companion object {
        private val exactAlarms = mutableMapOf<Timer, AlarmManager.OnAlarmListener>()

        /** Call after every change, and when the blocker starts, because a restart of the phone clears alarms. */
        fun schedule(context: Context, progress: Progress) {
            val now = System.currentTimeMillis()
            set(context.applicationContext, Timer.WORK, progress.work.find { it.isRunning(now) }?.endsAt)
            set(context.applicationContext, Timer.REST, progress.rest.takeIf { it.isRunning(now) }?.endsAt)
        }

        fun clear(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)

        private fun set(context: Context, timer: Timer, at: Long?) {
            val alarms = context.getSystemService(AlarmManager::class.java)
            val backup = PendingIntent.getBroadcast(
                context, timer.ordinal, Intent(context, TimerAlert::class.java).setAction(timer.name),
                PendingIntent.FLAG_IMMUTABLE,
            )
            exactAlarms.remove(timer)?.let(alarms::cancel)
            alarms.cancel(backup)
            if (at == null) return

            // On time and needs no extra permission, but only works while the blocker keeps the app alive.
            val exact = AlarmManager.OnAlarmListener { ring(context, timer) }
            exactAlarms[timer] = exact
            alarms.setExact(AlarmManager.RTC_WAKEUP, at, timer.name, exact, Handler(Looper.getMainLooper()))
            // shortcut: this backup for a sleeping phone or closed app can be minutes late;
            // ask for the exact alarm permission if that turns out to matter.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, backup)
        }

        private fun ring(context: Context, timer: Timer) {
            set(context, timer, null)
            val now = System.currentTimeMillis()
            val progress = ProgressStore(context).load()
            val finished = progress.lastFinished(now)
            val (title, text) = when {
                timer == Timer.WORK && finished != null -> {
                    val name = if (finished.id == POMODORO_ID) context.getString(R.string.pomodoro) else finished.name
                    context.getString(R.string.alert_work) to
                        context.getString(R.string.alert_work_text, name, finished.reward)
                }
                timer == Timer.REST && progress.rest.isReady(now) && !progress.anyRunning(now) ->
                    context.getString(R.string.alert_rest) to context.getString(R.string.alert_rest_text)
                else -> return
            }
            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
            val notifications = context.getSystemService(NotificationManager::class.java)
            notifications.createNotificationChannel(
                NotificationChannel(
                    CHANNEL, context.getString(R.string.alert_channel), NotificationManager.IMPORTANCE_HIGH,
                ).apply { enableVibration(true) },
            )
            notifications.notify(
                NOTIFICATION_ID,
                Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_alert)
                    .setContentTitle(title).setContentText(text)
                    .setContentIntent(open).setAutoCancel(true).build(),
            )
        }
    }
}
