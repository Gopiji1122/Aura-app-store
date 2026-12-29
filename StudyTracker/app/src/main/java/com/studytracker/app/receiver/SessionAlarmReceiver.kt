package com.studytracker.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.studytracker.app.StudyTrackerApp
import com.studytracker.app.util.AlarmScheduler
import kotlinx.coroutines.launch

class SessionAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? StudyTrackerApp ?: return
        val action = intent.action ?: return
        val pending = goAsync()
        app.applicationScope.launch {
            try {
                when (action) {
                    AlarmScheduler.ACTION_FOCUS_ENDED -> {
                        app.container.focusModeRepository.reconcileActiveSession()
                    }
                    AlarmScheduler.ACTION_STUDY_TIMER_ENDED -> {
                        app.container.studyRepository.checkAndHandleExpiredTimer()
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
