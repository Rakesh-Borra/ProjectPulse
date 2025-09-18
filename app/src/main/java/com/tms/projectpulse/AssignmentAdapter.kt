package com.tms.projectpulse

import android.app.AlertDialog
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import com.tms.projectpulse.db.AssignmentDBHelper
import java.text.SimpleDateFormat
import java.util.*

class AssignmentAdapter(
    private val context: Context,
    private val list: List<AssignmentDBHelper.Assignment>,
    private val dbHelper: AssignmentDBHelper,
    private val userId: Int,
    private val onStatusChanged: () -> Unit
) : BaseAdapter() {

    override fun getCount(): Int = list.size
    override fun getItem(position: Int): Any = list[position]
    override fun getItemId(position: Int): Long = list[position].id.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val inflater = LayoutInflater.from(context)
        val view = convertView ?: inflater.inflate(R.layout.item_assignment, parent, false)

        val title = view.findViewById<TextView>(R.id.tvTitle)
        val dueDate = view.findViewById<TextView>(R.id.tvDueDate)
        val btnComplete = view.findViewById<Button>(R.id.btnComplete)
        val btnDelete = view.findViewById<Button>(R.id.btnDelete)

        val assignment = list[position]
        val today = today()
        val timestamp = currentTimestamp()

        btnDelete.setOnClickListener {
            AlertDialog.Builder(context)
                .setTitle("Delete Assignment")
                .setMessage("Are you sure you want to delete '${assignment.title}'?")
                .setPositiveButton("Yes") { _, _ ->
                    dbHelper.deleteAssignment(assignment.id, userId)
                    Toast.makeText(context, "Assignment deleted", Toast.LENGTH_SHORT).show()
                    onStatusChanged()
                }
                .setNegativeButton("No", null)
                .show()
        }

        title.text = assignment.title
        dueDate.text = "Due: ${assignment.dueDate}"

        val status = dbHelper.getDailyLogStatus(userId, assignment.id, today)

        when (status) {
            "completed" -> {
                btnComplete.text = "✓ Done"
                btnComplete.isEnabled = false
            }
            "missed" -> {
                btnComplete.text = "Missed"
                btnComplete.isEnabled = false
            }
            else -> {
                btnComplete.text = "Mark Complete"
                btnComplete.isEnabled = true
                btnComplete.setOnClickListener {
                    dbHelper.updateDailyLogStatus(userId, assignment.id, today, "completed", timestamp)
                    dbHelper.cancelFutureReminders(context, assignment.id, userId)
                    Toast.makeText(context, "Marked as Completed", Toast.LENGTH_SHORT).show()
                    onStatusChanged()
                }
            }
        }

        return view
    }

    private fun today(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    private fun currentTimestamp(): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
    }
}
