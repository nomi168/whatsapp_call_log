import 'package:calllogger/features/dashboard/presentation/controller/main_controller.dart';
import 'package:calllogger/features/dashboard/presentation/screens/call_log_screen.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:get/get.dart';

const platform = MethodChannel('com.example.calllogger/service');

class MainScreen extends StatefulWidget {
  const MainScreen({super.key});

  @override
  State<MainScreen> createState() => _MainScreenState();
}

class _MainScreenState extends State<MainScreen>
    with SingleTickerProviderStateMixin {
  double _scale = 1.0;
  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: Colors.white,
      body: GetBuilder<MainController>(
        init: MainController(),
        builder: (controller) {
          return Center(
            child: Wrap(
              spacing: 20,
              runSpacing: 20,
              children: [
                Container(
                  margin: EdgeInsets.symmetric(horizontal: 20),
                  child: Text(
                    'Service Status: ${controller.status}',
                    style: TextStyle(
                        fontSize: 20,
                        color: controller.status.isNotEmpty
                            ? Colors.green.shade500
                            : Colors.black,
                        fontWeight: FontWeight.w500),
                  ),
                ),
                buildMenuButton(
                  title: "Start Background Service",
                  color: Colors.green,
                  icon: Icons.play_circle_fill,
                  onTap: () async {
                    if (controller.status == 'running') {
                      Get.snackbar(
                        "Info",
                        "Service is already started from background",
                        snackPosition: SnackPosition.TOP,
                        snackStyle: SnackStyle.FLOATING,
                        backgroundColor: Colors.blue.withValues(alpha: 0.9),
                        colorText: Colors.white,
                        margin: EdgeInsets.all(10),
                        duration: Duration(seconds: 3),
                        borderRadius: 8,
                        icon: Icon(Icons.info, color: Colors.white),
                      );
                    } else {
                      await controller.startService();
                      Get.snackbar(
                        "Success",
                        "Successfull Start Service",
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
                  },
                ),
                buildMenuButton(
                  title: "Stop Service",
                  color: Colors.redAccent,
                  icon: Icons.stop_circle,
                  onTap: () async {
                    if (controller.status == 'stopped') {
                      Get.snackbar(
                        "Info",
                        "Service is already stopped from background",
                        snackPosition: SnackPosition.TOP,
                        snackStyle: SnackStyle.FLOATING,
                        backgroundColor: Colors.blue.withValues(alpha: 0.9),
                        colorText: Colors.white,
                        margin: EdgeInsets.all(10),
                        duration: Duration(seconds: 3),
                        borderRadius: 8,
                        icon: Icon(Icons.info, color: Colors.white),
                      );
                    } else {
                      await controller.stopService();
                      Get.snackbar(
                        "Success",
                        "Successfull Stop Service",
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
                  },
                ),
                buildMenuButton(
                  title: "Enable App Notification",
                  color: Colors.grey,
                  icon: Icons.notifications,
                  onTap: () async {
                    controller.checkNotificationAccess(context);
                    // bool result = await controller.isNotificationEnabled();
                    // if (result) {
                    //   Get.snackbar(
                    //     "Info",
                    //     "App notification is already enabled",
                    //     snackPosition: SnackPosition.TOP,
                    //     snackStyle: SnackStyle.FLOATING,
                    //     backgroundColor: Colors.blue.withValues(alpha: 0.9),
                    //     colorText: Colors.white,
                    //     margin: EdgeInsets.all(10),
                    //     duration: Duration(seconds: 3),
                    //     borderRadius: 8,
                    //     icon: Icon(Icons.info, color: Colors.white),
                    //   );
                    // } else {
                    //   controller.openNotificationSettings();
                    // }
                  },
                ),
                buildMenuButton(
                  title: "Settings",
                  color: Colors.blue,
                  icon: Icons.settings,
                  onTap: () async {
                    bool result = await controller.requestPermission();
                    if (result) {
                      Get.snackbar(
                        "Info",
                        "Permission is already granted",
                        snackPosition: SnackPosition.TOP,
                        snackStyle: SnackStyle.FLOATING,
                        backgroundColor: Colors.blue.withValues(alpha: 0.9),
                        colorText: Colors.white,
                        margin: EdgeInsets.all(10),
                        duration: Duration(seconds: 3),
                        borderRadius: 8,
                        icon: Icon(Icons.info, color: Colors.white),
                      );
                    }
                  },
                ),
                buildMenuButton(
                  title: "Logs",
                  color: Colors.orange,
                  icon: Icons.list_alt,
                  onTap: () async {
                    bool result = await controller.isNotificationEnabled();
                    if (result) {
                      Navigator.of(context).push(MaterialPageRoute(
                          builder: (context) => WhatsAppLogsPage()));
                    } else {
                      Get.snackbar(
                        "Info",
                        "Please enable the app notification",
                        snackPosition: SnackPosition.TOP,
                        snackStyle: SnackStyle.FLOATING,
                        backgroundColor: Colors.blue.withValues(alpha: 0.9),
                        colorText: Colors.white,
                        margin: EdgeInsets.all(10),
                        duration: Duration(seconds: 3),
                        borderRadius: 8,
                        icon: Icon(Icons.info, color: Colors.white),
                      );
                      // controller.openNotificationSettings();
                    }
                  },
                ),
              ],
            ),
          );
        },
      ),
    );
  }

  Widget buildMenuButton({
    required String title,
    required IconData icon,
    required Color color,
    required VoidCallback onTap,
  }) {
    return MouseRegion(
      onEnter: (_) => setState(() => _scale = 1.05),
      onExit: (_) => setState(() => _scale = 1.0),
      child: AnimatedScale(
        scale: _scale,
        duration: Duration(milliseconds: 200),
        curve: Curves.easeOut,
        child: InkWell(
          borderRadius: BorderRadius.circular(16),
          onTap: onTap,
          splashColor: Colors.transparent,
          highlightColor: Colors.transparent,
          child: Container(
            height: 100,
            width: 260,
            decoration: BoxDecoration(
              color: color,
              borderRadius: BorderRadius.circular(16),
              boxShadow: [
                BoxShadow(
                  color: Colors.black26,
                  blurRadius: 10,
                  offset: Offset(0, 4),
                ),
              ],
            ),
            child: Column(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                Icon(icon, size: 50, color: Colors.white),
                SizedBox(height: 10),
                Text(
                  title,
                  style: TextStyle(
                    fontSize: 18,
                    fontWeight: FontWeight.w600,
                    color: Colors.white,
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
