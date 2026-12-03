// =============================================================================
// 【L1 文件定位】简历异步状态与派生组合 Provider 集合（fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart）
// -----------------------------------------------------------------------------
// - 职责：集中示范 Riverpod 3 最具标志性的四大架构能力，与 Bloc/Cubit 版本形成鲜明对照：
//   1) `ResumeSnapshotNotifier`（`AsyncNotifier`）：直接返回 `Future<ResumeLoadResult>`，由框架的
//      `AsyncValue` 自动管理 loading / data / error 三态，无需手写四态密封联合类；
//   2) `SelectedSkillCategoryNotifier`（`Notifier`）：用极简几行代码维护当前选中的技能分类过滤值；
//   3) `filteredSkills`（派生组合 Provider）：自动监听上面两个 Provider，只要简历数据或选中分类任意
//      一方变化，就会精准自动重算过滤后的技能列表，零手动同步逻辑；
//   4) `projectBySlug`（Family 带参 Provider）：根据 `/projects/:slug` 路由参数动态按 `slug` 缓存并
//      查询对应项目详情，供局域详情路由页直接订阅。
// - 上下游联动：
//   * 上游依赖：订阅 `lib/providers/data_providers.dart` 中的 `resumeRepositoryProvider`；
//   * 下游消费：`lib/pages/portfolio_shell_page.dart`（主外壳与项目详情覆盖层）及 `test/riverpod_suite_test.dart`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../../../providers/data_providers.dart';

// 引入由 `riverpod_generator` 自动生成的四个 Provider 及其基类（`_$ResumeSnapshotNotifier` 等）。
part 'resume_providers.g.dart';

/// 首屏简历聚合包与 MyBatis 技能统计报表的异步状态控制器（自动生成 `resumeSnapshotProvider`）。
///
/// 相比 Bloc/Cubit 需要手动定义 `initial / loading / loaded / failure` 四个状态分支并在请求前后
/// 显式 `emit`，继承异步生成基类后只需在 `build()` 里返回 `Future`，框架会自动包装成 `AsyncValue`。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：把生成的
/// `resumeSnapshotProvider` 设为全局常驻，确保在主画布与项目详情之间切换时不会重复重新请求接口。
@Riverpod(keepAlive: true)
class ResumeSnapshotNotifier extends _$ResumeSnapshotNotifier {
  // 【注解】`@override`（Dart 核心内置注解）：准确覆写生成基类的异步 `build()` 方法，
  // 首次被任意组件或 Provider 订阅时自动调用仓储层并发拉取首屏快照。
  @override
  Future<ResumeLoadResult> build() =>
      ref.watch(resumeRepositoryProvider).loadResumeSnapshot();

  /// 手动触发重新拉取首屏简历快照，并借助 `AsyncValue.guard` 安全收敛异步结果。
  Future<void> refresh() async {
    state = const AsyncLoading<ResumeLoadResult>();
    final nextState = await AsyncValue.guard<ResumeLoadResult>(
      () => ref.read(resumeRepositoryProvider).loadResumeSnapshot(),
    );
    // Riverpod 3 新增的存活检查：如果异步等待期间容器已被销毁，则直接返回避免抛异常。
    if (!ref.mounted) return;
    state = nextState;
  }
}

/// 技能分类筛选条件控制器（自动生成 `selectedSkillCategoryProvider`），`null` 代表展示「全部」技能。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：让用户选中的技能分类
/// 在页面切换期间保持记忆，不会被意外清空。
@Riverpod(keepAlive: true)
class SelectedSkillCategoryNotifier extends _$SelectedSkillCategoryNotifier {
  // 【注解】`@override`（Dart 核心内置注解）：覆写基类 `build()`，默认初始选中态为 `null`（全部技能）。
  @override
  String? build() => null;

  /// 更新当前选中的技能分类名称；传入 `null` 表示清除过滤条件回到全量技能视图。
  void select(String? category) {
    state = category;
  }
}

/// 派生组合 Provider（自动生成 `filteredSkillsProvider`）：根据当前简历快照与选中分类实时产出过滤结果。
///
/// 当上游 `resumeSnapshotProvider` 完成加载，或用户点击分类胶囊修改 `selectedSkillCategoryProvider` 时，
/// Riverpod 依赖图会自动重新计算本函数并通知订阅方，彻底消除手动在多处状态间同步派生数据的心智负担。
///
/// 【注解】`@riverpod`（来自 `package:riverpod_annotation`）：使用默认的按需自动释放策略，无订阅者时
/// 自动回收缓存，适合轻量的纯计算派生状态。
@riverpod
List<SkillDto> filteredSkills(Ref ref) {
  // Riverpod 3 中 `AsyncValue.value` 在加载中或异常态也能安全返回最近缓存值或 `null`，无需再调用旧版 `valueOrNull`。
  final snapshot = ref.watch(resumeSnapshotProvider);
  final selectedCategory = ref.watch(selectedSkillCategoryProvider);
  final allSkills = snapshot.value?.bundle.skills ?? DemoResumeData.skills;

  if (selectedCategory == null || selectedCategory.isEmpty) {
    return allSkills;
  }
  return allSkills
      .where((skill) => skill.category == selectedCategory)
      .toList(growable: false);
}

/// Family 带参派生 Provider（自动生成 `projectBySlugProvider(slug)`）：按项目唯一标识精确检索项目详情。
///
/// `/projects/:slug` 路由页只需调用 `ref.watch(projectBySlugProvider(slug))`，即可精准订阅该项目的最新资料；
/// 当路由离开详情页且不再有组件监听该 `slug` 时，默认自动释放机制会回收本次按参数建立的缓存节点。
///
/// 【注解】`@riverpod`（来自 `package:riverpod_annotation`）：当函数除了 `Ref ref` 外还接收额外业务参数时，
/// 代码生成器会自动将其编译为带参数缓存的 Family Provider。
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
