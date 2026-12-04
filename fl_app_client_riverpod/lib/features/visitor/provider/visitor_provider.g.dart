// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'visitor_provider.dart';

// **************************************************************************
// RiverpodGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// ignore_for_file: type=lint, type=warning
/// 访客留言墙与项目点赞状态控制器，代码生成器自动导出为 `visitorProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：设为全局常驻状态，
//   确保在作品列表与项目详情页之间跳转时，已点赞项目集合和新提交的留言不会丢失。

@ProviderFor(VisitorNotifier)
final visitorProvider = VisitorNotifierProvider._();

/// 访客留言墙与项目点赞状态控制器，代码生成器自动导出为 `visitorProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：设为全局常驻状态，
//   确保在作品列表与项目详情页之间跳转时，已点赞项目集合和新提交的留言不会丢失。
final class VisitorNotifierProvider
    extends $NotifierProvider<VisitorNotifier, VisitorState> {
  /// 访客留言墙与项目点赞状态控制器，代码生成器自动导出为 `visitorProvider`。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：设为全局常驻状态，
  //   确保在作品列表与项目详情页之间跳转时，已点赞项目集合和新提交的留言不会丢失。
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
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：设为全局常驻状态，
//   确保在作品列表与项目详情页之间跳转时，已点赞项目集合和新提交的留言不会丢失。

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
