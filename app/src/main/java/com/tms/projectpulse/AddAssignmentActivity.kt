package com.tms.projectpulse

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.tms.projectpulse.db.AssignmentDBHelper
import java.util.*

class AddAssignmentActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_project)

        val etTitle = findViewById<EditText>(R.id.etTitle)
        val etDescription = findViewById<EditText>(R.id.etDescription)
        val etDueDate = findViewById<EditText>(R.id.etDueDate)
        val etPriority = findViewById<EditText>(R.id.etPriority)
        val etReminders = findViewById<EditText>(R.id.etReminders)
        val btnSave = findViewById<Button>(R.id.btnSave)

        val dbHelper = AssignmentDBHelper(this)

        // Date Picker
        etDueDate.setOnClickListener {
            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)

            val datePicker = DatePickerDialog(this, { _, y, m, d ->
                val selected = String.format("%04d-%02d-%02d", y, m + 1, d)
                etDueDate.setText(selected)
            }, year, month, day)

            datePicker.show()
        }

        // Save Button Logic
        btnSave.setOnClickListener {
            val title = etTitle.text.toString().trim()
            val desc = etDescription.text.toString().trim()
            val due = etDueDate.text.toString().trim()
            val priority = etPriority.text.toString().trim().ifEmpty { "Medium" }
            val remindersText = etReminders.text.toString().trim()

            val prefs = getSharedPreferences("user_session", MODE_PRIVATE)
            val userId = prefs.getInt("user_id", -1)

            if (userId == -1) {
                Toast.makeText(this, "Session expired. Please login again.", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, login::class.java))
                finish()
                return@setOnClickListener
            }

            if (title.isEmpty() || due.isEmpty() || remindersText.isEmpty()) {
                Toast.makeText(this, "Please fill all required fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val reminders = remindersText.toIntOrNull()
            if (reminders == null || reminders < 0) {
                Toast.makeText(this, "Reminders must be a valid number", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val saved = dbHelper.addAssignment(
                title = title,
                description = desc,
                dueDate = due,
                priority = priority,
                reminders = reminders,
                userId = userId
            )

            if (saved) {
                Toast.makeText(this, "Assignment saved", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                Toast.makeText(this, "Failed to save assignment", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
