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
/// - `build()` 通过 `ref.watch(loadResumeOverviewUseCaseProvider)` 订阅 `data_providers.dart` 的用例单例，
///   当测试覆写 `resumeRepositoryProvider` 或用例 Provider 时会自动重新触发加载；
/// - `refresh()` 通过 `ref.read(loadResumeOverviewUseCaseProvider)` 按需读取同一用例重新执行。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：因 `build()` 返回 `Future<ResumeOverviewResult>`，生成器自动产出常驻的 `AsyncNotifierProvider`（`resumeSnapshotProvider`），
//   在首页 `/` 与详情 `/projects/:slug` 间跳转时不会销毁重建或重复请求后端；
// - 等效写法：不使用代码生成时等效于手写 `class ResumeSnapshotNotifier extends AsyncNotifier<ResumeOverviewResult>` +
//   `final resumeSnapshotProvider = AsyncNotifierProvider<ResumeSnapshotNotifier, ResumeOverviewResult>(ResumeSnapshotNotifier.new);`；
// - 选用理由：既享有代码生成的简洁语法与 `ref` 类型安全，又保证全站核心简历快照常驻内存。

@ProviderFor(ResumeSnapshotNotifier)
final resumeSnapshotProvider = ResumeSnapshotNotifierProvider._();

/// 首屏简历总览数据异步控制器，由代码生成器按命名规则生成 `resumeSnapshotProvider`。
///
/// 【依赖来源】
/// - `build()` 通过 `ref.watch(loadResumeOverviewUseCaseProvider)` 订阅 `data_providers.dart` 的用例单例，
///   当测试覆写 `resumeRepositoryProvider` 或用例 Provider 时会自动重新触发加载；
/// - `refresh()` 通过 `ref.read(loadResumeOverviewUseCaseProvider)` 按需读取同一用例重新执行。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：因 `build()` 返回 `Future<ResumeOverviewResult>`，生成器自动产出常驻的 `AsyncNotifierProvider`（`resumeSnapshotProvider`），
//   在首页 `/` 与详情 `/projects/:slug` 间跳转时不会销毁重建或重复请求后端；
// - 等效写法：不使用代码生成时等效于手写 `class ResumeSnapshotNotifier extends AsyncNotifier<ResumeOverviewResult>` +
//   `final resumeSnapshotProvider = AsyncNotifierProvider<ResumeSnapshotNotifier, ResumeOverviewResult>(ResumeSnapshotNotifier.new);`；
// - 选用理由：既享有代码生成的简洁语法与 `ref` 类型安全，又保证全站核心简历快照常驻内存。
final class ResumeSnapshotNotifierProvider
    extends
        $AsyncNotifierProvider<ResumeSnapshotNotifier, ResumeOverviewResult> {
  /// 首屏简历总览数据异步控制器，由代码生成器按命名规则生成 `resumeSnapshotProvider`。
  ///
  /// 【依赖来源】
  /// - `build()` 通过 `ref.watch(loadResumeOverviewUseCaseProvider)` 订阅 `data_providers.dart` 的用例单例，
  ///   当测试覆写 `resumeRepositoryProvider` 或用例 Provider 时会自动重新触发加载；
  /// - `refresh()` 通过 `ref.read(loadResumeOverviewUseCaseProvider)` 按需读取同一用例重新执行。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
  // - 实际效果：因 `build()` 返回 `Future<ResumeOverviewResult>`，生成器自动产出常驻的 `AsyncNotifierProvider`（`resumeSnapshotProvider`），
  //   在首页 `/` 与详情 `/projects/:slug` 间跳转时不会销毁重建或重复请求后端；
  // - 等效写法：不使用代码生成时等效于手写 `class ResumeSnapshotNotifier extends AsyncNotifier<ResumeOverviewResult>` +
  //   `final resumeSnapshotProvider = AsyncNotifierProvider<ResumeSnapshotNotifier, ResumeOverviewResult>(ResumeSnapshotNotifier.new);`；
  // - 选用理由：既享有代码生成的简洁语法与 `ref` 类型安全，又保证全站核心简历快照常驻内存。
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
/// - `build()` 通过 `ref.watch(loadResumeOverviewUseCaseProvider)` 订阅 `data_providers.dart` 的用例单例，
///   当测试覆写 `resumeRepositoryProvider` 或用例 Provider 时会自动重新触发加载；
/// - `refresh()` 通过 `ref.read(loadResumeOverviewUseCaseProvider)` 按需读取同一用例重新执行。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：因 `build()` 返回 `Future<ResumeOverviewResult>`，生成器自动产出常驻的 `AsyncNotifierProvider`（`resumeSnapshotProvider`），
//   在首页 `/` 与详情 `/projects/:slug` 间跳转时不会销毁重建或重复请求后端；
// - 等效写法：不使用代码生成时等效于手写 `class ResumeSnapshotNotifier extends AsyncNotifier<ResumeOverviewResult>` +
//   `final resumeSnapshotProvider = AsyncNotifierProvider<ResumeSnapshotNotifier, ResumeOverviewResult>(ResumeSnapshotNotifier.new);`；
// - 选用理由：既享有代码生成的简洁语法与 `ref` 类型安全，又保证全站核心简历快照常驻内存。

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
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：因 `build()` 同步返回 `String?`，生成器产出常驻的 `NotifierProvider`（`selectedSkillCategoryProvider`），
//   在路由切换期间保留用户已经选中的技能分类；
// - 等效写法：等效于手写 `class SelectedSkillCategoryNotifier extends Notifier<String?>` + `NotifierProvider`；
// - 选用理由：消除手写 Provider 声明样板并保持筛选条件跨路由持久。

@ProviderFor(SelectedSkillCategoryNotifier)
final selectedSkillCategoryProvider = SelectedSkillCategoryNotifierProvider._();

/// 当前选中的技能分类状态控制器，由代码生成器产出 `selectedSkillCategoryProvider`；`null` 表示显示全部技能。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：因 `build()` 同步返回 `String?`，生成器产出常驻的 `NotifierProvider`（`selectedSkillCategoryProvider`），
//   在路由切换期间保留用户已经选中的技能分类；
// - 等效写法：等效于手写 `class SelectedSkillCategoryNotifier extends Notifier<String?>` + `NotifierProvider`；
// - 选用理由：消除手写 Provider 声明样板并保持筛选条件跨路由持久。
final class SelectedSkillCategoryNotifierProvider
    extends $NotifierProvider<SelectedSkillCategoryNotifier, String?> {
  /// 当前选中的技能分类状态控制器，由代码生成器产出 `selectedSkillCategoryProvider`；`null` 表示显示全部技能。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
  // - 实际效果：因 `build()` 同步返回 `String?`，生成器产出常驻的 `NotifierProvider`（`selectedSkillCategoryProvider`），
  //   在路由切换期间保留用户已经选中的技能分类；
  // - 等效写法：等效于手写 `class SelectedSkillCategoryNotifier extends Notifier<String?>` + `NotifierProvider`；
  // - 选用理由：消除手写 Provider 声明样板并保持筛选条件跨路由持久。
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
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：因 `build()` 同步返回 `String?`，生成器产出常驻的 `NotifierProvider`（`selectedSkillCategoryProvider`），
//   在路由切换期间保留用户已经选中的技能分类；
// - 等效写法：等效于手写 `class SelectedSkillCategoryNotifier extends Notifier<String?>` + `NotifierProvider`；
// - 选用理由：消除手写 Provider 声明样板并保持筛选条件跨路由持久。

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
/// 【依赖来源】同时 `ref.watch` 本文件的 `resumeSnapshotProvider`、`selectedSkillCategoryProvider`
/// 以及 `data_providers.dart` 的 `filterSkillsByCategoryUseCaseProvider`；任意上游变化即自动重算。
// 【注解】@riverpod（来自 `package:riverpod_annotation`）：
// - 实际效果：等同于 `@Riverpod(keepAlive: false)`，为该函数生成支持自动释放（autoDispose）的派生 `Provider<List<SkillDto>>`，
//   当没有任何页面或测试订阅 `filteredSkillsProvider` 时自动回收缓存；
// - 等效写法：与 `@Riverpod(keepAlive: false)` 100% 等效（源码中 `@riverpod` 就是 `const Riverpod()`，其 `keepAlive` 默认值即 `false`）；
//   手写等效形式为 `final filteredSkillsProvider = Provider.autoDispose<List<SkillDto>>((ref) => ...);`；
// - 选用理由：派生计算结果随时可按上游状态零成本重算，按需自动释放可节省内存。

@ProviderFor(filteredSkills)
final filteredSkillsProvider = FilteredSkillsProvider._();

/// 根据当前简历快照和选中分类自动算出过滤并排好序的技能列表，生成 `filteredSkillsProvider`。
///
/// 【依赖来源】同时 `ref.watch` 本文件的 `resumeSnapshotProvider`、`selectedSkillCategoryProvider`
/// 以及 `data_providers.dart` 的 `filterSkillsByCategoryUseCaseProvider`；任意上游变化即自动重算。
// 【注解】@riverpod（来自 `package:riverpod_annotation`）：
// - 实际效果：等同于 `@Riverpod(keepAlive: false)`，为该函数生成支持自动释放（autoDispose）的派生 `Provider<List<SkillDto>>`，
//   当没有任何页面或测试订阅 `filteredSkillsProvider` 时自动回收缓存；
// - 等效写法：与 `@Riverpod(keepAlive: false)` 100% 等效（源码中 `@riverpod` 就是 `const Riverpod()`，其 `keepAlive` 默认值即 `false`）；
//   手写等效形式为 `final filteredSkillsProvider = Provider.autoDispose<List<SkillDto>>((ref) => ...);`；
// - 选用理由：派生计算结果随时可按上游状态零成本重算，按需自动释放可节省内存。

final class FilteredSkillsProvider
    extends $FunctionalProvider<List<SkillDto>, List<SkillDto>, List<SkillDto>>
    with $Provider<List<SkillDto>> {
  /// 根据当前简历快照和选中分类自动算出过滤并排好序的技能列表，生成 `filteredSkillsProvider`。
  ///
  /// 【依赖来源】同时 `ref.watch` 本文件的 `resumeSnapshotProvider`、`selectedSkillCategoryProvider`
  /// 以及 `data_providers.dart` 的 `filterSkillsByCategoryUseCaseProvider`；任意上游变化即自动重算。
  // 【注解】@riverpod（来自 `package:riverpod_annotation`）：
  // - 实际效果：等同于 `@Riverpod(keepAlive: false)`，为该函数生成支持自动释放（autoDispose）的派生 `Provider<List<SkillDto>>`，
  //   当没有任何页面或测试订阅 `filteredSkillsProvider` 时自动回收缓存；
  // - 等效写法：与 `@Riverpod(keepAlive: false)` 100% 等效（源码中 `@riverpod` 就是 `const Riverpod()`，其 `keepAlive` 默认值即 `false`）；
  //   手写等效形式为 `final filteredSkillsProvider = Provider.autoDispose<List<SkillDto>>((ref) => ...);`；
  // - 选用理由：派生计算结果随时可按上游状态零成本重算，按需自动释放可节省内存。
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
/// 【依赖来源】订阅 `resumeSnapshotProvider`（未就绪时回退 `DemoResumeData.projects`），
/// 被 `fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart` 的 `ProjectDetailRouteOverlay` 订阅。
// 【注解】@riverpod（来自 `package:riverpod_annotation`）：
// - 实际效果：因函数在 `Ref ref` 之外额外接收了业务参数 `String slug`，代码生成器自动生成带参 Family Provider
//   （`projectBySlugProvider(slug)`），按不同 `slug` 分别缓存查找结果，离开详情页无人监听后自动释放；
// - 等效写法：完全等效于 `@Riverpod(keepAlive: false)`，手写等效形式为 `Provider.autoDispose.family<ProjectDto?, String>((ref, slug) => ...)`；
// - 选用理由：免去手写 `.family` 泛型签名，且每个项目详情参数天然享有独立缓存与自动内存回收。

@ProviderFor(projectBySlug)
final projectBySlugProvider = ProjectBySlugFamily._();

/// 按项目路由标识 `slug` 查找对应项目详情的带参派生 Provider，生成 `projectBySlugProvider(slug)`。
///
/// 【依赖来源】订阅 `resumeSnapshotProvider`（未就绪时回退 `DemoResumeData.projects`），
/// 被 `fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart` 的 `ProjectDetailRouteOverlay` 订阅。
// 【注解】@riverpod（来自 `package:riverpod_annotation`）：
// - 实际效果：因函数在 `Ref ref` 之外额外接收了业务参数 `String slug`，代码生成器自动生成带参 Family Provider
//   （`projectBySlugProvider(slug)`），按不同 `slug` 分别缓存查找结果，离开详情页无人监听后自动释放；
// - 等效写法：完全等效于 `@Riverpod(keepAlive: false)`，手写等效形式为 `Provider.autoDispose.family<ProjectDto?, String>((ref, slug) => ...)`；
// - 选用理由：免去手写 `.family` 泛型签名，且每个项目详情参数天然享有独立缓存与自动内存回收。

final class ProjectBySlugProvider
    extends $FunctionalProvider<ProjectDto?, ProjectDto?, ProjectDto?>
    with $Provider<ProjectDto?> {
  /// 按项目路由标识 `slug` 查找对应项目详情的带参派生 Provider，生成 `projectBySlugProvider(slug)`。
  ///
  /// 【依赖来源】订阅 `resumeSnapshotProvider`（未就绪时回退 `DemoResumeData.projects`），
  /// 被 `fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart` 的 `ProjectDetailRouteOverlay` 订阅。
  // 【注解】@riverpod（来自 `package:riverpod_annotation`）：
  // - 实际效果：因函数在 `Ref ref` 之外额外接收了业务参数 `String slug`，代码生成器自动生成带参 Family Provider
  //   （`projectBySlugProvider(slug)`），按不同 `slug` 分别缓存查找结果，离开详情页无人监听后自动释放；
  // - 等效写法：完全等效于 `@Riverpod(keepAlive: false)`，手写等效形式为 `Provider.autoDispose.family<ProjectDto?, String>((ref, slug) => ...)`；
  // - 选用理由：免去手写 `.family` 泛型签名，且每个项目详情参数天然享有独立缓存与自动内存回收。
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
/// 【依赖来源】订阅 `resumeSnapshotProvider`（未就绪时回退 `DemoResumeData.projects`），
/// 被 `fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart` 的 `ProjectDetailRouteOverlay` 订阅。
// 【注解】@riverpod（来自 `package:riverpod_annotation`）：
// - 实际效果：因函数在 `Ref ref` 之外额外接收了业务参数 `String slug`，代码生成器自动生成带参 Family Provider
//   （`projectBySlugProvider(slug)`），按不同 `slug` 分别缓存查找结果，离开详情页无人监听后自动释放；
// - 等效写法：完全等效于 `@Riverpod(keepAlive: false)`，手写等效形式为 `Provider.autoDispose.family<ProjectDto?, String>((ref, slug) => ...)`；
// - 选用理由：免去手写 `.family` 泛型签名，且每个项目详情参数天然享有独立缓存与自动内存回收。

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
  /// 【依赖来源】订阅 `resumeSnapshotProvider`（未就绪时回退 `DemoResumeData.projects`），
  /// 被 `fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart` 的 `ProjectDetailRouteOverlay` 订阅。
  // 【注解】@riverpod（来自 `package:riverpod_annotation`）：
  // - 实际效果：因函数在 `Ref ref` 之外额外接收了业务参数 `String slug`，代码生成器自动生成带参 Family Provider
  //   （`projectBySlugProvider(slug)`），按不同 `slug` 分别缓存查找结果，离开详情页无人监听后自动释放；
  // - 等效写法：完全等效于 `@Riverpod(keepAlive: false)`，手写等效形式为 `Provider.autoDispose.family<ProjectDto?, String>((ref, slug) => ...)`；
  // - 选用理由：免去手写 `.family` 泛型签名，且每个项目详情参数天然享有独立缓存与自动内存回收。

  ProjectBySlugProvider call(String slug) =>
      ProjectBySlugProvider._(argument: slug, from: this);

  @override
  String toString() => r'projectBySlugProvider';
}
