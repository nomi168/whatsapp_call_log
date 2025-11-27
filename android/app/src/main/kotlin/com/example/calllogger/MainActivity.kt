package com.example.calllogger

import android.Manifest
import org.json.JSONArray
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {

    private val CHANNEL = "com.example.calllogger/service"
    private val REQUEST_CALLLOG = 1234

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)
            .setMethodCallHandler { call, result ->
                when (call.method) {

                    // =======================
                    // GET WHATSAPP LOGS
                    // =======================
                    "getWhatsAppLogs" -> {
                        val prefs = getSharedPreferences("WHATSAPP_CALL_LOGS", Context.MODE_PRIVATE)
                        val logs = prefs.getString("logs", "[]")
                        result.success(logs)
                    }
                      "deleteLogByIndex" -> {
                    val index = call.argument<Int>("index")!!
                    deleteLogByIndex(index)
                    result.success("deleted")
                }
                   
                    // =======================
                    // START FOREGROUND SERVICE
                    // =======================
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
                        result.success(true)
                    }
                    // =======================
                    // REQUEST CALL LOG PERMISSION
                    // =======================
                    "requestReadCallLogPermission" -> {
                        requestReadCallLogPermission()
                        result.success(isCallLogPermissionGranted())
                    }

                    // =======================
                    // GET SAVED CALL LOGS
                    // =======================
                    "getSavedCallLogs" -> {
                        val pref = getSharedPreferences("CALL_LOGS", Context.MODE_PRIVATE)
                        result.success(pref.getString("logs", "[]"))
                    }

                    else -> result.notImplemented()
                }
            }
    }

    // =============================================================
    // BACKGROUND SERVICE HANDLERS
    // =============================================================

    private fun openNotificationAccess() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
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
  
   private fun deleteLogByIndex(index: Int) {
        val prefs = getSharedPreferences("WHATSAPP_CALL_LOGS", Context.MODE_PRIVATE)
        val existing = prefs.getString("logs", "[]")
        val array = JSONArray(existing)

        if (index >= 0 && index < array.length()) {
            array.remove(index)
            prefs.edit().putString("logs", array.toString()).apply()
        }
    }

}
