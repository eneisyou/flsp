package com.example.plg_algo

import io.flutter.embedding.engine.plugins.FlutterPlugin

/** PlgAlgoPlugin */
class PlgAlgoPlugin :
    FlutterPlugin,
    PlgAlgoPluginApi {
    override fun onAttachedToEngine(flutterPluginBinding: FlutterPlugin.FlutterPluginBinding) {
        PlgAlgoPluginApi.setUp(flutterPluginBinding.binaryMessenger, this)
    }

    override fun getPlatformVersion(): String = "Android ${android.os.Build.VERSION.RELEASE}"

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        PlgAlgoPluginApi.setUp(binding.binaryMessenger, null)
    }
}
