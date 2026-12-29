// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'twin_chat_provider.dart';

// **************************************************************************
// RiverpodGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// ignore_for_file: type=lint, type=warning
/// AI 数字分身多轮对话控制器，代码生成器自动导出为 `twinChatProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：生成全局常驻的 `NotifierProvider`（`twinChatProvider`），访客在首页和项目详情页之间来回切换时完整保留多轮聊天记录；
// - 等效写法：等效于手写 `class TwinChatNotifier extends Notifier<TwinChatState>` + `NotifierProvider<TwinChatNotifier, TwinChatState>(TwinChatNotifier.new)`；
// - 选用理由：兼顾代码生成简洁性与跨路由会话保活。

@ProviderFor(TwinChatNotifier)
final twinChatProvider = TwinChatNotifierProvider._();

/// AI 数字分身多轮对话控制器，代码生成器自动导出为 `twinChatProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：生成全局常驻的 `NotifierProvider`（`twinChatProvider`），访客在首页和项目详情页之间来回切换时完整保留多轮聊天记录；
// - 等效写法：等效于手写 `class TwinChatNotifier extends Notifier<TwinChatState>` + `NotifierProvider<TwinChatNotifier, TwinChatState>(TwinChatNotifier.new)`；
// - 选用理由：兼顾代码生成简洁性与跨路由会话保活。
final class TwinChatNotifierProvider
    extends $NotifierProvider<TwinChatNotifier, TwinChatState> {
  /// AI 数字分身多轮对话控制器，代码生成器自动导出为 `twinChatProvider`。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
  // - 实际效果：生成全局常驻的 `NotifierProvider`（`twinChatProvider`），访客在首页和项目详情页之间来回切换时完整保留多轮聊天记录；
  // - 等效写法：等效于手写 `class TwinChatNotifier extends Notifier<TwinChatState>` + `NotifierProvider<TwinChatNotifier, TwinChatState>(TwinChatNotifier.new)`；
  // - 选用理由：兼顾代码生成简洁性与跨路由会话保活。
  TwinChatNotifierProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'twinChatProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$twinChatNotifierHash();

  @$internal
  @override
  TwinChatNotifier create() => TwinChatNotifier();

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(TwinChatState value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<TwinChatState>(value),
    );
  }
}

String _$twinChatNotifierHash() => r'63e660742c2db165a790a8af16806b1dce02ae02';

/// AI 数字分身多轮对话控制器，代码生成器自动导出为 `twinChatProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：生成全局常驻的 `NotifierProvider`（`twinChatProvider`），访客在首页和项目详情页之间来回切换时完整保留多轮聊天记录；
// - 等效写法：等效于手写 `class TwinChatNotifier extends Notifier<TwinChatState>` + `NotifierProvider<TwinChatNotifier, TwinChatState>(TwinChatNotifier.new)`；
// - 选用理由：兼顾代码生成简洁性与跨路由会话保活。

abstract class _$TwinChatNotifier extends $Notifier<TwinChatState> {
  TwinChatState build();
  @$mustCallSuper
  @override
  WhenComplete runBuild() {
    final ref = this.ref as $Ref<TwinChatState, TwinChatState>;
    final element =
        ref.element
            as $ClassProviderElement<
              AnyNotifier<TwinChatState, TwinChatState>,
              TwinChatState,
              Object?,
              Object?
            >;
    return element.handleCreate(ref, build);
  }
}
