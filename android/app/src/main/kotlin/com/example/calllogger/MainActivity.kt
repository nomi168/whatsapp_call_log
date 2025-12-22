package com.example.calllogger

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker
import androidx.core.app.NotificationManagerCompat
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import org.json.JSONArray
import org.json.JSONObject
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import android.os.Bundle





class MainActivity : FlutterActivity() {

    private val CHANNEL = "com.example.calllogger/service"
    private val REQUEST_CALLLOG = 1234
    private val REQUEST_CODE_PERMISSIONS = 5678 // Added constant
    companion object {
    var instance: MainActivity? = null
}

override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    instance = this
}

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)
            .setMethodCallHandler { call, result ->
                when (call.method) {

                    "getWhatsAppLogs" -> {
                        val prefs = getSharedPreferences("WHATSAPP_CALL_LOGS", Context.MODE_PRIVATE)
                        val logs = prefs.getString("logs", "[]")
                        result.success(logs)
                    }

                    "getLocalLogs" -> {
                        val logs = getLocalLogsFromPrefs()
                        result.success(logs)
                    }

                    "getLocalCallsLogs" -> {
                        val logs = getLocalCallsLogsFromPrefs()
                        result.success(logs)
                    }

                    "deleteLogByIndex" -> {
                        val index = call.argument<Int>("index") ?: -1
                        if (index >= 0) deleteLogByIndex(index)
                        result.success("deleted")
                    }

                    "startForegroundService" -> {
                        val intent = Intent(this, CallLogForegroundService::class.java)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            ContextCompat.startForegroundService(this, intent)
                        } else {
                            startService(intent)
                        }
                        result.success(true)
                    }

                    "stopForegroundService" -> {
                        val intent = Intent(this, CallLogForegroundService::class.java)
                        stopService(intent)
                        result.success(true)
                    }

                    "openNotificationSettings" -> {
                         val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                         intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                         startActivity(intent)
                    }

                    "isNotificationEnabled" -> {
                        val enabled = isNotificationServiceEnabled(this)
                        result.success(enabled)
                    }

                    "requestReadCallLogPermission" -> {
                        requestReadCallLogPermission()
                        result.success(isCallLogPermissionGranted())
                    }

                    "requestPermissions" -> {
                        val allGranted = requestAllPermissions()
                        result.success(allGranted)
                    }

                    "getSavedCallLogs" -> {
                        val pref = getSharedPreferences("CALL_LOGS", Context.MODE_PRIVATE)
                        result.success(pref.getString("logs", "[]"))
                    }

                    else -> result.notImplemented()
                }
            }
    }

    private fun requestAllPermissions(): Boolean {
        val permissions = arrayOf(
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.MANAGE_EXTERNAL_STORAGE
        )

        val notGranted = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        return if (notGranted.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, notGranted.toTypedArray(), REQUEST_CODE_PERMISSIONS)
            false // Will request, check later
        } else {
            true // Already granted
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CODE_PERMISSIONS) {
            val granted = grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            // Optionally send result to Flutter if needed
        }
    }

    private fun requestReadCallLogPermission() {
        if (!isCallLogPermissionGranted()) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.READ_CALL_LOG),
                REQUEST_CALLLOG
            )
        }
    }

    private fun isCallLogPermissionGranted(): Boolean {
        val check = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG)
        return check == PermissionChecker.PERMISSION_GRANTED
    }

    private fun getLocalLogsFromPrefs(): String {
        val prefs = getSharedPreferences("LOCAL_CALL_LOGS", Context.MODE_PRIVATE)
        return prefs.getString("logs", "[]") ?: "[]"
    }

    private fun getLocalCallsLogsFromPrefs(): String {
        val prefs = getSharedPreferences("CALL_LOGS", Context.MODE_PRIVATE)
        return prefs.getString("logs", "[]") ?: "[]"
    }

    private fun deleteLogByIndex(index: Int) {
        val prefs = getSharedPreferences("WHATSAPP_CALL_LOGS", Context.MODE_PRIVATE)
        val existing = prefs.getString("logs", "[]")
        val array = JSONArray(existing)

        if (index >= 0 && index < array.length()) {
            array.remove(index)
            prefs.edit().putString("logs", array.toString()).apply()
        }
    }
private fun isNotificationServiceEnabled(context: Context): Boolean {
    val cn = ComponentName(context, WhatsAppNotificationListener::class.java)

    val flat = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    )

    return flat?.contains(cn.flattenToString()) ?: false
}    
}
