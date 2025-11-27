import 'package:calllogger/features/dashboard/data/model/whatsapp_call_log.dart';
import 'package:calllogger/features/dashboard/presentation/controller/call_log_controller.dart';
import 'package:flutter/material.dart';
import 'package:get/get.dart';

class WhatsAppLogsPage extends StatefulWidget {
  const WhatsAppLogsPage({super.key});

  @override
  State<WhatsAppLogsPage> createState() => _WhatsAppLogsPageState();
}

class _WhatsAppLogsPageState extends State<WhatsAppLogsPage>
    with TickerProviderStateMixin {
  @override
  Widget build(BuildContext context) {
    return GetBuilder<CallLogController>(
      init: CallLogController(),
      builder: (controller) {
        return RefreshIndicator(
          triggerMode: RefreshIndicatorTriggerMode.anywhere,
          color: Colors.green.withValues(alpha: 0.5),
          onRefresh: () async {
            await controller.getWhatsAppLogsList();
          },
          child: Scaffold(
            backgroundColor: Colors.grey.shade100,
            appBar: AppBar(
              backgroundColor: Colors.white,
              title: const Text("Call Logs"),
              elevation: 2,
            ),

            // -------------------------------------------------------------
            // Conditional UI (NO ERRORS)
            // -------------------------------------------------------------
            body: controller.isLoading
                ? ListView.builder(
                    itemCount: 8,
                    itemBuilder: (_, __) => shimmerCard(),
                  )
                : controller.logList.isEmpty
                    ? emptyStateUI()
                    : ListView.builder(
                        itemCount: controller.logList.length,
                        padding: const EdgeInsets.all(12),
                        itemBuilder: (context, index) {
                          WhatsAppLogModel log = controller.logList[index];

                          return AnimatedSlide(
                            offset: const Offset(0, 0.1),
                            duration:
                                Duration(milliseconds: 300 + (index * 80)),
                            curve: Curves.easeOut,
                            child: AnimatedOpacity(
                              duration:
                                  Duration(milliseconds: 300 + (index * 80)),
                              opacity: 1,
                              child: logCard(log,index,controller),
                            ),
                          );
                        },
                      ),
          ),
        );
      },
    );
  }

  // ----------------------------------------------------------------------
  // Empty State UI (Professional)
  // ----------------------------------------------------------------------
  Widget emptyStateUI() {
    return Center(
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          Icon(Icons.call_missed_outgoing,
              size: 90, color: Colors.grey.shade400),
          const SizedBox(height: 15),
          Text(
            "No WhatsApp Logs Found",
            style: TextStyle(
              fontSize: 18,
              fontWeight: FontWeight.w600,
              color: Colors.grey.shade700,
            ),
          ),
          const SizedBox(height: 5),
          Text(
            "Your call logs will appear here automatically.",
            style: TextStyle(color: Colors.grey.shade500),
          ),
        ],
      ),
    );
  }

  // ----------------------------------------------------------------------
  // Card UI
  // ----------------------------------------------------------------------
  Widget logCard(WhatsAppLogModel log, int index, CallLogController controller) {
  return Container(
    margin: const EdgeInsets.only(bottom: 14),
    padding: const EdgeInsets.all(16),
    decoration: BoxDecoration(
      color: Colors.white,
      borderRadius: BorderRadius.circular(18),
      boxShadow: [
        BoxShadow(
          color: Colors.black12,
          blurRadius: 12,
          offset: const Offset(0, 4),
        )
      ],
    ),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            CircleAvatar(
              radius: 24,
              backgroundColor: Colors.green.withValues(alpha: .2),
              child: Icon(
                log.callType == 'voice'
                    ? Icons.phone
                    : log.callType == 'message'
                        ? Icons.message
                        : Icons.video_call,
                color: Colors.green,
              ),
            ),
            const SizedBox(width: 12),

            Expanded(
              child: Text(
                log.title ?? "Unknown Contact",
                style: const TextStyle(
                    fontWeight: FontWeight.w700, fontSize: 16),
              ),
            ),

            // DELETE BUTTON
            // IconButton(
            //   icon: const Icon(Icons.delete, color: Colors.red),
            //   onPressed: ()  {
            //      controller.deleteWhatsAppLog(index);
            //   },
            // ),
          ],
        ),

        const SizedBox(height: 12),
        Text(log.raw ?? "", style: TextStyle(color: Colors.grey.shade600)),
        const SizedBox(height: 14),
        Divider(height: 1, color: Colors.grey.shade200),
        const SizedBox(height: 10),

        Row(
          children: [
            Icon(Icons.access_time, size: 16, color: Colors.grey.shade500),
            const SizedBox(width: 4),
            Text(
              DateTime.fromMillisecondsSinceEpoch(log.timestamp ?? 0)
                  .toLocal()
                  .toString(),
              style: TextStyle(fontSize: 12, color: Colors.grey.shade600),
            ),
            const Spacer(),
            Text(
              log.callType ?? '',
              style: const TextStyle(
                fontSize: 12,
                fontWeight: FontWeight.w600,
                color: Colors.green,
              ),
            ),
          ],
        ),
      ],
    ),
  );
}


  // ----------------------------------------------------------------------
  // Modern Shimmer Card
  // ----------------------------------------------------------------------
  Widget shimmerCard() {
    return Container(
      margin: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
      height: 110,
      decoration: BoxDecoration(
        color: Colors.grey.shade300,
        borderRadius: BorderRadius.circular(18),
      ),
    );
  }
}
