package com.example.calllogger

import android.content.Context
import android.app.Notification
import android.database.ContentObserver
import android.media.MediaRecorder
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.provider.CallLog
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class WhatsAppNotificationListener : NotificationListenerService() {

    private val TAG = "CallLoggerListener"
    private val backendUrl = "https://your-backend.example.com/api/calllogs"

    private var recorder: MediaRecorder? = null
    private var isRecording = false

    // Duplicate prevention
    private var lastCallKey: String? = null
    private var lastCallTime: Long = 0
    private val DUPLICATE_THRESHOLD = 20000L // 20 seconds

    override fun onCreate() {
        super.onCreate()
        // Register call log observer for local calls
        contentResolver.registerContentObserver(
            Uri.parse("content://call_log/calls"),
            true,
            LocalCallObserver(Handler(), applicationContext)
        )
        Log.i(TAG, "Local call observer registered")
    }

    // ---------------------- WhatsApp Notification ----------------------

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            val pkg = sbn.packageName ?: return
            if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return

            val notif = sbn.notification ?: return
            val extras = notif.extras

           val title = extras.getString(Notification.EXTRA_TITLE)
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
            val subText = extras.getString(Notification.EXTRA_SUB_TEXT)

            val raw = listOfNotNull(title, text, subText).joinToString(" | ")

            var callType = "message"
            if (raw.contains("voice call", ignoreCase = true) || raw.contains("Incoming call", ignoreCase = true)) {
                callType = "voice"
            }
            if (raw.contains("video call", ignoreCase = true) || raw.contains("Incoming video", ignoreCase = true)) {
                callType = "video"
            }

            val now = System.currentTimeMillis()
            val callKey = "$title-$callType"

            if (callKey == lastCallKey && (now - lastCallTime) < DUPLICATE_THRESHOLD) {
                Log.i(TAG, "Duplicate WhatsApp call detected – skipping")
                return
            }

            lastCallKey = callKey
            lastCallTime = now

            val json = JSONObject()
            json.put("source", "whatsapp")
            json.put("package", pkg)
            json.put("title", title)
            json.put("text", text)
            json.put("raw", raw)
            json.put("call_type", callType)
            json.put("timestamp", now)

            saveToSharedPreferences(json)

        } catch (e: Exception) {
            Log.e(TAG, "Error reading WhatsApp notification", e)
        }
    }

    // ---------------------- Local Call Observer ----------------------

    class LocalCallObserver(handler: Handler, private val context: Context) : ContentObserver(handler) {
        private var lastId: String? = null

        override fun onChange(selfChange: Boolean) {
            super.onChange(selfChange)
            try {
                val cursor = context.contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    arrayOf(
                        CallLog.Calls._ID,
                        CallLog.Calls.NUMBER,
                        CallLog.Calls.TYPE,
                        CallLog.Calls.DURATION,
                        CallLog.Calls.DATE
                    ),
                    null,
                    null,
                    CallLog.Calls.DATE + " DESC"
                )
                cursor?.use {
                    if (it.moveToFirst()) {
                        val id = it.getString(it.getColumnIndexOrThrow(CallLog.Calls._ID))
                        val number = it.getString(it.getColumnIndexOrThrow(CallLog.Calls.NUMBER))
                        val typeInt = it.getInt(it.getColumnIndexOrThrow(CallLog.Calls.TYPE))
                        val duration = it.getString(it.getColumnIndexOrThrow(CallLog.Calls.DURATION))
                        val timestamp = it.getLong(it.getColumnIndexOrThrow(CallLog.Calls.DATE))

                        // Prevent duplicate
                        if (id == lastId) return
                        lastId = id

                        val type = when (typeInt) {
                            CallLog.Calls.INCOMING_TYPE -> "incoming"
                            CallLog.Calls.OUTGOING_TYPE -> "outgoing"
                            CallLog.Calls.MISSED_TYPE -> "missed"
                            else -> "unknown"
                        }

                        val json = JSONObject()
                        json.put("source", "local")
                        json.put("number", number)
                        json.put("call_type", type)
                        json.put("duration", duration)
                        json.put("timestamp", timestamp)

                        CallLogger.saveCallLog(context, json)
                        Log.i("CallLogger", "Local call saved: $number - $type")
                    }
                }
            } catch (e: Exception) {
                Log.e("CallLogger", "Error reading local call: ${e.message}")
            }
        }
    }

    // ---------------------- Recording Functions ----------------------

    private fun startAudioRecording(): String {
        if (isRecording) stopAudioRecording()

        val dir = File(getExternalFilesDir(Environment.DIRECTORY_MUSIC), "Calls")
        if (!dir.exists()) dir.mkdirs()

        val file = File(dir, "call_${System.currentTimeMillis()}.mp4")
        val path = file.absolutePath

        recorder = MediaRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setOutputFile(path)
            try {
                prepare()
                start()
                isRecording = true
                Log.i(TAG, "Started recording audio to $path")
            } catch (e: IOException) {
                Log.e(TAG, "Error preparing recorder: ${e.message}")
            }
        }
        return path
    }

    private fun stopAudioRecording() {
        try {
            recorder?.apply {
                stop()
                release()
            }
            recorder = null
            isRecording = false
            Log.i(TAG, "Audio recording stopped")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping recording: ${e.message}")
        }
    }

    // ---------------------- Shared Preferences ----------------------

    private fun saveToSharedPreferences(json: JSONObject) {
        try {
            val prefs = getSharedPreferences("WHATSAPP_CALL_LOGS", Context.MODE_PRIVATE)
            val existing = prefs.getString("logs", "[]")
            val jsonArray = JSONArray(existing)
            jsonArray.put(json)
            prefs.edit().putString("logs", jsonArray.toString()).apply()
            Log.i(TAG, "Call log saved locally: $json")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving call log: ${e.message}")
        }
    }
   private fun deleteLogByIndex(index: Int) {
    val prefs = getSharedPreferences("WHATSAPP_CALL_LOGS", Context.MODE_PRIVATE)
    val existing = prefs.getString("logs", "[]")
    val array = JSONArray(existing)

    if (index >= 0 && index < array.length()) {
        array.remove(index)
        prefs.edit().putString("logs", array.toString()).apply()
        Log.i("WhatsAppLogs", "Deleted log at index: $index")
    }
}

    

    // ---------------------- Backend send (optional) ----------------------

    private fun postToBackend(jsonBody: String) {
        Thread {
            try {
                val client = OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .callTimeout(20, TimeUnit.SECONDS)
                    .build()

                val body = RequestBody.create(
                    "application/json; charset=utf-8".toMediaType(),
                    jsonBody
                )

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

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (isRecording) stopAudioRecording()
    }
}
