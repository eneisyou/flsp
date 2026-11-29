import Flutter
import UIKit

public class PlgAlgoPlugin: NSObject, FlutterPlugin, PlgAlgoPluginApi {
  public static func register(with registrar: FlutterPluginRegistrar) {
    let instance = PlgAlgoPlugin()
    PlgAlgoPluginApiSetup.setUp(binaryMessenger: registrar.messenger(), api: instance)
  }

  public func getPlatformVersion() throws -> String {
    return "iOS " + UIDevice.current.systemVersion
  }
}
