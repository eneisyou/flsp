// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'visitor_provider.dart';

// **************************************************************************
// RiverpodGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// ignore_for_file: type=lint, type=warning
/// 访客留言墙与项目点赞状态控制器，代码生成器自动导出为 `visitorProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：生成全局常驻的 `NotifierProvider`（`visitorProvider`），在作品列表与项目详情页之间跳转时保留已点赞集合与新提交留言；
// - 等效写法：等效于手写 `class VisitorNotifier extends Notifier<VisitorState>` + `NotifierProvider<VisitorNotifier, VisitorState>(VisitorNotifier.new)`；
// - 选用理由：兼顾零样板代码生成与跨路由状态保活。

@ProviderFor(VisitorNotifier)
final visitorProvider = VisitorNotifierProvider._();

/// 访客留言墙与项目点赞状态控制器，代码生成器自动导出为 `visitorProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：生成全局常驻的 `NotifierProvider`（`visitorProvider`），在作品列表与项目详情页之间跳转时保留已点赞集合与新提交留言；
// - 等效写法：等效于手写 `class VisitorNotifier extends Notifier<VisitorState>` + `NotifierProvider<VisitorNotifier, VisitorState>(VisitorNotifier.new)`；
// - 选用理由：兼顾零样板代码生成与跨路由状态保活。
final class VisitorNotifierProvider
    extends $NotifierProvider<VisitorNotifier, VisitorState> {
  /// 访客留言墙与项目点赞状态控制器，代码生成器自动导出为 `visitorProvider`。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
  // - 实际效果：生成全局常驻的 `NotifierProvider`（`visitorProvider`），在作品列表与项目详情页之间跳转时保留已点赞集合与新提交留言；
  // - 等效写法：等效于手写 `class VisitorNotifier extends Notifier<VisitorState>` + `NotifierProvider<VisitorNotifier, VisitorState>(VisitorNotifier.new)`；
  // - 选用理由：兼顾零样板代码生成与跨路由状态保活。
  VisitorNotifierProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'visitorProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$visitorNotifierHash();

  @$internal
  @override
  VisitorNotifier create() => VisitorNotifier();

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(VisitorState value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<VisitorState>(value),
    );
  }
}

String _$visitorNotifierHash() => r'88750d4f8cf22eec01f85291ccf3c05e43b52225';

/// 访客留言墙与项目点赞状态控制器，代码生成器自动导出为 `visitorProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：生成全局常驻的 `NotifierProvider`（`visitorProvider`），在作品列表与项目详情页之间跳转时保留已点赞集合与新提交留言；
// - 等效写法：等效于手写 `class VisitorNotifier extends Notifier<VisitorState>` + `NotifierProvider<VisitorNotifier, VisitorState>(VisitorNotifier.new)`；
// - 选用理由：兼顾零样板代码生成与跨路由状态保活。

abstract class _$VisitorNotifier extends $Notifier<VisitorState> {
  VisitorState build();
  @$mustCallSuper
  @override
  WhenComplete runBuild() {
    final ref = this.ref as $Ref<VisitorState, VisitorState>;
    final element =
        ref.element
            as $ClassProviderElement<
              AnyNotifier<VisitorState, VisitorState>,
              VisitorState,
              Object?,
              Object?
            >;
    return element.handleCreate(ref, build);
  }
}
