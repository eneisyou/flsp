// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'resume_providers.dart';

// **************************************************************************
// RiverpodGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// ignore_for_file: type=lint, type=warning
/// 首屏简历聚合包与 MyBatis 技能统计报表的异步状态控制器（自动生成 `resumeSnapshotProvider`）。
///
/// 相比 Bloc/Cubit 需要手动定义 `initial / loading / loaded / failure` 四个状态分支并在请求前后
/// 显式 `emit`，继承异步生成基类后只需在 `build()` 里返回 `Future`，框架会自动包装成 `AsyncValue`。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：把生成的
/// `resumeSnapshotProvider` 设为全局常驻，确保在主画布与项目详情之间切换时不会重复重新请求接口。

@ProviderFor(ResumeSnapshotNotifier)
final resumeSnapshotProvider = ResumeSnapshotNotifierProvider._();

/// 首屏简历聚合包与 MyBatis 技能统计报表的异步状态控制器（自动生成 `resumeSnapshotProvider`）。
///
/// 相比 Bloc/Cubit 需要手动定义 `initial / loading / loaded / failure` 四个状态分支并在请求前后
/// 显式 `emit`，继承异步生成基类后只需在 `build()` 里返回 `Future`，框架会自动包装成 `AsyncValue`。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：把生成的
/// `resumeSnapshotProvider` 设为全局常驻，确保在主画布与项目详情之间切换时不会重复重新请求接口。
final class ResumeSnapshotNotifierProvider
    extends $AsyncNotifierProvider<ResumeSnapshotNotifier, ResumeLoadResult> {
  /// 首屏简历聚合包与 MyBatis 技能统计报表的异步状态控制器（自动生成 `resumeSnapshotProvider`）。
  ///
  /// 相比 Bloc/Cubit 需要手动定义 `initial / loading / loaded / failure` 四个状态分支并在请求前后
  /// 显式 `emit`，继承异步生成基类后只需在 `build()` 里返回 `Future`，框架会自动包装成 `AsyncValue`。
  ///
  /// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：把生成的
  /// `resumeSnapshotProvider` 设为全局常驻，确保在主画布与项目详情之间切换时不会重复重新请求接口。
  ResumeSnapshotNotifierProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'resumeSnapshotProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$resumeSnapshotNotifierHash();

  @$internal
  @override
  ResumeSnapshotNotifier create() => ResumeSnapshotNotifier();
}

String _$resumeSnapshotNotifierHash() =>
    r'e3d7fc0cc82267dd2ee314ff71e54480987e6381';

/// 首屏简历聚合包与 MyBatis 技能统计报表的异步状态控制器（自动生成 `resumeSnapshotProvider`）。
///
/// 相比 Bloc/Cubit 需要手动定义 `initial / loading / loaded / failure` 四个状态分支并在请求前后
/// 显式 `emit`，继承异步生成基类后只需在 `build()` 里返回 `Future`，框架会自动包装成 `AsyncValue`。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：把生成的
/// `resumeSnapshotProvider` 设为全局常驻，确保在主画布与项目详情之间切换时不会重复重新请求接口。

abstract class _$ResumeSnapshotNotifier
    extends $AsyncNotifier<ResumeLoadResult> {
  FutureOr<ResumeLoadResult> build();
  @$mustCallSuper
  @override
  WhenComplete runBuild() {
    final ref =
        this.ref as $Ref<AsyncValue<ResumeLoadResult>, ResumeLoadResult>;
    final element =
        ref.element
            as $ClassProviderElement<
              AnyNotifier<AsyncValue<ResumeLoadResult>, ResumeLoadResult>,
              AsyncValue<ResumeLoadResult>,
              Object?,
              Object?
            >;
    return element.handleCreate(ref, build);
  }
}

/// 技能分类筛选条件控制器（自动生成 `selectedSkillCategoryProvider`），`null` 代表展示「全部」技能。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：让用户选中的技能分类
/// 在页面切换期间保持记忆，不会被意外清空。

@ProviderFor(SelectedSkillCategoryNotifier)
final selectedSkillCategoryProvider = SelectedSkillCategoryNotifierProvider._();

/// 技能分类筛选条件控制器（自动生成 `selectedSkillCategoryProvider`），`null` 代表展示「全部」技能。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：让用户选中的技能分类
/// 在页面切换期间保持记忆，不会被意外清空。
final class SelectedSkillCategoryNotifierProvider
    extends $NotifierProvider<SelectedSkillCategoryNotifier, String?> {
  /// 技能分类筛选条件控制器（自动生成 `selectedSkillCategoryProvider`），`null` 代表展示「全部」技能。
  ///
  /// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：让用户选中的技能分类
  /// 在页面切换期间保持记忆，不会被意外清空。
  SelectedSkillCategoryNotifierProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'selectedSkillCategoryProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$selectedSkillCategoryNotifierHash();

  @$internal
  @override
  SelectedSkillCategoryNotifier create() => SelectedSkillCategoryNotifier();

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(String? value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<String?>(value),
    );
  }
}

String _$selectedSkillCategoryNotifierHash() =>
    r'10822619b99fbeb2e5d5b576ea2582be6fe826da';

/// 技能分类筛选条件控制器（自动生成 `selectedSkillCategoryProvider`），`null` 代表展示「全部」技能。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：让用户选中的技能分类
/// 在页面切换期间保持记忆，不会被意外清空。

abstract class _$SelectedSkillCategoryNotifier extends $Notifier<String?> {
  String? build();
  @$mustCallSuper
  @override
  WhenComplete runBuild() {
    final ref = this.ref as $Ref<String?, String?>;
    final element =
        ref.element
            as $ClassProviderElement<
              AnyNotifier<String?, String?>,
              String?,
              Object?,
              Object?
            >;
    return element.handleCreate(ref, build);
  }
}

/// 派生组合 Provider（自动生成 `filteredSkillsProvider`）：根据当前简历快照与选中分类实时产出过滤结果。
///
/// 当上游 `resumeSnapshotProvider` 完成加载，或用户点击分类胶囊修改 `selectedSkillCategoryProvider` 时，
/// Riverpod 依赖图会自动重新计算本函数并通知订阅方，彻底消除手动在多处状态间同步派生数据的心智负担。
///
/// 【注解】`@riverpod`（来自 `package:riverpod_annotation`）：使用默认的按需自动释放策略，无订阅者时
/// 自动回收缓存，适合轻量的纯计算派生状态。

@ProviderFor(filteredSkills)
final filteredSkillsProvider = FilteredSkillsProvider._();

/// 派生组合 Provider（自动生成 `filteredSkillsProvider`）：根据当前简历快照与选中分类实时产出过滤结果。
///
/// 当上游 `resumeSnapshotProvider` 完成加载，或用户点击分类胶囊修改 `selectedSkillCategoryProvider` 时，
/// Riverpod 依赖图会自动重新计算本函数并通知订阅方，彻底消除手动在多处状态间同步派生数据的心智负担。
///
/// 【注解】`@riverpod`（来自 `package:riverpod_annotation`）：使用默认的按需自动释放策略，无订阅者时
/// 自动回收缓存，适合轻量的纯计算派生状态。

final class FilteredSkillsProvider
    extends $FunctionalProvider<List<SkillDto>, List<SkillDto>, List<SkillDto>>
    with $Provider<List<SkillDto>> {
  /// 派生组合 Provider（自动生成 `filteredSkillsProvider`）：根据当前简历快照与选中分类实时产出过滤结果。
  ///
  /// 当上游 `resumeSnapshotProvider` 完成加载，或用户点击分类胶囊修改 `selectedSkillCategoryProvider` 时，
  /// Riverpod 依赖图会自动重新计算本函数并通知订阅方，彻底消除手动在多处状态间同步派生数据的心智负担。
  ///
  /// 【注解】`@riverpod`（来自 `package:riverpod_annotation`）：使用默认的按需自动释放策略，无订阅者时
  /// 自动回收缓存，适合轻量的纯计算派生状态。
  FilteredSkillsProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'filteredSkillsProvider',
        isAutoDispose: true,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$filteredSkillsHash();

  @$internal
  @override
  $ProviderElement<List<SkillDto>> $createElement($ProviderPointer pointer) =>
      $ProviderElement(pointer);

  @override
  List<SkillDto> create(Ref ref) {
    return filteredSkills(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(List<SkillDto> value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<List<SkillDto>>(value),
    );
  }
}

String _$filteredSkillsHash() => r'0b266effd4cbf94e8418a2d1af9b98966defc7ab';

/// Family 带参派生 Provider（自动生成 `projectBySlugProvider(slug)`）：按项目唯一标识精确检索项目详情。
///
/// `/projects/:slug` 路由页只需调用 `ref.watch(projectBySlugProvider(slug))`，即可精准订阅该项目的最新资料；
/// 当路由离开详情页且不再有组件监听该 `slug` 时，默认自动释放机制会回收本次按参数建立的缓存节点。
///
/// 【注解】`@riverpod`（来自 `package:riverpod_annotation`）：当函数除了 `Ref ref` 外还接收额外业务参数时，
/// 代码生成器会自动将其编译为带参数缓存的 Family Provider。

@ProviderFor(projectBySlug)
final projectBySlugProvider = ProjectBySlugFamily._();

/// Family 带参派生 Provider（自动生成 `projectBySlugProvider(slug)`）：按项目唯一标识精确检索项目详情。
///
/// `/projects/:slug` 路由页只需调用 `ref.watch(projectBySlugProvider(slug))`，即可精准订阅该项目的最新资料；
/// 当路由离开详情页且不再有组件监听该 `slug` 时，默认自动释放机制会回收本次按参数建立的缓存节点。
///
/// 【注解】`@riverpod`（来自 `package:riverpod_annotation`）：当函数除了 `Ref ref` 外还接收额外业务参数时，
/// 代码生成器会自动将其编译为带参数缓存的 Family Provider。

final class ProjectBySlugProvider
    extends $FunctionalProvider<ProjectDto?, ProjectDto?, ProjectDto?>
    with $Provider<ProjectDto?> {
  /// Family 带参派生 Provider（自动生成 `projectBySlugProvider(slug)`）：按项目唯一标识精确检索项目详情。
  ///
  /// `/projects/:slug` 路由页只需调用 `ref.watch(projectBySlugProvider(slug))`，即可精准订阅该项目的最新资料；
  /// 当路由离开详情页且不再有组件监听该 `slug` 时，默认自动释放机制会回收本次按参数建立的缓存节点。
  ///
  /// 【注解】`@riverpod`（来自 `package:riverpod_annotation`）：当函数除了 `Ref ref` 外还接收额外业务参数时，
  /// 代码生成器会自动将其编译为带参数缓存的 Family Provider。
  ProjectBySlugProvider._({
    required ProjectBySlugFamily super.from,
    required String super.argument,
  }) : super(
         retry: null,
         name: r'projectBySlugProvider',
         isAutoDispose: true,
         dependencies: null,
         $allTransitiveDependencies: null,
       );

  @override
  String debugGetCreateSourceHash() => _$projectBySlugHash();

  @override
  String toString() {
    return r'projectBySlugProvider'
        ''
        '($argument)';
  }

  @$internal
  @override
  $ProviderElement<ProjectDto?> $createElement($ProviderPointer pointer) =>
      $ProviderElement(pointer);

  @override
  ProjectDto? create(Ref ref) {
    final argument = this.argument as String;
    return projectBySlug(ref, argument);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(ProjectDto? value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<ProjectDto?>(value),
    );
  }

  @override
  bool operator ==(Object other) {
    return other is ProjectBySlugProvider && other.argument == argument;
  }

  @override
  int get hashCode {
    return argument.hashCode;
  }
}

String _$projectBySlugHash() => r'9e0a4bb1892895991d7e50e5a52233e863e0603c';

/// Family 带参派生 Provider（自动生成 `projectBySlugProvider(slug)`）：按项目唯一标识精确检索项目详情。
///
/// `/projects/:slug` 路由页只需调用 `ref.watch(projectBySlugProvider(slug))`，即可精准订阅该项目的最新资料；
/// 当路由离开详情页且不再有组件监听该 `slug` 时，默认自动释放机制会回收本次按参数建立的缓存节点。
///
/// 【注解】`@riverpod`（来自 `package:riverpod_annotation`）：当函数除了 `Ref ref` 外还接收额外业务参数时，
/// 代码生成器会自动将其编译为带参数缓存的 Family Provider。

final class ProjectBySlugFamily extends $Family
    with $FunctionalFamilyOverride<ProjectDto?, String> {
  ProjectBySlugFamily._()
    : super(
        retry: null,
        name: r'projectBySlugProvider',
        dependencies: null,
        $allTransitiveDependencies: null,
        isAutoDispose: true,
      );

  /// Family 带参派生 Provider（自动生成 `projectBySlugProvider(slug)`）：按项目唯一标识精确检索项目详情。
  ///
  /// `/projects/:slug` 路由页只需调用 `ref.watch(projectBySlugProvider(slug))`，即可精准订阅该项目的最新资料；
  /// 当路由离开详情页且不再有组件监听该 `slug` 时，默认自动释放机制会回收本次按参数建立的缓存节点。
  ///
  /// 【注解】`@riverpod`（来自 `package:riverpod_annotation`）：当函数除了 `Ref ref` 外还接收额外业务参数时，
  /// 代码生成器会自动将其编译为带参数缓存的 Family Provider。

  ProjectBySlugProvider call(String slug) =>
      ProjectBySlugProvider._(argument: slug, from: this);

  @override
  String toString() => r'projectBySlugProvider';
}
