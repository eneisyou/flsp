// =============================================================================
// 【文件定位】简历异步状态与派生组合 Provider（fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（features/resume/provider/）。
// - 【作用与原理】
//   本文件集中展示 Riverpod 3 在简历模块中的四项核心写法：
//   1. `ResumeSnapshotNotifier`（`AsyncNotifier`）：`build()` 直接调用 `LoadResumeOverviewUseCase` 返回
//      `Future<ResumeOverviewResult>`，由 Riverpod 自动包装为 `AsyncValue`，自带加载中、成功、失败三种状态；
//   2. `SelectedSkillCategoryNotifier`（`Notifier`）：保存用户当前点击选中的技能分类名称；
//   3. `filteredSkills`（派生组合 Provider）：同时订阅简历快照和选中分类，再委托 `FilterSkillsByCategoryUseCase`
//      自动算出过滤并排好序的技能列表，上游任意一方变化就会自动重算；
//   4. `projectBySlug`（带参 Family Provider）：根据路由 `/projects/:slug` 里的 `slug` 按参数分别缓存并查找对应项目。
// - 【依赖来源】
//   * `loadResumeOverviewUseCaseProvider`：定义于 `lib/providers/data_providers.dart` 的 `@Riverpod(keepAlive: true)`
//     函数 `loadResumeOverviewUseCase(Ref ref)`，其内部通过 `ref.watch(resumeRepositoryProvider)` 注入 `ResumeRepository`；
//   * `filterSkillsByCategoryUseCaseProvider`：定义于 `lib/providers/data_providers.dart` 的 `@Riverpod(keepAlive: true)`
//     函数 `filterSkillsByCategoryUseCase(Ref ref)`，提供常量实例 `const FilterSkillsByCategoryUseCase()`。
// - 【调用链路】
//   * 上游依赖：`lib/providers/data_providers.dart` 中的简历用例 Provider；
//   * 下游消费方：`lib/pages/portfolio_shell_page.dart`（主外壳与局域项目详情页）以及 `test/riverpod_suite_test.dart`。
// - 【数据流向】
//   `resumeRepositoryProvider` ──▶ `loadResumeOverviewUseCaseProvider` ──▶ `resumeSnapshotProvider`
//   ──▶ 一路流向 `PortfolioShellPage` 渲染首屏名片、履历和项目，另一路与 `selectedSkillCategoryProvider` 汇入
//       `filteredSkillsProvider` 及 `projectBySlugProvider(slug)` 自动产出派生数据。
// - 【对比学习】
//   Bloc/Cubit 版本需要手工定义 `initial / loading / loaded / failure` 四个状态类并在方法里手动调用 `emit`；
//   Riverpod 版本让 `AsyncNotifier.build()` 直接返回 `Future<ResumeOverviewResult>`，加载与错误切换由框架自动完成。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../../../domain/usecases/load_resume_overview_use_case.dart';
import '../../../providers/data_providers.dart';

// 【规则级别】[框架强制] 引入 `riverpod_generator` 自动生成的 Provider 定义与基类（`_$ResumeSnapshotNotifier` 等）。
part 'resume_providers.g.dart';

// 【分区】一、首屏简历总览异步状态控制器

/// 首屏简历总览数据异步控制器，由代码生成器按命名规则生成 `resumeSnapshotProvider`。
///
/// 【依赖来源】
/// - 在 `build()` 中通过 `ref.watch(loadResumeOverviewUseCaseProvider)` 订阅 `data_providers.dart` 中常驻缓存的
///   `LoadResumeOverviewUseCase`（其内部又订阅 `resumeRepositoryProvider`），因此当测试覆写仓储或用例时会自动生效；
/// - 在 `refresh()` 中通过 `ref.read(loadResumeOverviewUseCaseProvider)` 按需读取同一个用例实例并重新执行。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：让首屏简历快照在整个应用生命周期内常驻，
//   用户在主画布 `/` 和项目详情 `/projects/:slug` 之间来回切换时不会重复发网络请求。
@Riverpod(keepAlive: true)
class ResumeSnapshotNotifier extends _$ResumeSnapshotNotifier {
  // 【注解】@override（Dart 内置注解）：覆写生成基类的异步 `build()`，首次被界面或派生 Provider 订阅时自动拉取并整理简历。
  @override
  Future<ResumeOverviewResult> build() =>
      ref.watch(loadResumeOverviewUseCaseProvider)();

  /// 手动重新拉取并整理首屏简历总览数据，借助 `AsyncValue.guard` 安全捕获可能抛出的异常。
  ///
  /// 【避坑提醒】异步等待返回后必须检查 `if (!ref.mounted) return;`：这是 Riverpod 3 新增的存活判断，
  /// 可以避免测试容器或页面提前销毁后继续写 `state` 触发异常。
  Future<void> refresh() async {
    state = const AsyncLoading<ResumeOverviewResult>();
    final nextState = await AsyncValue.guard<ResumeOverviewResult>(
      () => ref.read(loadResumeOverviewUseCaseProvider)(),
    );
    if (!ref.mounted) return;
    state = nextState;
  }
}

// 【分区】二、技能分类筛选条件控制器

/// 当前选中的技能分类状态控制器，由代码生成器产出 `selectedSkillCategoryProvider`；`null` 表示显示全部技能。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：在路由切换期间保留用户已经选中的技能分类。
@Riverpod(keepAlive: true)
class SelectedSkillCategoryNotifier extends _$SelectedSkillCategoryNotifier {
  // 【注解】@override（Dart 内置注解）：覆写基类 `build()`，初始值设为 `null`（展示全部技能）。
  @override
  String? build() => null;

  /// 切换当前选中的技能分类名称；传入 `null` 表示清空筛选条件、恢复展示全部技能。
  void select(String? category) {
    state = category;
  }
}

// 【分区】三、自动重算的派生组合与带参 Family Provider

/// 根据当前简历快照和选中分类自动算出过滤并排好序的技能列表，生成 `filteredSkillsProvider`。
///
/// 【依赖来源】
/// - `ref.watch(resumeSnapshotProvider)`：订阅本文件 `ResumeSnapshotNotifier` 管理的异步简历总览快照；
/// - `ref.watch(selectedSkillCategoryProvider)`：订阅本文件 `SelectedSkillCategoryNotifier` 保存的当前选中分类；
/// - `ref.watch(filterSkillsByCategoryUseCaseProvider)`：订阅 `data_providers.dart` 提供的 `FilterSkillsByCategoryUseCase`。
/// Riverpod 依赖图会自动监听这三项依赖，简历更新或用户切换分类时立刻重新计算并通知订阅方。
// 【注解】@riverpod（来自 `package:riverpod_annotation`）：采用默认的按需自动释放策略，没有页面监听时自动回收计算缓存。
@riverpod
List<SkillDto> filteredSkills(Ref ref) {
  // 【规则级别】[框架强制] Riverpod 3 中统一用 `AsyncValue.value` 读取最近一次成功值（未就绪时为 `null`），不再使用旧版 `valueOrNull`。
  final snapshot = ref.watch(resumeSnapshotProvider);
  final selectedCategory = ref.watch(selectedSkillCategoryProvider);
  final allSkills = snapshot.value?.bundle.skills ?? DemoResumeData.skills;
  final filterUseCase = ref.watch(filterSkillsByCategoryUseCaseProvider);

  return filterUseCase(
    allSkills: allSkills,
    selectedCategory: selectedCategory,
  );
}

/// 按项目路由标识 `slug` 查找对应项目详情的带参派生 Provider，生成 `projectBySlugProvider(slug)`。
///
/// 【依赖来源】通过 `ref.watch(resumeSnapshotProvider)` 订阅本文件 `ResumeSnapshotNotifier` 的简历总览快照，
/// 若首屏数据尚未加载完成则先从本地 `DemoResumeData.projects` 查找，确保直链打开 `/projects/:slug` 时不会空白。
// 【注解】@riverpod（来自 `package:riverpod_annotation`）：当函数除了 `Ref ref` 之外还带有业务参数 `String slug` 时，
//   代码生成器会自动把它生成为 Family Provider，按不同的 `slug` 分别缓存，离开详情页无人监听后自动释放。
@riverpod
ProjectDto? projectBySlug(Ref ref, String slug) {
  final snapshot = ref.watch(resumeSnapshotProvider);
  final projects = snapshot.value?.bundle.projects ?? DemoResumeData.projects;
  for (final project in projects) {
    if (project.slug == slug) {
      return project;
    }
  }
  return null;
}
