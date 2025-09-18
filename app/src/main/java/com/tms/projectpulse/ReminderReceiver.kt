package com.tms.projectpulse.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.tms.projectpulse.R
import com.tms.projectpulse.ReminderActionActivity
import com.tms.projectpulse.db.AssignmentDBHelper
import java.text.SimpleDateFormat
import java.util.*

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "Assignment Reminder"
        val assignmentId = intent.getIntExtra("assignment_id", -1)
        val userId = intent.getIntExtra("user_id", -1)

        val now = Date()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(now)
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(now)

        val dbHelper = AssignmentDBHelper(context)
        val db = dbHelper.readableDatabase

        dbHelper.ensureDailyLogs(userId, today)

        val status = dbHelper.getDailyLogStatus(userId, assignmentId, today)
        if (status == "completed") return

        val checkCursor = db.rawQuery(
            """
                SELECT reminder_time FROM daily_logs 
                WHERE user_id = ? AND assignment_id = ? AND status = 'incomplete'
                ORDER BY reminder_time DESC LIMIT 1
            """.trimIndent(), arrayOf(userId.toString(), assignmentId.toString())
        )

        if (checkCursor.moveToFirst()) {
            val lastMarkedTime = checkCursor.getString(0)
            if (!lastMarkedTime.isNullOrEmpty() && lastMarkedTime >= timestamp) {
                checkCursor.close()
                return
            }
        }
        checkCursor.close()

        var priorityLabel = ""
        val priorityCursor = db.rawQuery(
            "SELECT priority FROM assignments WHERE id = ?",
            arrayOf(assignmentId.toString())
        )
        if (priorityCursor.moveToFirst()) {
            val priority = priorityCursor.getString(0)
            if (!priority.isNullOrEmpty()) {
                priorityLabel = " ($priority)"
            }
        }
        priorityCursor.close()

        val openIntent = Intent(context, ReminderActionActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("assignment_id", assignmentId)
            putExtra("user_id", userId)
        }

        val pendingIntent = PendingIntent.getActivity(
            context, assignmentId, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, "REMINDER_CHANNEL")
            .setSmallIcon(R.drawable.notification)
            .setContentTitle("Assignment Reminder$priorityLabel")
            .setContentText("Task: $title")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        with(NotificationManagerCompat.from(context)) {
            notify(System.currentTimeMillis().toInt(), builder.build())
        }
    }
}
