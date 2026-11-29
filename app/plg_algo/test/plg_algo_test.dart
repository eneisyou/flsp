import 'package:flutter_test/flutter_test.dart';
import 'package:plg_algo/plg_algo.dart';
import 'package:plg_algo/plg_algo_pigeon.dart';
import 'package:plg_algo/plg_algo_platform_interface.dart';
import 'package:plugin_platform_interface/plugin_platform_interface.dart';

class MockPlgAlgoPlatform
    with MockPlatformInterfaceMixin
    implements PlgAlgoPlatform {
  @override
  Future<String?> getPlatformVersion() => Future.value('42');
}

void main() {
  final initialPlatform = PlgAlgoPlatform.instance;

  test('PigeonPlgAlgo is the default instance', () {
    expect(initialPlatform, isInstanceOf<PigeonPlgAlgo>());
  });

  test('getPlatformVersion', () async {
    PlgAlgo plgAlgoPlugin = PlgAlgo();
    MockPlgAlgoPlatform fakePlatform = MockPlgAlgoPlatform();
    PlgAlgoPlatform.instance = fakePlatform;

    expect(await plgAlgoPlugin.getPlatformVersion(), '42');
  });
}
