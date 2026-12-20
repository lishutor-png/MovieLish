package com.example.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ScheduledStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            ScheduledStopManager.ACTION_SCHEDULED_STOP -> {
                val nowMs = System.currentTimeMillis()
                ScheduledStopEventBus.emitStop(nowMs)
                ScheduledStopManager.consumeFiredTriggerAndRescheduleNextDay(context, nowMs)
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                ScheduledStopManager.rescheduleIfEnabled(context)
            }
        }
    }
}
