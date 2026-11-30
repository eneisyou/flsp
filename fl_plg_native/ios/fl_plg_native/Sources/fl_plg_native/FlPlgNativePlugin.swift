import Flutter
import UIKit

public class FlPlgNativePlugin: NSObject, FlutterPlugin, FlPlgNativePluginApi {
  public static func register(with registrar: FlutterPluginRegistrar) {
    let instance = FlPlgNativePlugin()
    FlPlgNativePluginApiSetup.setUp(binaryMessenger: registrar.messenger(), api: instance)
  }

  public func getPlatformVersion() throws -> String {
    return "iOS " + UIDevice.current.systemVersion
  }
}
