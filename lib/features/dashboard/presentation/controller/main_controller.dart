import 'package:calllogger/features/dashboard/presentation/screens/main_screen.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:get/get.dart';

class MainController extends GetxController {
  bool serviceRunning = false;
  String status = 'stopped';

  Future<void> requestPermissions() async {
    // Request READ_CALL_LOG and READ_PHONE_STATE
    // final statuses = await [
    //   Permission.phone,
    //   Permission.notification, // for completeness — not always needed
    //   Permission.sms,
    // ].request();

    // READ_CALL_LOG is a separate Android permission not directly in permission_handler for all versions.
    // We'll request via platform channel if needed.
    try {
      final granted =
          await platform.invokeMethod<bool>('requestReadCallLogPermission') ??
              false;
      debugPrint('Native READ_CALL_LOG permission: $granted');
    } on PlatformException catch (e) {
      debugPrint('Platform exception: $e');
    }
  }

  Future<bool> requestPermission() async {
    // Request READ_CALL_LOG and READ_PHONE_STATE
    // final statuses = await [
    //   Permission.phone,
    //   Permission.notification, // for completeness — not always needed
    //   Permission.sms,
    // ].request();

    // READ_CALL_LOG is a separate Android permission not directly in permission_handler for all versions.
    // We'll request via platform channel if needed.
    try {
      final granted =
          await platform.invokeMethod<bool>('requestReadCallLogPermission') ??
              false;
      debugPrint('Native READ_CALL_LOG permission: $granted');
      return true;
    } on PlatformException catch (e) {
      debugPrint('Platform exception: $e');
      return false;
    }
  }

  Future<void> openNotificationSettings() async {
    try {
      await platform.invokeMethod('openNotificationSettings');
    } on PlatformException catch (e) {
      debugPrint('error opening notification settings: $e');
    }
  }

  Future<bool> openNotificationSetting() async {
    try {
      final bool result =
          await platform.invokeMethod('openNotificationSettings');

      return result; // return true or false
    } on PlatformException catch (e) {
      debugPrint('Error opening notification settings: $e');
      return false;
    }
  }

  Future<void> startService() async {
    try {
      final started =
          await platform.invokeMethod<bool>('startForegroundService') ?? false;

      serviceRunning = started;
      status = started ? 'running' : 'failed to start';
      update();
    } catch (e) {
      status = 'error: $e';
      update();
    }
  }

  Future<void> stopService() async {
    try {
      final stopped =
          await platform.invokeMethod<bool>('stopForegroundService') ?? false;

      serviceRunning = !stopped;
      status = stopped ? 'stopped' : 'failed to stop';
      update();
    } on PlatformException catch (e) {
      status = 'error: ${e.message}';
      update();
    }
  }
}
