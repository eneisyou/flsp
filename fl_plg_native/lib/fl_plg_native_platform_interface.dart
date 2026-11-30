import 'package:plugin_platform_interface/plugin_platform_interface.dart';

import 'fl_plg_native_pigeon.dart';

abstract class FlPlgNativePlatform extends PlatformInterface {
  /// Constructs a FlPlgNativePlatform.
  FlPlgNativePlatform() : super(token: _token);

  static final Object _token = Object();

  static FlPlgNativePlatform _instance = PigeonFlPlgNative();

  /// The instance of [FlPlgNativePlatform] to use.
  ///
  /// Defaults to [PigeonFlPlgNative].
  static FlPlgNativePlatform get instance => _instance;

  /// Platform-specific implementations should set this with their own
  /// platform-specific class that extends [FlPlgNativePlatform] when
  /// they register themselves.
  static set instance(FlPlgNativePlatform instance) {
    PlatformInterface.verifyToken(instance, _token);
    _instance = instance;
  }

  Future<String?> getPlatformVersion() {
    throw UnimplementedError('platformVersion() has not been implemented.');
  }
}
