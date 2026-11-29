import 'package:plugin_platform_interface/plugin_platform_interface.dart';

import 'plg_algo_pigeon.dart';

abstract class PlgAlgoPlatform extends PlatformInterface {
  /// Constructs a PlgAlgoPlatform.
  PlgAlgoPlatform() : super(token: _token);

  static final Object _token = Object();

  static PlgAlgoPlatform _instance = PigeonPlgAlgo();

  /// The instance of [PlgAlgoPlatform] to use.
  ///
  /// Defaults to [PigeonPlgAlgo].
  static PlgAlgoPlatform get instance => _instance;

  /// Platform-specific implementations should set this with their own
  /// platform-specific class that extends [PlgAlgoPlatform] when
  /// they register themselves.
  static set instance(PlgAlgoPlatform instance) {
    PlatformInterface.verifyToken(instance, _token);
    _instance = instance;
  }

  Future<String?> getPlatformVersion() {
    throw UnimplementedError('platformVersion() has not been implemented.');
  }
}
