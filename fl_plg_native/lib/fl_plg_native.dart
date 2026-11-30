
import 'fl_plg_native_platform_interface.dart';

class FlPlgNative {
  Future<String?> getPlatformVersion() {
    return FlPlgNativePlatform.instance.getPlatformVersion();
  }
}
