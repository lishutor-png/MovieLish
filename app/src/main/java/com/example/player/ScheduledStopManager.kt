package com.example.player

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object ScheduledStopEventBus {
    private val _events = MutableSharedFlow<Long>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    fun emitStop(triggerMs: Long) {
        _events.tryEmit(triggerMs)
    }
}

object ScheduledStopManager {
    const val ACTION_SCHEDULED_STOP = "com.example.movilish.ACTION_SCHEDULED_STOP"
    private const val PREFS_NAME = "movilish_scheduled_stop"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOUR = "hour"
    private const val KEY_MINUTE = "minute"
    private const val KEY_SKIPPED_DATE = "skipped_date_key"
    private const val KEY_SNOOZED_UNTIL = "snoozed_until_ms"
    private const val KEY_LAST_WARNING_FOR = "last_warning_for_ms"
    const val REQUEST_CODE_ALARM = 4201

    private val dateKeyFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    fun getTodayDateKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return dateKeyFormat.get()?.format(cal.time) ?: "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH) + 1}-${cal.get(Calendar.DAY_OF_MONTH)}"
    }

    fun formatTimeHm(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun loadState(context: Context, nowMs: Long = System.currentTimeMillis()): ScheduledStopState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ENABLED, false)
        val hour = prefs.getInt(KEY_HOUR, 23).coerceIn(0, 23)
        val minute = prefs.getInt(KEY_MINUTE, 0).coerceIn(0, 59)
        val skippedDate = prefs.getString(KEY_SKIPPED_DATE, null)
        val rawSnooze = prefs.getLong(KEY_SNOOZED_UNTIL, 0L)
        val snoozedUntil = if (rawSnooze > nowMs) rawSnooze else 0L
        val lastWarn = prefs.getLong(KEY_LAST_WARNING_FOR, 0L)

        if (rawSnooze > 0L && snoozedUntil == 0L) {
            prefs.edit().remove(KEY_SNOOZED_UNTIL).apply()
        }

        val nextTrigger = if (enabled) {
            computeNextTriggerMs(
                hour = hour,
                minute = minute,
                nowMs = nowMs,
                skippedDateKey = skippedDate,
                snoozedUntilMs = snoozedUntil
            )
        } else 0L

        val label = if (enabled && nextTrigger > 0L) {
            formatNextTriggerLabel(nextTrigger, nowMs, snoozedUntil > nowMs)
        } else {
            "Nonaktif"
        }

        return ScheduledStopState(
            enabled = enabled,
            hour = hour,
            minute = minute,
            nextTriggerMs = nextTrigger,
            nextTriggerLabel = label,
            skippedDateKey = skippedDate,
            snoozedUntilMs = snoozedUntil,
            warningShownForTriggerMs = lastWarn,
            isWarningVisible = false
        )
    }

    fun computeNextTriggerMs(
        hour: Int,
        minute: Int,
        nowMs: Long = System.currentTimeMillis(),
        skippedDateKey: String? = null,
        snoozedUntilMs: Long = 0L
    ): Long {
        if (snoozedUntilMs > nowMs) {
            return snoozedUntilMs
        }

        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (cal.timeInMillis <= nowMs) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        val candidateDateKey = getTodayDateKey(cal.timeInMillis)
        if (!skippedDateKey.isNullOrBlank() && skippedDateKey == candidateDateKey) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        return cal.timeInMillis
    }

    fun formatNextTriggerLabel(triggerMs: Long, nowMs: Long = System.currentTimeMillis(), isSnoozed: Boolean = false): String {
        if (triggerMs <= 0L) return "Nonaktif"
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val trgCal = Calendar.getInstance().apply { timeInMillis = triggerMs }
        val timeStr = formatTimeHm(trgCal.get(Calendar.HOUR_OF_DAY), trgCal.get(Calendar.MINUTE))

        val dayLabel = when {
            nowCal.get(Calendar.YEAR) == trgCal.get(Calendar.YEAR) &&
                nowCal.get(Calendar.DAY_OF_YEAR) == trgCal.get(Calendar.DAY_OF_YEAR) -> "Hari ini"
            else -> {
                val tomorrow = Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    add(Calendar.DAY_OF_YEAR, 1)
                }
                if (tomorrow.get(Calendar.YEAR) == trgCal.get(Calendar.YEAR) &&
                    tomorrow.get(Calendar.DAY_OF_YEAR) == trgCal.get(Calendar.DAY_OF_YEAR)
                ) {
                    "Besok"
                } else {
                    SimpleDateFormat("dd MMM", Locale("id", "ID")).format(trgCal.time)
                }
            }
        }
        return if (isSnoozed) "$dayLabel, $timeStr (Ditunda)" else "$dayLabel, $timeStr"
    }

    fun saveConfig(
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int,
        nowMs: Long = System.currentTimeMillis()
    ): ScheduledStopState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putInt(KEY_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_MINUTE, minute.coerceIn(0, 59))
            .remove(KEY_SNOOZED_UNTIL)
            .remove(KEY_SKIPPED_DATE)
            .remove(KEY_LAST_WARNING_FOR)
            .apply()

        val updated = loadState(context, nowMs)
        if (enabled) {
            scheduleAlarm(context, updated.nextTriggerMs)
        } else {
            cancelAlarm(context)
        }
        return updated
    }

    fun snooze(
        context: Context,
        addMinutes: Int,
        baseTriggerMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): ScheduledStopState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val anchor = maxOf(baseTriggerMs, nowMs)
        val newTriggerMs = anchor + (addMinutes.coerceAtLeast(1) * 60_000L)
        prefs.edit()
            .putLong(KEY_SNOOZED_UNTIL, newTriggerMs)
            .remove(KEY_LAST_WARNING_FOR)
            .apply()

        scheduleAlarm(context, newTriggerMs)
        return loadState(context, nowMs)
    }

    fun skipToday(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): ScheduledStopState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val todayKey = getTodayDateKey(nowMs)
        prefs.edit()
            .putString(KEY_SKIPPED_DATE, todayKey)
            .remove(KEY_SNOOZED_UNTIL)
            .remove(KEY_LAST_WARNING_FOR)
            .apply()

        val updated = loadState(context, nowMs)
        if (updated.enabled && updated.nextTriggerMs > 0L) {
            scheduleAlarm(context, updated.nextTriggerMs)
        }
        return updated
    }

    fun markWarningShown(context: Context, triggerMs: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_WARNING_FOR, triggerMs)
            .apply()
    }

    fun consumeFiredTriggerAndRescheduleNextDay(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): ScheduledStopState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(KEY_SNOOZED_UNTIL)
            .remove(KEY_LAST_WARNING_FOR)
            .apply()

        val state = loadState(context, nowMs + 1_000L)
        if (state.enabled && state.nextTriggerMs > nowMs) {
            scheduleAlarm(context, state.nextTriggerMs)
        }
        return state
    }

    fun rescheduleIfEnabled(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val state = loadState(context, nowMs)
        if (state.enabled && state.nextTriggerMs > 0L) {
            scheduleAlarm(context, state.nextTriggerMs)
        } else {
            cancelAlarm(context)
        }
    }

    fun buildPendingIntent(context: Context, flags: Int = PendingIntent.FLAG_UPDATE_CURRENT): PendingIntent? {
        val intent = Intent(context, ScheduledStopReceiver::class.java).apply {
            action = ACTION_SCHEDULED_STOP
        }
        val immutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_IMMUTABLE
        } else 0
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM,
            intent,
            flags or immutableFlag
        )
    }

    fun scheduleAlarm(context: Context, triggerAtMs: Long) {
        if (triggerAtMs <= 0L) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, PendingIntent.FLAG_UPDATE_CURRENT) ?: return

        try {
            // Cancel any previous alarm with the exact same PendingIntent to avoid duplicates
            alarmManager.cancel(pi)

            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else true

            if (canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                // Play-policy-safe fallback when exact alarm permission is not granted
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        } catch (_: SecurityException) {
            // Graceful fallback to inexact alarm if exact scheduling is restricted by OS
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
                }
            } catch (_: Exception) {}
        } catch (_: Exception) {}
    }

    fun cancelAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, PendingIntent.FLAG_NO_CREATE) ?: return
        try {
            alarmManager.cancel(pi)
            pi.cancel()
        } catch (_: Exception) {}
    }
}
