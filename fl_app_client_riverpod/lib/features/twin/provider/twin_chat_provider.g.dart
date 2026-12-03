// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'twin_chat_provider.dart';

// **************************************************************************
// RiverpodGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// ignore_for_file: type=lint, type=warning
/// AI 数字分身多轮对话控制器（由生成器按规则去除 `Notifier` 后缀产出 `twinChatProvider`）。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：设为常驻状态控制器，
/// 防止切换项目详情页或短暂离开视野时丢失已经进行的面试问答历史。

@ProviderFor(TwinChatNotifier)
final twinChatProvider = TwinChatNotifierProvider._();

/// AI 数字分身多轮对话控制器（由生成器按规则去除 `Notifier` 后缀产出 `twinChatProvider`）。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：设为常驻状态控制器，
/// 防止切换项目详情页或短暂离开视野时丢失已经进行的面试问答历史。
final class TwinChatNotifierProvider
    extends $NotifierProvider<TwinChatNotifier, TwinChatState> {
  /// AI 数字分身多轮对话控制器（由生成器按规则去除 `Notifier` 后缀产出 `twinChatProvider`）。
  ///
  /// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：设为常驻状态控制器，
  /// 防止切换项目详情页或短暂离开视野时丢失已经进行的面试问答历史。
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

String _$twinChatNotifierHash() => r'b440a71ce370fe192e2fcc9a95a71943b917df4a';

/// AI 数字分身多轮对话控制器（由生成器按规则去除 `Notifier` 后缀产出 `twinChatProvider`）。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：设为常驻状态控制器，
/// 防止切换项目详情页或短暂离开视野时丢失已经进行的面试问答历史。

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
