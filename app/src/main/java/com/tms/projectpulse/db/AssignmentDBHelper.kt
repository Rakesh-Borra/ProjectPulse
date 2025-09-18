package com.tms.projectpulse.db

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import com.tms.projectpulse.notifications.ReminderReceiver
import java.text.SimpleDateFormat
import java.util.*

class AssignmentDBHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "assignment_tracker.db"
        const val DATABASE_VERSION = 2
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                username TEXT UNIQUE,
                email TEXT,
                password TEXT
            );
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE assignments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                user_id INTEGER,
                title TEXT NOT NULL,
                description TEXT,
                due_date TEXT NOT NULL,
                priority TEXT,
                reminder_count INTEGER,
                FOREIGN KEY(user_id) REFERENCES users(id)
            );
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE reminders (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                user_id INTEGER,
                assignment_id INTEGER,
                reminder_time TEXT,
                UNIQUE(user_id, assignment_id, reminder_time),
                FOREIGN KEY(assignment_id) REFERENCES assignments(id)
            );
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE daily_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                user_id INTEGER,
                assignment_id INTEGER,
                date TEXT,
                reminder_time TEXT,
                status TEXT CHECK(status IN ('completed', 'incomplete', 'missed')),
                FOREIGN KEY(assignment_id) REFERENCES assignments(id)
            );
        """.trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS users")
        db.execSQL("DROP TABLE IF EXISTS assignments")
        db.execSQL("DROP TABLE IF EXISTS reminders")
        db.execSQL("DROP TABLE IF EXISTS daily_logs")
        onCreate(db)
    }

    fun registerUser(username: String, email: String, password: String): Boolean {
        return try {
            writableDatabase.execSQL(
                "INSERT INTO users (username, email, password) VALUES (?, ?, ?)",
                arrayOf(username.trim(), email.trim(), password.trim())
            )
            true
        } catch (e: Exception) {
            Log.e("DB", "Register error: ${e.message}")
            false
        }
    }

    fun loginUser(username: String, password: String): Boolean {
        val cursor = readableDatabase.rawQuery(
            "SELECT * FROM users WHERE username=? AND password=?",
            arrayOf(username.trim(), password.trim())
        )
        val exists = cursor.count > 0
        cursor.close()
        return exists
    }

    fun getUserId(username: String): Int {
        val cursor = readableDatabase.rawQuery(
            "SELECT id FROM users WHERE username=?",
            arrayOf(username.trim())
        )
        val id = if (cursor.moveToFirst()) cursor.getInt(0) else -1
        cursor.close()
        return id
    }

    data class Assignment(val id: Int, val title: String, val dueDate: String)

    fun addAssignment(
        title: String,
        description: String,
        dueDate: String,
        priority: String,
        reminders: Int,
        userId: Int
    ): Boolean {
        return try {
            val db = writableDatabase
            db.execSQL(
                "INSERT INTO assignments (title, description, due_date, priority, reminder_count, user_id) VALUES (?, ?, ?, ?, ?, ?)",
                arrayOf(title, description, dueDate, priority, reminders, userId)
            )
            val cursor = db.rawQuery("SELECT last_insert_rowid()", null)
            val assignmentId = if (cursor.moveToFirst()) cursor.getInt(0) else -1
            cursor.close()
            scheduleReminders(userId, assignmentId, dueDate, reminders)
            true
        } catch (e: Exception) {
            Log.e("DB", "Insert Assignment Error: ${e.message}")
            false
        }
    }

    fun getAllAssignments(userId: Int): List<Assignment> {
        val list = mutableListOf<Assignment>()
        val cursor = readableDatabase.rawQuery(
            "SELECT id, title, due_date FROM assignments WHERE user_id = ?",
            arrayOf(userId.toString())
        )
        while (cursor.moveToNext()) {
            list.add(Assignment(cursor.getInt(0), cursor.getString(1), cursor.getString(2)))
        }
        cursor.close()
        return list
    }

    fun getAssignmentsForDate(userId: Int, date: String): List<Assignment> {
        val list = mutableListOf<Assignment>()
        val cursor = readableDatabase.rawQuery(
            "SELECT id, title, due_date FROM assignments WHERE user_id = ? AND due_date = ?",
            arrayOf(userId.toString(), date)
        )
        while (cursor.moveToNext()) {
            list.add(Assignment(cursor.getInt(0), cursor.getString(1), cursor.getString(2)))
        }
        cursor.close()
        return list
    }

    fun ensureDailyLogs(userId: Int, date: String) {
        val db = writableDatabase
        for (assignment in getAssignmentsForDate(userId, date)) {
            val cursor = db.rawQuery(
                "SELECT COUNT(*) FROM daily_logs WHERE user_id = ? AND assignment_id = ? AND date = ?",
                arrayOf(userId.toString(), assignment.id.toString(), date)
            )
            val exists = if (cursor.moveToFirst()) cursor.getInt(0) > 0 else false
            cursor.close()
            if (!exists) {
                db.execSQL(
                    "INSERT INTO daily_logs (user_id, assignment_id, date, status) VALUES (?, ?, ?, ?)",
                    arrayOf(userId, assignment.id, date, "incomplete")
                )
            }
        }
    }

    fun getStatusCount(userId: Int, status: String): Int {
        val cursor = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM daily_logs WHERE user_id = ? AND status = ?",
            arrayOf(userId.toString(), status)
        )
        val count = if (cursor.moveToFirst()) cursor.getInt(0) else 0
        cursor.close()
        return count
    }

    fun updateDailyLogStatus(userId: Int, assignmentId: Int, date: String, status: String, reminderTime: String? = null) {
        val db = writableDatabase
        val cursor = db.rawQuery(
            "SELECT COUNT(*) FROM daily_logs WHERE user_id = ? AND assignment_id = ? AND date = ?",
            arrayOf(userId.toString(), assignmentId.toString(), date)
        )
        val exists = if (cursor.moveToFirst()) cursor.getInt(0) > 0 else false
        cursor.close()
        if (exists) {
            db.execSQL(
                "UPDATE daily_logs SET status = ?, reminder_time = ? WHERE user_id = ? AND assignment_id = ? AND date = ?",
                arrayOf(status, reminderTime, userId, assignmentId, date)
            )
        } else {
            db.execSQL(
                "INSERT INTO daily_logs (user_id, assignment_id, date, reminder_time, status) VALUES (?, ?, ?, ?, ?)",
                arrayOf(userId, assignmentId, date, reminderTime, status)
            )
        }
    }

    fun getDailyLogStatus(userId: Int, assignmentId: Int, date: String): String {
        val cursor = readableDatabase.rawQuery(
            "SELECT status FROM daily_logs WHERE user_id = ? AND assignment_id = ? AND date = ?",
            arrayOf(userId.toString(), assignmentId.toString(), date)
        )
        val status = if (cursor.moveToFirst()) cursor.getString(0) else "incomplete"
        cursor.close()
        return status
    }

    data class DailyLog(val assignmentId: Int, val date: String, val status: String)

    fun getDailyLogs(userId: Int, date: String): List<DailyLog> {
        val list = mutableListOf<DailyLog>()
        val cursor = readableDatabase.rawQuery(
            "SELECT assignment_id, date, status FROM daily_logs WHERE user_id = ? AND date = ?",
            arrayOf(userId.toString(), date)
        )
        while (cursor.moveToNext()) {
            list.add(DailyLog(cursor.getInt(0), cursor.getString(1), cursor.getString(2)))
        }
        cursor.close()
        return list
    }

    fun scheduleReminders(userId: Int, assignmentId: Int, dueDate: String, reminderCount: Int) {
        val db = writableDatabase
        val sdfDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val sdfDateTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

        val now = Calendar.getInstance()
        val due = Calendar.getInstance().apply {
            time = sdfDate.parse(dueDate)!!
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
        }

        val durationMillis = due.timeInMillis - now.timeInMillis
        if (durationMillis <= 0) return

        val totalMinutes = (durationMillis / (1000 * 60)).toInt().coerceAtLeast(reminderCount)
        val intervalMinutes = totalMinutes / reminderCount

        for (i in 0 until reminderCount) {
            now.add(Calendar.MINUTE, intervalMinutes)
            if (now.after(due)) break

            val reminderTime = sdfDateTime.format(now.time)
            db.execSQL(
                "INSERT OR IGNORE INTO reminders (user_id, assignment_id, reminder_time) VALUES (?, ?, ?)",
                arrayOf(userId, assignmentId, reminderTime)
            )
        }
    }

    fun scheduleAllReminders(context: Context, userId: Int) {
        val db = readableDatabase
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val cursor = db.rawQuery(
            """
                SELECT r.reminder_time, a.title, r.assignment_id 
                FROM reminders r 
                JOIN assignments a ON r.assignment_id = a.id 
                WHERE r.user_id = ?
            """.trimIndent(), arrayOf(userId.toString())
        )
        while (cursor.moveToNext()) {
            val reminderTime = cursor.getString(0)
            val title = cursor.getString(1)
            val assignmentId = cursor.getInt(2)
            if (getDailyLogStatus(userId, assignmentId, today) != "completed") {
                scheduleReminderAlarm(context, reminderTime, title, assignmentId, userId)
            }
        }
        cursor.close()
    }

    private fun scheduleReminderAlarm(context: Context, reminderTime: String, title: String, assignmentId: Int, userId: Int) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra("title", title)
                putExtra("assignment_id", assignmentId)
                putExtra("user_id", userId)
            }
            val requestCode = System.currentTimeMillis().toInt()
            val pendingIntent = PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val triggerTime = sdf.parse(reminderTime)?.time ?: return
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
        } catch (e: Exception) {
            Log.e("Alarm", "Failed to schedule: ${e.message}")
        }
    }

    fun cancelFutureReminders(context: Context, assignmentId: Int, userId: Int) {
        val db = writableDatabase
        val cursor = db.rawQuery(
            "SELECT id FROM reminders WHERE user_id = ? AND assignment_id = ?",
            arrayOf(userId.toString(), assignmentId.toString())
        )
        while (cursor.moveToNext()) {
            val requestCode = cursor.getInt(0)
            val intent = Intent(context, ReminderReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context, requestCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
            )
            pendingIntent?.let {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                alarmManager.cancel(it)
            }
        }
        cursor.close()
        db.execSQL("DELETE FROM reminders WHERE user_id = ? AND assignment_id = ?", arrayOf(userId, assignmentId))
    }

    fun deleteAssignment(assignmentId: Int, userId: Int) {
        val db = writableDatabase
        db.execSQL("DELETE FROM daily_logs WHERE user_id = ? AND assignment_id = ?", arrayOf(userId, assignmentId))
        db.execSQL("DELETE FROM reminders WHERE user_id = ? AND assignment_id = ?", arrayOf(userId, assignmentId))
        db.execSQL("DELETE FROM assignments WHERE id = ? AND user_id = ?", arrayOf(assignmentId, userId))
    }
}
