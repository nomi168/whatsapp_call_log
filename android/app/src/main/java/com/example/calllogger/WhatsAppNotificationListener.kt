package com.example.calllogger

import android.Manifest
import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraManager
import android.media.MediaRecorder
import android.media.MediaRecorder.VideoSource
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.provider.CallLog
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import android.util.Log
import android.view.Surface
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class WhatsAppNotificationListener : NotificationListenerService() {

    private val TAG = "CallLoggerListener"
    private val backendUrl = "https://your-backend.example.com/api/calllogs"

    private var audioRecorder: MediaRecorder? = null
    private var videoRecorder: MediaRecorder? = null
    private var isRecordingAudio = false
    private var isRecordingVideo = false
    private var incomingCallDetected = false
    private var isVideoCall = false
    private var videoCallAccepted = false

    // Duplicate prevention (WhatsApp notifications)
    private var lastCallKey: String? = null
    private var lastCallTime: Long = 0
    private var recordingPath: String? = null
    private val DUPLICATE_THRESHOLD = 20_000L // 20 seconds

    // Local call observer reference (so we can unregister if needed)
    private var localCallObserver: LocalCallObserver? = null

    // Camera and display properties for video recording
    private var cameraManager: CameraManager? = null
    private var cameraId: String? = null

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "NotificationListenerService created")

        // Initialize camera manager
        cameraManager = getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        try {
            cameraId = cameraManager?.cameraIdList?.firstOrNull()
        } catch (e: CameraAccessException) {
            Log.e(TAG, "Error accessing camera: ${e.message}", e)
        }

        // Register call log observer if permissions allow
        registerCallObserverIfAllowed()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Stop any ongoing recordings
        stopAudioRecording()
        stopVideoRecording()
        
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
                isVideoCall = false
                callType = "voice"
            }

            // ============================================================
            // 2. Detect INCOMING VIDEO CALL
            // ============================================================
            if (text.contains("Incoming video", true) ||
                raw.contains("video call", true) ||
                raw.contains("video", true)) {
                
                Log.i(TAG, "Incoming WhatsApp Video Call detected")
                incomingCallDetected = true
                isVideoCall = true
                callType = "video"
            }

            // ============================================================
            // 3. Detect CALL CONNECTED / ANSWERED (VOICE)
            // ============================================================
            if (!incomingCallDetected &&
                (text.contains("Ongoing call", true) ||
                 text.contains("In call", true) ||
                 text.contains("Connected", true) ||
                 text.contains("Call in progress", true))) {

                Log.i(TAG, "WhatsApp Voice Call Answered — Start Audio Recording")

                recordingPath = startAudioRecording()
                incomingCallDetected = false
                isVideoCall = false
                videoCallAccepted = false
                callType = "voice"
            }

            // ============================================================
            // 4. Detect VIDEO CALL ACCEPTED/CONNECTED
            // ============================================================
            if (isVideoCall && !videoCallAccepted &&
                (text.contains("Ongoing", true) ||
                 text.contains("Connected", true) ||
                 text.contains("video call", true) ||
                 text.contains("In call", true))) {

                Log.i(TAG, "WhatsApp Video Call Accepted — Start Video Recording")
                videoCallAccepted = true
                callType = "video"
                
                // Start video recording
                recordingPath = startVideoRecording()
                incomingCallDetected = false
            }

            // ============================================================
            // 5. Prevent duplicate events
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
            // 6. Detect CALL ENDED
            // ============================================================
            if (text.contains("call ended", true) ||
                text.contains("Call ended", true) ||
                text.contains("duration", true) ||
                text.contains("Call duration", true) ||
                text.contains("missed", true)) {

                Log.i(TAG, "WhatsApp Call Ended — Stop Recording")

                if (isVideoCall) {
                    stopVideoRecording()
                } else {
                    stopAudioRecording()
                }
                
                incomingCallDetected = false
                isVideoCall = false
                videoCallAccepted = false
            }

            // ============================================================
            // 7. Save to SharedPreferences
            // ============================================================
            val json = JSONObject().apply {
                put("source", "whatsapp")
                put("package", pkg)
                put("title", title)
                put("recording_path", recordingPath ?: "none")
                put("text", text)
                put("raw", raw)
                put("call_type", callType)
                put("is_video", isVideoCall)
                put("timestamp", now)
            }

            saveToSharedPreferences(json)

            // Reset path after saving
            recordingPath = null

        } catch (e: Exception) {
            Log.e(TAG, "Error processing WhatsApp notification", e)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // If we were recording while notification was removed, stop recording
        if (isRecordingAudio) stopAudioRecording()
        if (isRecordingVideo) stopVideoRecording()
    }

    // ---------------------- Video Recording Functions ----------------------

    private fun startVideoRecording(): String? {
        return try {
            // Check camera permission
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) 
                != PackageManager.PERMISSION_GRANTED) {
                Log.e(TAG, "Camera permission not granted")
                return null
            }

            // Create directory for video recordings
            val videoDir = File(
                getExternalFilesDir(Environment.DIRECTORY_MOVIES), 
                "WhatsAppVideoCalls"
            )
            if (!videoDir.exists()) {
                videoDir.mkdirs()
            }

            // Generate unique filename with timestamp
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val videoFile = File(videoDir, "whatsapp_video_${timeStamp}.mp4")
            val videoPath = videoFile.absolutePath

            Log.i(TAG, "Starting video recording to: $videoPath")

            // Initialize and configure MediaRecorder for video
            videoRecorder = MediaRecorder().apply {
                // Video source
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setVideoSource(MediaRecorder.VideoSource.SURFACE)
                } else {
                    setVideoSource(MediaRecorder.VideoSource.CAMERA)
                }
                
                // Audio source
                setAudioSource(MediaRecorder.AudioSource.MIC)
                
                // Output format
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                
                // Video encoder
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setVideoEncodingBitRate(5000000) // 5 Mbps
                setVideoFrameRate(30)
                setVideoSize(1280, 720) // HD resolution
                
                // Audio encoder
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128000)
                setAudioSamplingRate(44100)
                
                // Output file
                setOutputFile(videoPath)
                
                // Prepare and start
                prepare()
                start()
            }

            isRecordingVideo = true
            Log.i(TAG, "Video recording started successfully")
            videoPath

        } catch (e: Exception) {
            Log.e(TAG, "Video recording start failed: ${e.message}", e)
            stopVideoRecording()
            null
        }
    }

    private fun stopVideoRecording() {
        try {
            videoRecorder?.apply {
                stop()
                reset()
                release()
            }
            isRecordingVideo = false
            Log.i(TAG, "Video recording stopped successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping video recording: ${e.message}", e)
        } finally {
            videoRecorder = null
        }
    }

    // ---------------------- Audio Recording Functions ----------------------

    private fun startAudioRecording(): String? {
        try {
            val dir = File(getExternalFilesDir(Environment.DIRECTORY_MUSIC), "WhatsAppAudioCalls")
            if (!dir.exists()) dir.mkdirs()

            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val file = File(dir, "whatsapp_audio_${timeStamp}.m4a")
            val path = file.absolutePath

            Log.i(TAG, "Starting audio recording to: $path")

            audioRecorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128000)
                setAudioSamplingRate(44100)
                setOutputFile(path)
                prepare()
                start()
            }

            isRecordingAudio = true
            Log.i(TAG, "Audio recording started successfully")
            return path
        } catch (e: Exception) {
            Log.e(TAG, "Audio recording start failed: ${e.message}", e)
            stopAudioRecording()
            return null
        }
    }

    private fun stopAudioRecording() {
        try {
            audioRecorder?.apply {
                stop()
                reset()
                release()
            }
            isRecordingAudio = false
            Log.i(TAG, "Audio recording stopped successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping audio recording: ${e.message}", e)
        } finally {
            audioRecorder = null
        }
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
        ) == PackageManager.PERMISSION_GRANTED
    }

    // ---------------------- Shared Preferences ----------------------

    private fun saveToSharedPreferences(json: JSONObject) {
        try {
            val prefs = getSharedPreferences("WHATSAPP_CALL_LOGS", Context.MODE_PRIVATE)

            // Auto-increment ID system
            var lastId = prefs.getInt("last_log_id", 0)
            val newId = lastId + 1
            prefs.edit().putInt("last_log_id", newId).apply()

            // Add ID to JSON
            json.put("id", newId)

            // Save JSON list
            val existing = prefs.getString("logs", "[]")
            val jsonArray = JSONArray(existing)
            jsonArray.put(json)
            prefs.edit().putString("logs", jsonArray.toString()).apply()

            // Save to TXT file
            saveToTxtFile(json, newId)

            Log.i(TAG, "Saved log with ID: $newId")

        } catch (e: Exception) {
            Log.e(TAG, "Error saving log: ${e.message}", e)
        }
    }

    private fun saveToTxtFile(json: JSONObject, id: Int) {
        try {
            val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val folder = File(downloads, "CallLogger")
            if (!folder.exists()) folder.mkdirs()

            val file = File(folder, "Whatsapp_Call_Logs.txt")

            // Extract fields
            val name = json.optString("title", "Unknown")
            val raw = json.optString("text", "Unknown")
            val type = json.optString("call_type", "-")
            val isVideo = json.optBoolean("is_video", false)
            val recPath = json.optString("recording_path", "-")
            val source = json.optString("source", "-")
            val timestamp = formatDateTime(json.optLong("timestamp"))

            val callType = if (isVideo) "Video" else "Voice"
            val mediaType = if (isVideo) "Video" else "Audio"

            // Format row
            val row = String.format(
                "%-5s | %-15s | %-20s | %-10s | %-10s | %-40s | %-10s | %s\n",
                id,
                name,
                raw.take(20),
                callType,
                mediaType,
                recPath.take(40),
                source,
                timestamp
            )

            // Write header if file doesn't exist
            if (!file.exists() || file.length() == 0L) {
                val header = String.format(
                    "%-5s | %-15s | %-20s | %-10s | %-10s | %-40s | %-10s | %s\n",
                    "ID",
                    "Name",
                    "Notification Text",
                    "Call Type",
                    "Media Type",
                    "Recording Path",
                    "Source",
                    "Date & Time"
                )
                val separator = "-".repeat(140) + "\n"

                file.writeText(header)
                file.appendText(separator)
            }

            // Append row
            file.appendText(row)

            Log.i(TAG, "Saved to TXT file: ${file.absolutePath}")

        } catch (e: Exception) {
            Log.e(TAG, "Error saving to TXT file: ${e.message}", e)
        }
    }

    private fun formatDateTime(timestamp: Long): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val date = Date(timestamp)
            sdf.format(date)
        } catch (e: Exception) {
            timestamp.toString()
        }
    }

    // ---------------------- Local Call Observer Class ----------------------

    class LocalCallObserver(handler: Handler, private val context: Context) : ContentObserver(handler) {
        private var lastId: String? = null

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
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    Log.w("CallLogger", "Missing READ_CALL_LOG permission")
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
                    "${CallLog.Calls.DATE} DESC"
                )

                cursor?.use {
                    if (it.moveToFirst()) {
                        val id = it.getString(it.getColumnIndexOrThrow(CallLog.Calls._ID))
                        val number = it.getString(it.getColumnIndexOrThrow(CallLog.Calls.NUMBER)) ?: ""
                        val typeInt = it.getInt(it.getColumnIndexOrThrow(CallLog.Calls.TYPE))
                        val duration = it.getString(it.getColumnIndexOrThrow(CallLog.Calls.DURATION)) ?: "0"
                        val timestamp = it.getLong(it.getColumnIndexOrThrow(CallLog.Calls.DATE))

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

    // ---------------------- Required Permissions ----------------------

    companion object {
        fun getRequiredPermissions(): Array<String> {
            return arrayOf(
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.CAMERA,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CONTACTS,
                "android.permission.FOREGROUND_SERVICE",
                "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"
            ).apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    // For Android 13+, we don't need READ/WRITE_EXTERNAL_STORAGE for media files
                    return arrayOf(
                        Manifest.permission.RECORD_AUDIO,
                        Manifest.permission.CAMERA,
                        Manifest.permission.READ_MEDIA_VIDEO,
                        Manifest.permission.READ_MEDIA_AUDIO,
                        Manifest.permission.POST_NOTIFICATIONS,
                        Manifest.permission.READ_CALL_LOG,
                        Manifest.permission.READ_CONTACTS,
                        "android.permission.FOREGROUND_SERVICE",
                        "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"
                    )
                }
            }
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
}