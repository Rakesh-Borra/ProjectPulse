# Project Pulse

**Project Pulse** is an Android application that helps users track personal or academic projects with smart reminders and visual progress indicators. It’s built entirely in Kotlin with offline-first support using SQLite, and features a simple Material Design UI.

---

## 🔧 Tech Stack

- **Kotlin**
- **Android SDK**
- **SQLite** (Local database)
- **AlarmManager** & **BroadcastReceiver** (for reminders)
- **XML** with Material Design UI

---

## 📱 Features

- Add projects with title, description, deadline, and number of reminders (minimum 3)
- Receive smart local notifications before the deadline
- Track missed reminders and update progress bar accordingly
- Progress bar color logic:
  - 🟢 Green — 0 missed
  - 🟠 Orange — missed ≤ 1/3 of total
  - 🔴 Red — missed > 1/3
- View all projects in a dashboard with real-time updates
- Lightweight, offline support (no network required)

---

## 🧠 Modules Overview

- `AddProjectActivity.kt` – Add new projects and schedule notifications
- `DashboardActivity.kt` – View progress and status of all projects
- `ReminderReceiver.kt` – Trigger local notifications
- `AssignmentDBHelper.kt` – Handle database operations (projects, logs, reminders)
- `AssignmentAdapter.kt` – Bind data to UI in the dashboard

---

## 📸 Screenshots

> *(Add screenshots here if available — drag & drop into GitHub)*

---

## 📦 How to Build the APK

In Android Studio:
Build > Build APK(s)


APK file will be located at:



app/build/outputs/apk/debug/app-debug.apk


---

## 🙋‍♂️ Author

**Rakesh Borra**  
MS in Computer Science – UMass Boston  
[LinkedIn](https://www.linkedin.com/in/rakeshborra)

---

## 📜 License

This project is open-source and available under the [MIT License](LICENSE).

