// =============================================================================
// 【文件定位】简历异步状态与派生组合 Provider（fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（`features/resume/provider/`）。
// - 【作用与原理】
//   本文件集中展示 Riverpod 3 在简历模块中的四类典型状态节点：
//   1. `ResumeSnapshotNotifier`（`AsyncNotifier`）：`build()` 直接调用 `LoadResumeOverviewUseCase` 返回
//      `Future<ResumeOverviewResult>`，由 Riverpod 自动包装为 `AsyncValue<ResumeOverviewResult>`，自带加载中、成功、失败三种状态；
//   2. `SelectedSkillCategoryNotifier`（`Notifier`）：保存用户当前点击选中的技能分类名称；
//   3. `filteredSkills`（派生组合 Provider）：同时订阅简历快照和选中分类，委托 `FilterSkillsByCategoryUseCase`
//      在任意上游变化时自动重算过滤并排序后的技能列表；
//   4. `projectBySlug`（带参 Family Provider）：根据路由 `/projects/:slug` 的 `slug` 参数分别缓存并查找对应项目。
// - 【依赖来源与调用链路】
//   * 上游依赖：`fl_app_client_riverpod/lib/providers/data_providers.dart` 中的 `loadResumeOverviewUseCaseProvider` 与
//     `filterSkillsByCategoryUseCaseProvider`；
//   * 下游消费方：`fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart`（主外壳与局域项目详情页）
//     与 `fl_app_client_riverpod/test/riverpod_suite_test.dart`。
// - 【数据流向】
//   `resumeRepositoryProvider` ──▶ `loadResumeOverviewUseCaseProvider` ──▶ `resumeSnapshotProvider`
//   ──▶ 一路流向 `PortfolioShellPage` 渲染首屏名片、履历和项目，另一路与 `selectedSkillCategoryProvider` 汇入
//       `filteredSkillsProvider` 及 `projectBySlugProvider(slug)` 自动产出派生数据。
// - 【对比学习】
//   `fl_app_client_bloc` 与 `fl_app_client_cubit` 需手工定义 `initial / loading / loaded / failure` 联合状态类并手动 `emit`；
//   本文件让 `AsyncNotifier.build()` 直接返回 `Future<ResumeOverviewResult>`，加载中与错误态转换全部由 Riverpod 框架自动接管。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `SkillDto`、`ProjectDto` 与本地兜底常量 `DemoResumeData`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Riverpod 代码生成注解库，获取 `@Riverpod`、`@riverpod` 与依赖图句柄 `Ref`。
import 'package:riverpod_annotation/riverpod_annotation.dart';

// 引入首屏简历总览用例结果模型 `ResumeOverviewResult`。
import '../../../domain/usecases/load_resume_overview_use_case.dart';
// 引入本应用全局依赖与用例 Provider（`loadResumeOverviewUseCaseProvider`、`filterSkillsByCategoryUseCaseProvider`）。
import '../../../providers/data_providers.dart';

// 【规则级别】《框架强制》 引入 `riverpod_generator` 自动生成的 Provider 定义与抽象基类（`_$ResumeSnapshotNotifier`、`_$SelectedSkillCategoryNotifier` 等），严禁手动修改。
part 'resume_providers.g.dart';

// 【分区】一、首屏简历总览异步状态控制器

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
@Riverpod(keepAlive: true)
class ResumeSnapshotNotifier extends _$ResumeSnapshotNotifier {
  // 【注解】@override（Dart 内置常量注解）：覆写生成基类的异步 `build()`，首次被界面或派生 Provider 订阅时自动拉取并整理简历；无等效替代注解。
  @override
  Future<ResumeOverviewResult> build() =>
      ref.watch(loadResumeOverviewUseCaseProvider)();

  /// 手动重新拉取并整理首屏简历总览数据，借助 `AsyncValue.guard` 安全捕获可能抛出的异常转为 `AsyncError`。
  ///
  /// 【避坑提醒】异步等待返回后必须检查 `if (!ref.mounted) return;`（Riverpod 3 新增的 Provider 存活属性），
  /// 避免测试容器或宿主已销毁后再写入 `state` 抛出异常。
  Future<void> refresh() async {
    // 先将状态切为加载中，通知界面顶部显示 2px 非阻塞加载细线。
    state = const AsyncLoading<ResumeOverviewResult>();
    // 使用 `AsyncValue.guard` 执行异步拉取：成功时返回 `AsyncData`，抛异常时自动捕获转为 `AsyncError`。
    final nextState = await AsyncValue.guard<ResumeOverviewResult>(
      () => ref.read(loadResumeOverviewUseCaseProvider)(),
    );
    if (!ref.mounted) return;
    state = nextState;
  }
}

// 【分区】二、技能分类筛选条件控制器

/// 当前选中的技能分类状态控制器，由代码生成器产出 `selectedSkillCategoryProvider`；`null` 表示显示全部技能。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：因 `build()` 同步返回 `String?`，生成器产出常驻的 `NotifierProvider`（`selectedSkillCategoryProvider`），
//   在路由切换期间保留用户已经选中的技能分类；
// - 等效写法：等效于手写 `class SelectedSkillCategoryNotifier extends Notifier<String?>` + `NotifierProvider`；
// - 选用理由：消除手写 Provider 声明样板并保持筛选条件跨路由持久。
@Riverpod(keepAlive: true)
class SelectedSkillCategoryNotifier extends _$SelectedSkillCategoryNotifier {
  // 【注解】@override（Dart 内置常量注解）：覆写基类 `build()`，默认返回 `null` 表示展示全部分类技能；无等效替代注解。
  @override
  String? build() => null;

  /// 切换当前选中的技能分类名称；传入 `null` 表示清空筛选条件、恢复展示全部技能。
  void select(
    // 目标技能分类名称（如 `'Java / Spring'`、`'全部'` 或 `null`），来自 `PortfolioShellPage` 转发的 `SkillsSectionView.onCategorySelected` 回调。
    String? category,
  ) {
    state = category;
  }
}

// 【分区】三、自动重算的派生组合与带参 Family Provider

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
@riverpod
List<SkillDto> filteredSkills(
  // Riverpod 依赖图句柄，用于同时订阅简历快照、选中分类与筛选用例 Provider。
  Ref ref,
) {
  // 【规则级别】《框架强制》 Riverpod 3 统一使用 `AsyncValue.value` 读取最近一次成功值（未就绪时为 `null`），已废弃旧版 `valueOrNull`。
  final snapshot = ref.watch(resumeSnapshotProvider);
  final selectedCategory = ref.watch(selectedSkillCategoryProvider);
  // 异步首屏尚未返回时用本地演示技能列表垫底，确保界面立即可渲染。
  final allSkills = snapshot.value?.bundle.skills ?? DemoResumeData.skills;
  final filterUseCase = ref.watch(filterSkillsByCategoryUseCaseProvider);

  return filterUseCase(
    allSkills: allSkills,
    selectedCategory: selectedCategory,
  );
}

/// 按项目路由标识 `slug` 查找对应项目详情的带参派生 Provider，生成 `projectBySlugProvider(slug)`。
///
/// 【依赖来源】订阅 `resumeSnapshotProvider`（未就绪时回退 `DemoResumeData.projects`），
/// 被 `fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart` 的 `ProjectDetailRouteOverlay` 订阅。
// 【注解】@riverpod（来自 `package:riverpod_annotation`）：
// - 实际效果：因函数在 `Ref ref` 之外额外接收了业务参数 `String slug`，代码生成器自动生成带参 Family Provider
//   （`projectBySlugProvider(slug)`），按不同 `slug` 分别缓存查找结果，离开详情页无人监听后自动释放；
// - 等效写法：完全等效于 `@Riverpod(keepAlive: false)`，手写等效形式为 `Provider.autoDispose.family<ProjectDto?, String>((ref, slug) => ...)`；
// - 选用理由：免去手写 `.family` 泛型签名，且每个项目详情参数天然享有独立缓存与自动内存回收。
@riverpod
ProjectDto? projectBySlug(
  // Riverpod 依赖图句柄，用于订阅 `resumeSnapshotProvider`。
  Ref ref,
  // 目标项目的 URL 唯一标识（例如 `'flsp-monorepo'`），由 `ProjectDetailRouteOverlay` 从 `/projects/:slug` 路由参数传入。
  String slug,
) {
  final snapshot = ref.watch(resumeSnapshotProvider);
  final projects = snapshot.value?.bundle.projects ?? DemoResumeData.projects;
  for (final project in projects) {
    if (project.slug == slug) {
      return project;
    }
  }
  return null;
}
