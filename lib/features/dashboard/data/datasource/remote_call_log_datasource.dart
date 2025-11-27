import 'dart:convert';

import 'package:calllogger/features/dashboard/data/model/whatsapp_call_log.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

class RemoteCallLogDatasource {
  RemoteCallLogDatasource._privateController();
  static final RemoteCallLogDatasource _callLogDatasource =
      RemoteCallLogDatasource._privateController();
  factory RemoteCallLogDatasource() {
    return _callLogDatasource;
  }
  static const _platform = MethodChannel('com.example.calllogger/service');
  Future<List<WhatsAppLogModel>> getWhatsAppLogs() async {
    try {
      final logsJson = await _platform.invokeMethod<String>('getWhatsAppLogs');

      if (logsJson != null) {
        final jsonArray = jsonDecode(logsJson) as List;
        return jsonArray
            .map((e) => WhatsAppLogModel.fromJson(e as Map<String, dynamic>))
            .toList();
      } else {
        return [];
      }
    } catch (e) {
      debugPrint("Error fetching WhatsApp logs: $e");
      rethrow;
    }
  }
}
