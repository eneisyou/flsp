
import 'plg_algo_platform_interface.dart';

class PlgAlgo {
  Future<String?> getPlatformVersion() {
    return PlgAlgoPlatform.instance.getPlatformVersion();
  }
}
