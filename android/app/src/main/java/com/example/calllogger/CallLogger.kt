package com.example.calllogger

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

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
            Log.i("CallLogger", "Call log saved successfully $json")
        } catch (e: Exception) {
            Log.e("CallLogger", "Error saving call log: ${e.message}")
        }
    }
}
