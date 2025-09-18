package com.tms.projectpulse

import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.tms.projectpulse.db.AssignmentDBHelper
import java.text.SimpleDateFormat
import java.util.*

class ReminderActionActivity : AppCompatActivity() {

    private lateinit var dbHelper: AssignmentDBHelper
    private var assignmentId = -1
    private var userId = -1
    private lateinit var today: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reminder_action)

        assignmentId = intent.getIntExtra("assignment_id", -1)
        userId = intent.getIntExtra("user_id", -1)
        today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

        if (assignmentId == -1 || userId == -1) {
            Toast.makeText(this, "Invalid reminder data", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        dbHelper = AssignmentDBHelper(this)
        dbHelper.ensureDailyLogs(userId, today)

        val btnComplete = findViewById<Button>(R.id.btnMarkComplete)
        val btnIncomplete = findViewById<Button>(R.id.btnMarkIncomplete)

        btnComplete.setOnClickListener {
            dbHelper.updateDailyLogStatus(userId, assignmentId, today, "completed", timestamp)
            dbHelper.cancelFutureReminders(this, assignmentId, userId)
            Toast.makeText(this, "Marked as Completed", Toast.LENGTH_SHORT).show()
            finish()
        }

        btnIncomplete.setOnClickListener {
            dbHelper.updateDailyLogStatus(userId, assignmentId, today, "incomplete", timestamp)
            Toast.makeText(this, "Marked as Incomplete", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
