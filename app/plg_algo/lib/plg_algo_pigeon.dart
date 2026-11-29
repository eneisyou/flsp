import 'package:flutter/foundation.dart';

import 'plg_algo_platform_interface.dart';
import 'src/messages.g.dart';

/// An implementation of [PlgAlgoPlatform] that uses Pigeon, for
/// non-web platforms.
class PigeonPlgAlgo extends PlgAlgoPlatform {
  /// Creates a new plugin implementation instance.
  PigeonPlgAlgo({@visibleForTesting PlgAlgoPluginApi? api})
    : _hostApi = api ?? PlgAlgoPluginApi();

  final PlgAlgoPluginApi _hostApi;

  @override
  Future<String?> getPlatformVersion() async {
    return _hostApi.getPlatformVersion();
  }
}
