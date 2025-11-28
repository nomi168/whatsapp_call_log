package com.example.calllogger

import android.content.Context
import android.os.Environment
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object CallLogger {

    private const val PREFS_NAME = "CALL_LOGS"
    private const val KEY_LOGS = "logs"

    fun saveCallLog(context: Context, json: JSONObject) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getString(KEY_LOGS, "[]")
            val jsonArray = JSONArray(existing)
            jsonArray.put(json)
            prefs.edit().putString(KEY_LOGS, jsonArray.toString()).apply()

            val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)

            // Create folder
            val folder = File(downloads, "CallLogger")
            if (!folder.exists()) folder.mkdirs()

            // TXT File
            val file = File(folder, "Local_Call_Logs.txt")

            // Extract fields
            
            val number = json.optString("number", "Unknown")
            val type = json.optString("call_type", "-")
            val source = json.optString("source", "-")
            val duration =  formatDuration(json.optInt("duration", 0)) 
            val timestamp = formatDateTime(json.optLong("timestamp"))

            // Row formatted
            val row = String.format(
                "%-15s | %-15s | %-10s | %-10s | %s\n",
                number,
                type,
                source,
                duration,
                timestamp
            )

            // Write header only if file is empty
            if (!file.exists() || file.length() == 0L) {
                val header = String.format(
                    "%-15s | %-15s | %-10s | %-10s | %s\n",
                    "Number",
                    "Call Type",
                    "Source",
                    "Duration",
                    "Date & Time"
                )
                val separator = "-".repeat(80) + "\n"

                file.writeText(header)
                file.appendText(separator)
            }

            // Append row
            file.appendText(row)

            Log.i("CallLogger", "Call log saved successfully $json")

        } catch (e: Exception) {
            Log.e("CallLogger", "Error saving call log: ${e.message}")
        }
    }
    private fun formatDateTime(timestamp: Long): String {
    return try {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd hh:mm a", java.util.Locale.getDefault())
        val date = java.util.Date(timestamp)
        sdf.format(date)
    } catch (e: Exception) {
        timestamp.toString()
    }
}
private fun formatDuration(seconds: Int): String {
    if (seconds <= 0) return "0s"

    val minutes = seconds / 60
    val hours = minutes / 60
    val remainingMinutes = minutes % 60
    val remainingSeconds = seconds % 60

    return when {
        hours > 0 -> String.format("%dh %dm", hours, remainingMinutes)
        minutes > 0 -> String.format("%dm %ds", minutes, remainingSeconds)
        else -> "${remainingSeconds}s"
    }
}

}
