// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'resume_providers.dart';

// **************************************************************************
// RiverpodGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// ignore_for_file: type=lint, type=warning
/// 首屏简历总览数据异步控制器，由代码生成器按命名规则生成 `resumeSnapshotProvider`。
///
/// 【依赖来源】
/// - 在 `build()` 中通过 `ref.watch(loadResumeOverviewUseCaseProvider)` 订阅 `data_providers.dart` 中常驻缓存的
///   `LoadResumeOverviewUseCase`（其内部又订阅 `resumeRepositoryProvider`），因此当测试覆写仓储或用例时会自动生效；
/// - 在 `refresh()` 中通过 `ref.read(loadResumeOverviewUseCaseProvider)` 按需读取同一个用例实例并重新执行。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：让首屏简历快照在整个应用生命周期内常驻，
//   用户在主画布 `/` 和项目详情 `/projects/:slug` 之间来回切换时不会重复发网络请求。

@ProviderFor(ResumeSnapshotNotifier)
final resumeSnapshotProvider = ResumeSnapshotNotifierProvider._();

/// 首屏简历总览数据异步控制器，由代码生成器按命名规则生成 `resumeSnapshotProvider`。
///
/// 【依赖来源】
/// - 在 `build()` 中通过 `ref.watch(loadResumeOverviewUseCaseProvider)` 订阅 `data_providers.dart` 中常驻缓存的
///   `LoadResumeOverviewUseCase`（其内部又订阅 `resumeRepositoryProvider`），因此当测试覆写仓储或用例时会自动生效；
/// - 在 `refresh()` 中通过 `ref.read(loadResumeOverviewUseCaseProvider)` 按需读取同一个用例实例并重新执行。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：让首屏简历快照在整个应用生命周期内常驻，
//   用户在主画布 `/` 和项目详情 `/projects/:slug` 之间来回切换时不会重复发网络请求。
final class ResumeSnapshotNotifierProvider
    extends
        $AsyncNotifierProvider<ResumeSnapshotNotifier, ResumeOverviewResult> {
  /// 首屏简历总览数据异步控制器，由代码生成器按命名规则生成 `resumeSnapshotProvider`。
  ///
  /// 【依赖来源】
  /// - 在 `build()` 中通过 `ref.watch(loadResumeOverviewUseCaseProvider)` 订阅 `data_providers.dart` 中常驻缓存的
  ///   `LoadResumeOverviewUseCase`（其内部又订阅 `resumeRepositoryProvider`），因此当测试覆写仓储或用例时会自动生效；
  /// - 在 `refresh()` 中通过 `ref.read(loadResumeOverviewUseCaseProvider)` 按需读取同一个用例实例并重新执行。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：让首屏简历快照在整个应用生命周期内常驻，
  //   用户在主画布 `/` 和项目详情 `/projects/:slug` 之间来回切换时不会重复发网络请求。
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
    r'9ae662666b622db47b47fc5327556ee654fd0746';

/// 首屏简历总览数据异步控制器，由代码生成器按命名规则生成 `resumeSnapshotProvider`。
///
/// 【依赖来源】
/// - 在 `build()` 中通过 `ref.watch(loadResumeOverviewUseCaseProvider)` 订阅 `data_providers.dart` 中常驻缓存的
///   `LoadResumeOverviewUseCase`（其内部又订阅 `resumeRepositoryProvider`），因此当测试覆写仓储或用例时会自动生效；
/// - 在 `refresh()` 中通过 `ref.read(loadResumeOverviewUseCaseProvider)` 按需读取同一个用例实例并重新执行。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：让首屏简历快照在整个应用生命周期内常驻，
//   用户在主画布 `/` 和项目详情 `/projects/:slug` 之间来回切换时不会重复发网络请求。

abstract class _$ResumeSnapshotNotifier
    extends $AsyncNotifier<ResumeOverviewResult> {
  FutureOr<ResumeOverviewResult> build();
  @$mustCallSuper
  @override
  WhenComplete runBuild() {
    final ref =
        this.ref
            as $Ref<AsyncValue<ResumeOverviewResult>, ResumeOverviewResult>;
    final element =
        ref.element
            as $ClassProviderElement<
              AnyNotifier<
                AsyncValue<ResumeOverviewResult>,
                ResumeOverviewResult
              >,
              AsyncValue<ResumeOverviewResult>,
              Object?,
              Object?
            >;
    return element.handleCreate(ref, build);
  }
}

/// 当前选中的技能分类状态控制器，由代码生成器产出 `selectedSkillCategoryProvider`；`null` 表示显示全部技能。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：在路由切换期间保留用户已经选中的技能分类。

@ProviderFor(SelectedSkillCategoryNotifier)
final selectedSkillCategoryProvider = SelectedSkillCategoryNotifierProvider._();

/// 当前选中的技能分类状态控制器，由代码生成器产出 `selectedSkillCategoryProvider`；`null` 表示显示全部技能。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：在路由切换期间保留用户已经选中的技能分类。
final class SelectedSkillCategoryNotifierProvider
    extends $NotifierProvider<SelectedSkillCategoryNotifier, String?> {
  /// 当前选中的技能分类状态控制器，由代码生成器产出 `selectedSkillCategoryProvider`；`null` 表示显示全部技能。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：在路由切换期间保留用户已经选中的技能分类。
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

/// 当前选中的技能分类状态控制器，由代码生成器产出 `selectedSkillCategoryProvider`；`null` 表示显示全部技能。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：在路由切换期间保留用户已经选中的技能分类。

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

/// 根据当前简历快照和选中分类自动算出过滤并排好序的技能列表，生成 `filteredSkillsProvider`。
///
/// 【依赖来源】
/// - `ref.watch(resumeSnapshotProvider)`：订阅本文件 `ResumeSnapshotNotifier` 管理的异步简历总览快照；
/// - `ref.watch(selectedSkillCategoryProvider)`：订阅本文件 `SelectedSkillCategoryNotifier` 保存的当前选中分类；
/// - `ref.watch(filterSkillsByCategoryUseCaseProvider)`：订阅 `data_providers.dart` 提供的 `FilterSkillsByCategoryUseCase`。
/// Riverpod 依赖图会自动监听这三项依赖，简历更新或用户切换分类时立刻重新计算并通知订阅方。
// 【注解】@riverpod（来自 `package:riverpod_annotation`）：采用默认的按需自动释放策略，没有页面监听时自动回收计算缓存。

@ProviderFor(filteredSkills)
final filteredSkillsProvider = FilteredSkillsProvider._();

/// 根据当前简历快照和选中分类自动算出过滤并排好序的技能列表，生成 `filteredSkillsProvider`。
///
/// 【依赖来源】
/// - `ref.watch(resumeSnapshotProvider)`：订阅本文件 `ResumeSnapshotNotifier` 管理的异步简历总览快照；
/// - `ref.watch(selectedSkillCategoryProvider)`：订阅本文件 `SelectedSkillCategoryNotifier` 保存的当前选中分类；
/// - `ref.watch(filterSkillsByCategoryUseCaseProvider)`：订阅 `data_providers.dart` 提供的 `FilterSkillsByCategoryUseCase`。
/// Riverpod 依赖图会自动监听这三项依赖，简历更新或用户切换分类时立刻重新计算并通知订阅方。
// 【注解】@riverpod（来自 `package:riverpod_annotation`）：采用默认的按需自动释放策略，没有页面监听时自动回收计算缓存。

final class FilteredSkillsProvider
    extends $FunctionalProvider<List<SkillDto>, List<SkillDto>, List<SkillDto>>
    with $Provider<List<SkillDto>> {
  /// 根据当前简历快照和选中分类自动算出过滤并排好序的技能列表，生成 `filteredSkillsProvider`。
  ///
  /// 【依赖来源】
  /// - `ref.watch(resumeSnapshotProvider)`：订阅本文件 `ResumeSnapshotNotifier` 管理的异步简历总览快照；
  /// - `ref.watch(selectedSkillCategoryProvider)`：订阅本文件 `SelectedSkillCategoryNotifier` 保存的当前选中分类；
  /// - `ref.watch(filterSkillsByCategoryUseCaseProvider)`：订阅 `data_providers.dart` 提供的 `FilterSkillsByCategoryUseCase`。
  /// Riverpod 依赖图会自动监听这三项依赖，简历更新或用户切换分类时立刻重新计算并通知订阅方。
  // 【注解】@riverpod（来自 `package:riverpod_annotation`）：采用默认的按需自动释放策略，没有页面监听时自动回收计算缓存。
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

String _$filteredSkillsHash() => r'd9a461ad2bd81361ad813a2d630c6c0da071662f';

/// 按项目路由标识 `slug` 查找对应项目详情的带参派生 Provider，生成 `projectBySlugProvider(slug)`。
///
/// 【依赖来源】通过 `ref.watch(resumeSnapshotProvider)` 订阅本文件 `ResumeSnapshotNotifier` 的简历总览快照，
/// 若首屏数据尚未加载完成则先从本地 `DemoResumeData.projects` 查找，确保直链打开 `/projects/:slug` 时不会空白。
// 【注解】@riverpod（来自 `package:riverpod_annotation`）：当函数除了 `Ref ref` 之外还带有业务参数 `String slug` 时，
//   代码生成器会自动把它生成为 Family Provider，按不同的 `slug` 分别缓存，离开详情页无人监听后自动释放。

@ProviderFor(projectBySlug)
final projectBySlugProvider = ProjectBySlugFamily._();

/// 按项目路由标识 `slug` 查找对应项目详情的带参派生 Provider，生成 `projectBySlugProvider(slug)`。
///
/// 【依赖来源】通过 `ref.watch(resumeSnapshotProvider)` 订阅本文件 `ResumeSnapshotNotifier` 的简历总览快照，
/// 若首屏数据尚未加载完成则先从本地 `DemoResumeData.projects` 查找，确保直链打开 `/projects/:slug` 时不会空白。
// 【注解】@riverpod（来自 `package:riverpod_annotation`）：当函数除了 `Ref ref` 之外还带有业务参数 `String slug` 时，
//   代码生成器会自动把它生成为 Family Provider，按不同的 `slug` 分别缓存，离开详情页无人监听后自动释放。

final class ProjectBySlugProvider
    extends $FunctionalProvider<ProjectDto?, ProjectDto?, ProjectDto?>
    with $Provider<ProjectDto?> {
  /// 按项目路由标识 `slug` 查找对应项目详情的带参派生 Provider，生成 `projectBySlugProvider(slug)`。
  ///
  /// 【依赖来源】通过 `ref.watch(resumeSnapshotProvider)` 订阅本文件 `ResumeSnapshotNotifier` 的简历总览快照，
  /// 若首屏数据尚未加载完成则先从本地 `DemoResumeData.projects` 查找，确保直链打开 `/projects/:slug` 时不会空白。
  // 【注解】@riverpod（来自 `package:riverpod_annotation`）：当函数除了 `Ref ref` 之外还带有业务参数 `String slug` 时，
  //   代码生成器会自动把它生成为 Family Provider，按不同的 `slug` 分别缓存，离开详情页无人监听后自动释放。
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

/// 按项目路由标识 `slug` 查找对应项目详情的带参派生 Provider，生成 `projectBySlugProvider(slug)`。
///
/// 【依赖来源】通过 `ref.watch(resumeSnapshotProvider)` 订阅本文件 `ResumeSnapshotNotifier` 的简历总览快照，
/// 若首屏数据尚未加载完成则先从本地 `DemoResumeData.projects` 查找，确保直链打开 `/projects/:slug` 时不会空白。
// 【注解】@riverpod（来自 `package:riverpod_annotation`）：当函数除了 `Ref ref` 之外还带有业务参数 `String slug` 时，
//   代码生成器会自动把它生成为 Family Provider，按不同的 `slug` 分别缓存，离开详情页无人监听后自动释放。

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

  /// 按项目路由标识 `slug` 查找对应项目详情的带参派生 Provider，生成 `projectBySlugProvider(slug)`。
  ///
  /// 【依赖来源】通过 `ref.watch(resumeSnapshotProvider)` 订阅本文件 `ResumeSnapshotNotifier` 的简历总览快照，
  /// 若首屏数据尚未加载完成则先从本地 `DemoResumeData.projects` 查找，确保直链打开 `/projects/:slug` 时不会空白。
  // 【注解】@riverpod（来自 `package:riverpod_annotation`）：当函数除了 `Ref ref` 之外还带有业务参数 `String slug` 时，
  //   代码生成器会自动把它生成为 Family Provider，按不同的 `slug` 分别缓存，离开详情页无人监听后自动释放。

  ProjectBySlugProvider call(String slug) =>
      ProjectBySlugProvider._(argument: slug, from: this);

  @override
  String toString() => r'projectBySlugProvider';
}
