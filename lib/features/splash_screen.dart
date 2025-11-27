import 'package:calllogger/features/dashboard/presentation/screens/main_screen.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_screenutil/flutter_screenutil.dart';

class MainSplash extends StatefulWidget {
  const MainSplash({super.key});

  @override
  State<MainSplash> createState() => _MainSplashState();
}

class _MainSplashState extends State<MainSplash> {
  String appVersion = "1.0.0";
  @override
  void initState() {
    super.initState();
    requestPermissions();

    navigateAfterDelay();
  }

  Future<void> requestPermissions() async {
    // Request READ_CALL_LOG and READ_PHONE_STATE
    // final statuses = await [
    //   Permission.microphone,
    //   Permission.storage,
    //   Permission.manageExternalStorage, // may be no-op depending on platform
    //   Permission.phone,
    //   Permission.ignoreBatteryOptimizations,
    // ].request();

    // READ_CALL_LOG is a separate Android permission not directly in permission_handler for all versions.
    // We'll request via platform channel if needed.
    try {
      // if (statuses[Permission.storage]?.isDenied == true ||
      //     statuses[Permission.microphone]?.isDenied == true) {
      //   // show a simple dialog guiding user
      //   if (!mounted) return;
      //   showDialog(
      //     context: context,
      //     builder: (_) => AlertDialog(
      //       title: const Text('Permissions required'),
      //       content: const Text(
      //           'Storage and microphone permissions are required. Please grant them in settings.'),
      //       actions: [
      //         TextButton(
      //           onPressed: () => openAppSettings(),
      //           child: const Text('Open Settings'),
      //         ),
      //         TextButton(
      //           onPressed: () => Navigator.pop(context),
      //           child: const Text('Cancel'),
      //         ),
      //       ],
      //     ),
      //   );
      // }
      final granted =
          await platform.invokeMethod<bool>('requestReadCallLogPermission') ??
              false;
      debugPrint('Native READ_CALL_LOG permission: $granted');
    } on PlatformException catch (e) {
      debugPrint('Platform exception: $e');
    }
  }

  // String version = '';
  // PackageInfo? packageInfo;
  // Future<void> _getAppVersion() async {
  //   PackageInfo packageInfo = await PackageInfo.fromPlatform();
  //   setState(() {
  //     appVersion = "${packageInfo.version}";
  //   });
  // }

  // getAppVersion() async {
  //   packageInfo = await PackageInfo.fromPlatform();

  //   if (packageInfo != null) {
  //     version = packageInfo!.version.toString();
  //   }
  //   setState(() {});
  // }

  void navigateAfterDelay() {
    Future.delayed(const Duration(seconds: 3), () {
      if (mounted) {
        Navigator.pushReplacement(
          context,
          PageRouteBuilder(
            pageBuilder: (context, animation, secondaryAnimation) {
              return MainScreen();
            },
            transitionDuration: const Duration(microseconds: 100),
            transitionsBuilder:
                (context, animation, secondaryAnimation, child) {
              const begin = Offset(10.0, 0.0); // slide in from the right
              const end = Offset.zero;
              const curve = Curves.easeInOutQuart;

              var tween =
                  Tween(begin: begin, end: end).chain(CurveTween(curve: curve));
              var offsetAnimation = animation.drive(tween);

              return SlideTransition(
                position: offsetAnimation,
                child: child,
              );
            },
          ),
        );
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: Colors.white,
      body: Column(
        crossAxisAlignment: CrossAxisAlignment.center,
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          SizedBox(
            height: 70.h,
          ),
          Center(
            child: Image.network(
              'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcQdoAYYr3ZHoZIt24JV15GjWiQ2rl0Qzv7REjipRaOxNBlVWSlpPd_Rt7cndz1_8C4Xp24&usqp=CAU',
              height: 200.h,
              width: 200.w,
            ),
          ),
          const SizedBox(
            height: 150,
          ),
          Text(
            "version: $appVersion",
            style: TextStyle(
              fontSize: 17.sp,
              color: Colors.green.withValues(alpha: 0.5),
              fontWeight: FontWeight.bold,
            ),
          ),
        ],
      ),
    );
  }
}
