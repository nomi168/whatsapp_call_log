import 'dart:async';
import 'dart:io';

import 'package:calllogger/features/dashboard/data/model/local_call_log.dart';
import 'package:calllogger/features/dashboard/data/model/whatsapp_call_log.dart';
import 'package:calllogger/features/dashboard/domain/call_log_repository.dart';
import 'package:calllogger/features/dashboard/presentation/screens/main_screen.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:get/get.dart';
import 'package:just_audio/just_audio.dart';
import 'package:video_player/video_player.dart';

class CallLogController extends GetxController {
  final CallLogRepository _repository = CallLogRepository();
  List<WhatsAppLogModel> logList = [];
  List<CallLogModel> localLogList = [];
  bool isLoading = false;
  bool isLocalLoading = false;
  int colorIndex=0;
  // Audio player
  final AudioPlayer _audioPlayer = AudioPlayer();

  VideoPlayerController? _videoController;

  @override
  void onInit() {
    getWhatsAppLogsList();
    getLocalLogsList();
    super.onInit();
  }

  @override
  void onClose() {
    _audioPlayer.dispose();
    _videoController?.dispose();
    super.onClose();
  }

  Future<void> exportLogs() async {
    try {
      final result = await platform.invokeMethod('exportLogsToFile');
      if (result == true) {
        Get.snackbar(
          "Success",
          "Export requested — check Downloads.",
          snackPosition: SnackPosition.TOP,
          snackStyle: SnackStyle.FLOATING,
          backgroundColor: Colors.green.withValues(alpha: 0.9),
          colorText: Colors.white,
          margin: EdgeInsets.all(10),
          duration: Duration(seconds: 3),
          borderRadius: 8,
          icon: Icon(Icons.check_circle, color: Colors.white),
        );
      }
    } on PlatformException catch (e) {
      debugPrint('Export failed: ${e.message}');
    }
  }

  Future<void> startRecording() async {
    try {
      final result = await platform.invokeMethod('startRecording');
      if (result == true) {
        Get.snackbar(
          "Success",
          "Recording started",
          snackPosition: SnackPosition.TOP,
          snackStyle: SnackStyle.FLOATING,
          backgroundColor: Colors.green.withValues(alpha: 0.9),
          colorText: Colors.white,
          margin: EdgeInsets.all(10),
          duration: Duration(seconds: 3),
          borderRadius: 8,
          icon: Icon(Icons.check_circle, color: Colors.white),
        );
      }
    } on PlatformException catch (e) {
      debugPrint('Start recording failed: ${e.message}');
    }
  }

  Future<void> stopRecording() async {
    try {
      final result = await platform.invokeMethod('stopRecording');
      if (result == true) {
        Get.snackbar(
          "Success",
          "Recording stoped",
          snackPosition: SnackPosition.TOP,
          snackStyle: SnackStyle.FLOATING,
          backgroundColor: Colors.green.withValues(alpha: 0.9),
          colorText: Colors.white,
          margin: EdgeInsets.all(10),
          duration: Duration(seconds: 3),
          borderRadius: 8,
          icon: Icon(Icons.check_circle, color: Colors.white),
        );
      }
    } on PlatformException catch (e) {
      debugPrint('Stop recording failed: ${e.message}');
    }
  }

  void playFile(String path) async {
    try {
      if (!File(path).existsSync()) {
        debugPrint("File does not exist: $path");
        return;
      }

      await _audioPlayer.setFilePath(path);
      _audioPlayer.play();
    } catch (e) {
      debugPrint("Play error: $e");
    }
  }

  Future<void> deleteWhatsAppLog(int index) async {
    try {
      MethodChannel("com.example.calllogger/service").invokeMethod(
        "deleteLogByIndex",
        {"index": index},
      );

      await getWhatsAppLogsList(); // refresh UI
      update();
    } catch (e) {
      debugPrint("Delete error: $e");
    }
  }

  Future<void> playAudio(String path) async {
    try {
      await _audioPlayer.setFilePath(path);
      _audioPlayer.play();
    } catch (e) {
      debugPrint("Error playing audio: $e");
    }
  }

  void playVideo(String path) {
    _videoController?.dispose();
    _videoController = VideoPlayerController.file(File(path))
      ..initialize().then((_) {
        update();
        _videoController?.play();
      });
  }

  Future<void> getWhatsAppLogsList() async {
    logList.clear();
    isLoading = true;
    logList = await getWhatsAppLogs();
    logList.sort((a, b) {
      final t1 = a.timestamp ?? 0;
      final t2 = b.timestamp ?? 0;
      return t2.compareTo(t1);
    });
    isLoading = false;
    update();
  }

  Future<void> getLocalLogsList() async {
    localLogList.clear();
    isLocalLoading = true;
    localLogList = await getLocalLogs();
    localLogList.sort((a, b) {
      final t1 = a.timestamp ?? 0;
      final t2 = b.timestamp ?? 0;
      return t2.compareTo(t1);
    });
    isLocalLoading = false;
    localLogList;
    update();
  }

  Future<List<WhatsAppLogModel>> getWhatsAppLogs() async {
    try {
      return await _repository.getWhatsAppLogs();
    } catch (e) {
      return [];
    }
  }

  Future<List<CallLogModel>> getLocalLogs() async {
    try {
      return await _repository.getLocalLogs();
    } catch (e) {
      return [];
    }
  }
}
