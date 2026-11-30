import 'package:flutter_test/flutter_test.dart';
import 'package:fl_plg_native/fl_plg_native.dart';
import 'package:fl_plg_native/fl_plg_native_pigeon.dart';
import 'package:fl_plg_native/fl_plg_native_platform_interface.dart';
import 'package:plugin_platform_interface/plugin_platform_interface.dart';

class MockFlPlgNativePlatform
    with MockPlatformInterfaceMixin
    implements FlPlgNativePlatform {
  @override
  Future<String?> getPlatformVersion() => Future.value('42');
}

void main() {
  final initialPlatform = FlPlgNativePlatform.instance;

  test('PigeonFlPlgNative is the default instance', () {
    expect(initialPlatform, isInstanceOf<PigeonFlPlgNative>());
  });

  test('getPlatformVersion', () async {
    FlPlgNative flPlgNativePlugin = FlPlgNative();
    MockFlPlgNativePlatform fakePlatform = MockFlPlgNativePlatform();
    FlPlgNativePlatform.instance = fakePlatform;

    expect(await flPlgNativePlugin.getPlatformVersion(), '42');
  });
}
