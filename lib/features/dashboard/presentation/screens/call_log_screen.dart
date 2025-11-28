import 'package:calllogger/features/dashboard/data/model/local_call_log.dart';
import 'package:calllogger/features/dashboard/data/model/whatsapp_call_log.dart';
import 'package:calllogger/features/dashboard/presentation/controller/call_log_controller.dart';
import 'package:flutter/gestures.dart';
import 'package:flutter/material.dart';
import 'package:get/get.dart';
import 'package:intl/intl.dart';

class WhatsAppLogsPage extends StatefulWidget {
  const WhatsAppLogsPage({super.key});

  @override
  State<WhatsAppLogsPage> createState() => _WhatsAppLogsPageState();
}

class _WhatsAppLogsPageState extends State<WhatsAppLogsPage>
    with TickerProviderStateMixin {
  late TabController tabController;

  @override
  void initState() {
    super.initState();
    tabController = TabController(length: 2, vsync: this);

    /// Load Local Call Logs by default
    Get.put(CallLogController()).getWhatsAppLogsList();
  }

  @override
  Widget build(BuildContext context) {
    return GetBuilder<CallLogController>(
      builder: (controller) {
        return Scaffold(
          backgroundColor: Colors.grey.shade100,
          appBar: AppBar(
            backgroundColor: Colors.white,
            title: const Text("Call Logs"),
            elevation: 2,
            bottom: TabBar(
              splashFactory: NoSplash.splashFactory,
              physics: NeverScrollableScrollPhysics(),
              dragStartBehavior: DragStartBehavior.down,
              controller: tabController,
              labelColor:
                  controller.colorIndex == 0 ? Colors.blue : Colors.green,
              unselectedLabelColor: Colors.grey,
              indicatorColor:
                  controller.colorIndex == 0 ? Colors.blue : Colors.green,
              tabs: const [
                Tab(text: "Local Call Logs"),
                Tab(text: "WhatsApp Logs"),
              ],
              onTap: (index) {
                if (index == 0) {
                  controller.colorIndex = index;
                  controller.getLocalLogsList();

                  controller.update();
                } else {
                  controller.colorIndex = index;
                  controller.getWhatsAppLogsList();

                  controller.update();
                }
              },
            ),
          ),
          body: TabBarView(
            controller: tabController,
            physics: NeverScrollableScrollPhysics(),
            children: [
              /// ---------------------------------------------------------------
              /// TAB 1 → LOCAL CALL LOGS
              /// ---------------------------------------------------------------
              localCallLogsUI(controller),

              /// ---------------------------------------------------------------
              /// TAB 2 → WHATSAPP CALL LOGS (your full UI)
              /// ---------------------------------------------------------------
              whatsappCallLogsUI(controller),
            ],
          ),
        );
      },
    );
  }

  // ----------------------------------------------------------------------
  // LOCAL CALL LOGS UI (Tab 1)
  // ----------------------------------------------------------------------
  Widget localCallLogsUI(CallLogController controller) {
    return RefreshIndicator(
      backgroundColor: Colors.blue.shade100,
      triggerMode: RefreshIndicatorTriggerMode.anywhere,
      color: Colors.blue,
      onRefresh: () async {
        await controller.getLocalLogsList();
      },
      child: controller.isLocalLoading
          ? ListView.builder(
              itemCount: 8,
              itemBuilder: (_, __) => shimmerCard(),
            )
          : controller.localLogList.isEmpty
              ? Center(
                  child: Text(
                    "No Local Call Logs Found",
                    style: TextStyle(color: Colors.grey.shade600),
                  ),
                )
              : ListView.builder(
                  padding: const EdgeInsets.all(12),
                  itemCount: controller.localLogList.length,
                  itemBuilder: (context, index) {
                    if (index >= controller.localLogList.length) {
                      return const SizedBox();
                    }
                    final log = controller.localLogList[index];
                    return AnimatedSlide(
                      offset: const Offset(0, 0.1),
                      duration: Duration(milliseconds: 300 + (index * 80)),
                      curve: Curves.easeOut,
                      child: AnimatedOpacity(
                        duration: Duration(milliseconds: 300 + (index * 80)),
                        opacity: 1,
                        child: logLocalCard(log, index, controller),
                      ),
                    );

                    // return Container(
                    //   margin: const EdgeInsets.only(bottom: 14),
                    //   padding: const EdgeInsets.all(16),
                    //   decoration: BoxDecoration(
                    //     color: Colors.white,
                    //     borderRadius: BorderRadius.circular(18),
                    //     boxShadow: [
                    //       BoxShadow(
                    //         color: Colors.black12,
                    //         blurRadius: 10,
                    //         offset: const Offset(0, 4),
                    //       )
                    //     ],
                    //   ),
                    //   child: Row(
                    //     children: [
                    //       CircleAvatar(
                    //         radius: 24,
                    //         backgroundColor: Colors.blue.withValues(alpha: .2),
                    //         child: const Icon(Icons.call, color: Colors.blue),
                    //       ),
                    //       const SizedBox(width: 12),
                    //       Expanded(
                    //         child: Column(
                    //           crossAxisAlignment: CrossAxisAlignment.start,
                    //           children: [
                    //             Text(
                    //               log.number ?? "Unknown",
                    //               style: const TextStyle(
                    //                   fontWeight: FontWeight.w600,
                    //                   fontSize: 16),
                    //             ),
                    //             log.duration != "0"
                    //                 ? Text(
                    //                     "Duration: ${log.duration}",
                    //                     style: const TextStyle(
                    //                         fontWeight: FontWeight.w600,
                    //                         fontSize: 16),
                    //                   )
                    //                 : SizedBox(),
                    //           ],
                    //         ),
                    //       ),
                    //       Text(
                    //         log.callType ?? "",
                    //         style: const TextStyle(
                    //             fontSize: 12,
                    //             fontWeight: FontWeight.bold,
                    //             color: Colors.blue),
                    //       ),
                    //     ],
                    //   ),
                    // );
                  },
                ),
    );
  }

  // ----------------------------------------------------------------------
  // WHATSAPP CALL LOGS UI (Tab 2)
  // ----------------------------------------------------------------------
  Widget whatsappCallLogsUI(CallLogController controller) {
    return RefreshIndicator(
      triggerMode: RefreshIndicatorTriggerMode.anywhere,
      color: Colors.green,
      backgroundColor: Colors.green.shade100,
      onRefresh: () async {
        await controller.getWhatsAppLogsList();
      },
      child: controller.isLoading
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
                    if (index >= controller.logList.length) {
                      return const SizedBox();
                    }
                    final log = controller.logList[index];

                    return AnimatedSlide(
                      offset: const Offset(0, 0.1),
                      duration: Duration(milliseconds: 300 + (index * 80)),
                      curve: Curves.easeOut,
                      child: AnimatedOpacity(
                        duration: Duration(milliseconds: 300 + (index * 80)),
                        opacity: 1,
                        child: logCard(log, index, controller),
                      ),
                    );
                  },
                ),
    );
  }

  // ----------------------------------------------------------------------
  // EMPTY UI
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
  // WHATSAPP CARD UI (original)
  // ----------------------------------------------------------------------
  Widget logCard(
      WhatsAppLogModel log, int index, CallLogController controller) {
    final dateTime =
        DateTime.fromMillisecondsSinceEpoch(log.timestamp ?? 0).toLocal();
    final formattedDateTime =
        DateFormat('dd MMM yyyy, hh:mm a').format(dateTime);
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
                formattedDateTime,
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

  Widget logLocalCard(
      CallLogModel log, int index, CallLogController controller) {
    final dateTime =
        DateTime.fromMillisecondsSinceEpoch(log.timestamp ?? 0).toLocal();
    final formattedDateTime =
        DateFormat('dd MMM yyyy, hh:mm a').format(dateTime);
    String formatDuration(String? durationStr) {
      if (durationStr == null || durationStr == "0") return "";

      int totalSeconds = int.tryParse(durationStr) ?? 0;
      if (totalSeconds == 0) return "";

      final hours = totalSeconds ~/ 3600;
      final minutes = (totalSeconds % 3600) ~/ 60;
      final seconds = totalSeconds % 60;

      String result = "";
      if (hours > 0) result += "$hours hour${hours > 1 ? 's' : ''} ";
      if (minutes > 0) result += "$minutes min${minutes > 1 ? 's' : ''} ";
      if (seconds > 0 && hours == 0) result += "$seconds sec";

      return result.trim();
    }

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
                backgroundColor: Colors.blue.withValues(alpha: .2),
                child: Icon(
                  Icons.phone,
                  color: Colors.blue,
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Text(
                  log.number ?? "Unknown Number",
                  style: const TextStyle(
                      fontWeight: FontWeight.w700, fontSize: 16),
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),
          log.duration == "0"
              ? SizedBox()
              : Text(
                  "Duration: ${formatDuration(log.duration)}",
                  style: TextStyle(color: Colors.grey.shade600),
                ),
          const SizedBox(height: 14),
          Divider(height: 1, color: Colors.grey.shade200),
          const SizedBox(height: 10),
          Row(
            children: [
              Icon(Icons.access_time, size: 16, color: Colors.grey.shade500),
              const SizedBox(width: 4),
              Text(
                formattedDateTime,
                style: TextStyle(fontSize: 12, color: Colors.grey.shade600),
              ),
              const Spacer(),
              Text(
                log.callType ?? '',
                style: const TextStyle(
                  fontSize: 12,
                  fontWeight: FontWeight.w600,
                  color: Colors.blue,
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }

  // ----------------------------------------------------------------------
  // Shimmer Card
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
