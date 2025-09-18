package com.tms.projectpulse

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.tms.projectpulse.db.AssignmentDBHelper
import java.text.SimpleDateFormat
import java.util.*
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.provider.Settings

class DashboardActivity : AppCompatActivity() {

    private lateinit var dbHelper: AssignmentDBHelper
    private lateinit var assignmentList: ListView
    private lateinit var tvTotal: TextView
    private lateinit var tvCompleted: TextView
    private lateinit var tvPending: TextView
    private lateinit var progressBar: ProgressBar

    private var userId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)

        // Request Notification Permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        checkExactAlarmPermission()

        createNotificationChannel()

        dbHelper = AssignmentDBHelper(this)
        tvTotal = findViewById(R.id.tvTotal)
        tvCompleted = findViewById(R.id.tvCompleted)
        tvPending = findViewById(R.id.tvPending)
        progressBar = findViewById(R.id.progressBar)
        assignmentList = findViewById(R.id.listAssignments)

        val prefs = getSharedPreferences("user_session", MODE_PRIVATE)
        userId = prefs.getInt("user_id", -1)

        if (userId == -1) {
            Toast.makeText(this, "Please login again", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, login::class.java))
            finish()
            return
        }

        findViewById<Button>(R.id.btnAddAssignment).setOnClickListener {
            startActivity(Intent(this, AddAssignmentActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        loadDashboardData()
        dbHelper.scheduleAllReminders(this, userId)
    }


    private fun loadDashboardData() {
        val today = getTodayDate()
        dbHelper.ensureDailyLogs(userId, today)

        val allAssignments = dbHelper.getAllAssignments(userId)
        val todayLogs = dbHelper.getDailyLogs(userId, today)

        val completed = todayLogs.count { it.status == "completed" }
        val incomplete = todayLogs.count { it.status == "incomplete" }
        val missed = todayLogs.count { it.status == "missed" }

        val totalLogs = completed + incomplete + missed

        tvTotal.text = "Total: ${allAssignments.size}"
        tvCompleted.text = "Completed: $completed"
        tvPending.text = "Pending: $incomplete"

        if (totalLogs > 0) {
            val percent = (completed * 100) / totalLogs
            progressBar.progress = percent

            when {
                percent == 100 -> progressBar.progressDrawable.setTint(Color.GREEN)
                percent >= 50 -> progressBar.progressDrawable.setTint(Color.parseColor("#FFA500"))
                else -> progressBar.progressDrawable.setTint(Color.RED)
            }
        } else {
            progressBar.progress = 0
        }

        val adapter = AssignmentAdapter(this, allAssignments, dbHelper, userId) {
            loadDashboardData()
        }
        assignmentList.adapter = adapter
    }

    private fun checkExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                AlertDialog.Builder(this)
                    .setTitle("Enable Exact Alarms")
                    .setMessage("To receive assignment reminders at the exact time, please allow this app to schedule exact alarms.")
                    .setPositiveButton("Go to Settings") { _, _ ->
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        startActivity(intent)
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "ReminderChannel"
            val descriptionText = "Channel for assignment reminders"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel("REMINDER_CHANNEL", name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun getTodayDate(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }
}
