import 'package:flutter/foundation.dart';

import 'fl_plg_native_platform_interface.dart';
import 'src/messages.g.dart';

/// An implementation of [FlPlgNativePlatform] that uses Pigeon, for
/// non-web platforms.
class PigeonFlPlgNative extends FlPlgNativePlatform {
  /// Creates a new plugin implementation instance.
  PigeonFlPlgNative({@visibleForTesting FlPlgNativePluginApi? api})
    : _hostApi = api ?? FlPlgNativePluginApi();

  final FlPlgNativePluginApi _hostApi;

  @override
  Future<String?> getPlatformVersion() async {
    return _hostApi.getPlatformVersion();
  }
}
