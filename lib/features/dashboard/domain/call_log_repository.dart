import 'package:calllogger/features/dashboard/data/datasource/remote_call_log_datasource.dart';
import 'package:calllogger/features/dashboard/data/model/local_call_log.dart';
import 'package:calllogger/features/dashboard/data/model/whatsapp_call_log.dart';

class CallLogRepository {
  CallLogRepository._privateController();
  static final CallLogRepository _logRepository =
      CallLogRepository._privateController();
  factory CallLogRepository() {
    return _logRepository;
  }
  final RemoteCallLogDatasource _datasource = RemoteCallLogDatasource();
  Future<List<WhatsAppLogModel>> getWhatsAppLogs() async {
    try {
      return await _datasource.getWhatsAppLogs();
    } catch (e) {
      rethrow;
    }
  }

  Future<List<CallLogModel>> getLocalLogs() async {
    try {
      return await _datasource.getLocalLogs();
    } catch (e) {
      rethrow;
    }
  }
}
