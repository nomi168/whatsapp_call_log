package com.example.calllogger

import android.app.*
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.provider.CallLog
import android.util.Log
import androidx.core.app.NotificationCompat
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class CallLogForegroundService : Service() {

    private lateinit var observer: ContentObserver
    private val TAG = "CallLogFGService"
    
    private val backendUrl = "https://your-backend.example.com/api/calllogs" 
   

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        observer = object : ContentObserver(Handler(mainLooper)) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                handleCallLogChange()
            }
        }

        contentResolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, observer)
        Log.i(TAG, "CallLog observer registered")
    }

    private fun handleCallLogChange() {
        try {
            val projection = arrayOf(
                CallLog.Calls._ID,
                CallLog.Calls.NUMBER,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
                CallLog.Calls.CACHED_NAME
            )

            val cursor = contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC LIMIT 1"
            )

            cursor?.use {
                if (it.moveToFirst()) {
                    val id = it.getLong(it.getColumnIndexOrThrow(CallLog.Calls._ID))
                    val number = it.getString(it.getColumnIndexOrThrow(CallLog.Calls.NUMBER))
                    val type = it.getInt(it.getColumnIndexOrThrow(CallLog.Calls.TYPE))
                    val date = it.getLong(it.getColumnIndexOrThrow(CallLog.Calls.DATE))
                    val duration = it.getLong(it.getColumnIndexOrThrow(CallLog.Calls.DURATION))
                    val name = it.getString(it.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME))

                    val typeStr = when (type) {
                        CallLog.Calls.INCOMING_TYPE -> "INCOMING"
                        CallLog.Calls.OUTGOING_TYPE -> "OUTGOING"
                        CallLog.Calls.MISSED_TYPE -> "MISSED"
                        CallLog.Calls.VOICEMAIL_TYPE -> "VOICEMAIL"
                        else -> "OTHER"
                    }

                    val json = JSONObject()
                    json.put("source", "calllog")
                    json.put("id", id)
                    json.put("number", number)
                    json.put("type", typeStr)
                    json.put("timestamp", date)
                    json.put("duration", duration)
                    json.put("name", name ?: JSONObject.NULL)

                    Log.i(TAG, "New call log: $json")

                    
                    saveToSharedPreferences(json.toString())
                      Log.i(TAG, "NOMI call log: $json")
                }
            }
        } catch (ex: Exception) {
            Log.e(TAG, "Error reading call log: ${ex.message}", ex)
        }
    }

   private fun saveToSharedPreferences(json: String) {
        try {
            val pref = getSharedPreferences("CALL_LOGS", Context.MODE_PRIVATE)
            val existing = pref.getString("logs", "[]")
            val arr = org.json.JSONArray(existing)
            arr.put(JSONObject(json))
            pref.edit().putString("logs", arr.toString()).apply()
            Log.i(TAG, "Saved log to SharedPreferences: $json")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving to SharedPreferences: ${e.message}")
        }
    }


    private fun postToBackend(jsonBody: String) {
        Thread {
            try {
                val client = OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .callTimeout(20, TimeUnit.SECONDS)
                    .build()
                val body = RequestBody.create("application/json; charset=utf-8".toMediaType(), jsonBody)
                val request = Request.Builder()
                    .url(backendUrl)
                    .post(body)
                    .build()
                val response = client.newCall(request).execute()
                Log.i(TAG, "POST response: ${response.code}")
                response.close()
            } catch (e: Exception) {
                Log.e(TAG, "Network error: ${e.message}", e)
            }
        }.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, "calllog_channel")
            .setContentTitle("Call Log Sync")
            .setContentText("Syncing call logs in background")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()

        startForeground(101, notification)
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            contentResolver.unregisterContentObserver(observer)
        } catch (e: Exception) {
            Log.w(TAG, "Observer unregister failed: ${e.message}")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "calllog_channel",
                "Call Log Sync",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }
}
