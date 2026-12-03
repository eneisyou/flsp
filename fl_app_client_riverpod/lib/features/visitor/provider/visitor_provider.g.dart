// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'visitor_provider.dart';

// **************************************************************************
// RiverpodGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// ignore_for_file: type=lint, type=warning
/// 访客互动业务控制器（由生成器按规则去除 `Notifier` 后缀产出 `visitorProvider`）。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：声明为全局常驻控制器，
/// 保障已点赞集合与访客留言列表在路由切换期间完整保留。

@ProviderFor(VisitorNotifier)
final visitorProvider = VisitorNotifierProvider._();

/// 访客互动业务控制器（由生成器按规则去除 `Notifier` 后缀产出 `visitorProvider`）。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：声明为全局常驻控制器，
/// 保障已点赞集合与访客留言列表在路由切换期间完整保留。
final class VisitorNotifierProvider
    extends $NotifierProvider<VisitorNotifier, VisitorState> {
  /// 访客互动业务控制器（由生成器按规则去除 `Notifier` 后缀产出 `visitorProvider`）。
  ///
  /// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：声明为全局常驻控制器，
  /// 保障已点赞集合与访客留言列表在路由切换期间完整保留。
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

String _$visitorNotifierHash() => r'189a068238cb8bca35b1ee61d0c4cd9723219cd8';

/// 访客互动业务控制器（由生成器按规则去除 `Notifier` 后缀产出 `visitorProvider`）。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：声明为全局常驻控制器，
/// 保障已点赞集合与访客留言列表在路由切换期间完整保留。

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
