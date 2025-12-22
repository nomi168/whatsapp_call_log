package com.example.calllogger

import android.Manifest
import android.app.Notification
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.provider.CallLog
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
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
    private var incomingCallDetected=false

    // Duplicate prevention (WhatsApp notifications)
    private var lastCallKey: String? = null
    private var lastCallTime: Long = 0
    private var recorderPath: String? = null
    private val DUPLICATE_THRESHOLD = 20_000L // 20 seconds

    // Local call observer reference (so we can unregister if needed)
    private var localCallObserver: LocalCallObserver? = null

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "NotificationListenerService created")

        // Register call log observer if permissions allow
        registerCallObserverIfAllowed()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Unregister observer when service is destroyed
        try {
            localCallObserver?.let {
                contentResolver.unregisterContentObserver(it)
                Log.i(TAG, "Local call observer unregistered")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error unregistering observer: ${e.message}")
        }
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

        // ============================================================
        // 1. Detect INCOMING VOICE CALL
        // ============================================================
        if (text.contains("Incoming voice call", true) ||
            text.contains("Incoming call", true) ||
            raw.contains("voice call", true)) {

            Log.i(TAG, "Incoming WhatsApp Voice Call detected")
            incomingCallDetected = true
            callType = "voice"
             Log.i(TAG, "Nomi")

            // No recording yet — wait for "Connected / Ongoing"
        }

        // ============================================================
        // 2. Detect CALL CONNECTED / ANSWERED
        // ============================================================
        if (!incomingCallDetected &&
            (text.contains("Ongoing call", true) ||
             text.contains("In call", true) ||
             text.contains("Connected", true) ||
             text.contains("Call in progress", true))) {

            Log.i(TAG, "WhatsApp Voice Call Answered — Start Recording")

            recorderPath = startAudioRecording()
            incomingCallDetected = false
            callType = "voice"
        }

        // ============================================================
        // 3. Detect VIDEO CALL
        // ============================================================
        if (raw.contains("Incoming video", true) ||
            raw.contains("video call", true)) {
            callType = "video"
        }

        // ============================================================
        // 4. Prevent duplicate events
        // ============================================================
        val now = System.currentTimeMillis()
        val callKey = "$title-$callType"

        if (callKey == lastCallKey && (now - lastCallTime) < DUPLICATE_THRESHOLD) {
            Log.i(TAG, "Duplicate WhatsApp notification — skipping")
            return
        }

        lastCallKey = callKey
        lastCallTime = now

        // ============================================================
        // 5. Detect CALL ENDED
        // ============================================================
        if (text.contains("call ended", true) ||
            text.contains("Call ended", true) ||
            text.contains("duration", true) ||
            text.contains("Call duration", true)) {

            Log.i(TAG, "WhatsApp Call Ended — Stop Recording")

            stopAudioRecording()
            incomingCallDetected = false
        }

        // ============================================================
        // 6. Save to SharedPreferences
        // ============================================================
        val json = JSONObject().apply {
            put("source", "whatsapp")
            put("package", pkg)
            put("title", title)
            put("recording_path", recorderPath ?: "none")
            put("text", text)
            put("raw", raw)
            put("call_type", callType)
            put("timestamp", now)
        }

        saveToSharedPreferences(json)

        // Reset path after saving
        recorderPath = null

    } catch (e: Exception) {
        Log.e(TAG, "Error processing WhatsApp notification", e)
    }
}


    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // If we were recording while notification was present, stop recording
        if (isRecording) stopAudioRecording()
    }

    // ---------------------- Local Call Observer ----------------------

    private fun registerCallObserverIfAllowed() {
        try {
            if (hasReadCallLogPermission()) {
                if (localCallObserver == null) {
                    localCallObserver = LocalCallObserver(Handler(), applicationContext)
                    contentResolver.registerContentObserver(
                        Uri.parse("content://call_log/calls"),
                        true,
                        localCallObserver!!
                    )
                    Log.i(TAG, "Local call observer registered")
                }
            } else {
                Log.w(TAG, "READ_CALL_LOG permission not granted; local calls won't be observed.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error registering call observer: ${e.message}", e)
        }
    }

    private fun hasReadCallLogPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.READ_CALL_LOG
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    class LocalCallObserver(handler: Handler, private val context: Context) : ContentObserver(handler) {
        private var lastId: String? = null

        // For API >= 24, onChange may include the uri; keep both overrides for compatibility
        override fun onChange(selfChange: Boolean) {
            super.onChange(selfChange)
            handleChange()
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            super.onChange(selfChange, uri)
            handleChange()
        }

        private fun handleChange() {
            try {
                // Permission check (defensive)
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    Log.w("CallLogger", "Missing READ_CALL_LOG permission — cannot read call log")
                    return
                }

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
    "${CallLog.Calls.DATE} DESC" // FIX: Removed LIMIT
)

                cursor?.use {
                    if (it.moveToFirst()) {
                        val id = it.getString(it.getColumnIndexOrThrow(CallLog.Calls._ID))
                        val number = it.getString(it.getColumnIndexOrThrow(CallLog.Calls.NUMBER)) ?: ""
                        val typeInt = it.getInt(it.getColumnIndexOrThrow(CallLog.Calls.TYPE))
                        val duration = it.getString(it.getColumnIndexOrThrow(CallLog.Calls.DURATION)) ?: "0"
                        val timestamp = it.getLong(it.getColumnIndexOrThrow(CallLog.Calls.DATE))

                        // Prevent duplicate processing of same call row
                        if (id == lastId) return
                        lastId = id

                        val type = when (typeInt) {
                            CallLog.Calls.INCOMING_TYPE -> "incoming"
                            CallLog.Calls.OUTGOING_TYPE -> "outgoing"
                            CallLog.Calls.MISSED_TYPE -> "missed"
                            else -> "unknown"
                        }

                        val json = JSONObject().apply {
                            put("source", "local")
                            put("number", number)
                            put("call_type", type)
                            put("duration", duration)
                            put("timestamp", timestamp)
                        }

                        // Save via helper (CallLogger assumed to exist in your project)
                        try {
                            CallLogger.saveCallLog(context, json)
                        } catch (e: Exception) {
                            // If CallLogger is not available, fallback to SharedPreferences storage
                            saveFallbackToPrefs(context, json)
                        }

                        Log.i("CallLogger", "Local call saved: $number - $type - $duration s")
                    }
                }
            } catch (e: Exception) {
                Log.e("CallLogger", "Error reading local call: ${e.message}", e)
            }
        }

        private fun saveFallbackToPrefs(ctx: Context, json: JSONObject) {
            try {
                val prefs = ctx.getSharedPreferences("LOCAL_CALL_LOGS", Context.MODE_PRIVATE)
                val existing = prefs.getString("logs", "[]")
                val arr = JSONArray(existing)
                arr.put(json)
                prefs.edit().putString("logs", arr.toString()).apply()
                Log.i("CallLogger", "Saved to fallback prefs: $json")
            } catch (ex: Exception) {
                Log.e("CallLogger", "Failed fallback save: ${ex.message}")
            }
        }
    }

    // ---------------------- Recording Functions ----------------------

private fun startAudioRecording(): String? {
    try {
        val dir = File(getExternalFilesDir(Environment.DIRECTORY_MUSIC), "Calls")
        if (!dir.exists()) dir.mkdirs()

        val file = File(dir, "call_${System.currentTimeMillis()}.m4a")
        val path = file.absolutePath

        recorder = MediaRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(128000)
            setAudioSamplingRate(44100)
            setOutputFile(path)
            prepare()
            start()
        }

        return path
    } catch (e: Exception) {
        Log.e(TAG, "Recording start failed", e)
        return null
    }
}

private fun stopAudioRecording() {
    try {
        recorder?.apply {
            stop()
            reset()
            release()
        }
    } catch (_: Exception) {}

    recorder = null
}


    // ---------------------- Shared Preferences ----------------------

private fun saveToSharedPreferences(json: JSONObject) {
    try {
        val prefs = getSharedPreferences("WHATSAPP_CALL_LOGS", Context.MODE_PRIVATE)

        // -----------------------------
        // 🔥 AUTO-INCREMENT ID SYSTEM
        // -----------------------------
        var lastId = prefs.getInt("last_log_id", 0)
        val newId = lastId + 1
        prefs.edit().putInt("last_log_id", newId).apply()

        // Also put ID inside JSON object
        json.put("id", newId)

        // -----------------------------
        // 🔥 SAVE JSON LIST IN SHARED PREF
        // -----------------------------
        val existing = prefs.getString("logs", "[]")
        val jsonArray = JSONArray(existing)
        jsonArray.put(json)
        prefs.edit().putString("logs", jsonArray.toString()).apply()

        // -----------------------------
        // 🔥 SAVE IN TXT FILE
        // -----------------------------
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val folder = File(downloads, "CallLogger")
        if (!folder.exists()) folder.mkdirs()

        val file = File(folder, "Whatsapp_Logs.txt")

        // Extract fields
        val name = json.optString("title", "Unknown")
        val raw = json.optString("text", "Unknown")
        val type = json.optString("call_type", "-")
        val recPath = json.optString("recording_path", "-")
        val source = json.optString("source", "-")
        val timestamp = formatDateTime(json.optLong("timestamp"))

        // ROW format including ID
        val row = String.format(
            "%-5s | %-15s | %-15s | %-10s | %-15s | %-10s | %s\n",
            newId,
            name,
            raw,
            type,
            recPath,
            source,
            timestamp
        )

        // Write header only first time
        if (!file.exists() || file.length() == 0L) {
            val header = String.format(
                "%-5s | %-15s | %-15s | %-10s | %-15s | %-10s | %s\n",
                "ID",
                "Name",
                "Number/Raw",
                "Call Type",
                "Audio Path",
                "Source",
                "Date & Time"
            )
            val separator = "-".repeat(100) + "\n"

            file.writeText(header)
            file.appendText(separator)
        }

        // Append new row with ID
        file.appendText(row)

        Log.i("CallLogger", "Saved to TXT: ${file.absolutePath}")
        Log.i("TAG", "Saved JSON: $json")

    } catch (e: Exception) {
        Log.e("CallLogger", "Error saving log: ${e.message}", e)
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



    // Optional helper to delete a WhatsApp saved log by index
    private fun deleteLogByIndex(index: Int) {
        try {
            val prefs = getSharedPreferences("WHATSAPP_CALL_LOGS", Context.MODE_PRIVATE)
            val existing = prefs.getString("logs", "[]")
            val array = JSONArray(existing)

            if (index >= 0 && index < array.length()) {
                array.remove(index)
                prefs.edit().putString("logs", array.toString()).apply()
                Log.i(TAG, "Deleted log at index: $index")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting saved log: ${e.message}", e)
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

    // ---------------------- Utilities ----------------------

    /**
     * Returns true if this app is the default dialer on Android (useful for Android 10+ calllog access)
     * Note: calling this from a service is fine, but to request change you must do it from an Activity.
     */
    private fun isDefaultDialer(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val tm = getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                val defaultPackage = tm?.defaultDialerPackage
                defaultPackage == packageName
            } else {
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "isDefaultDialer check failed: ${e.message}")
            false
        }
    }
}
