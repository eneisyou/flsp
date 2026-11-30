package com.example.fl_plg_native

import io.flutter.embedding.engine.plugins.FlutterPlugin

/** FlPlgNativePlugin */
class FlPlgNativePlugin :
    FlutterPlugin,
    FlPlgNativePluginApi {
    override fun onAttachedToEngine(flutterPluginBinding: FlutterPlugin.FlutterPluginBinding) {
        FlPlgNativePluginApi.setUp(flutterPluginBinding.binaryMessenger, this)
    }

    override fun getPlatformVersion(): String = "Android ${android.os.Build.VERSION.RELEASE}"

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        FlPlgNativePluginApi.setUp(binding.binaryMessenger, null)
    }
}
