// =============================================================================
// 【文件定位】简历与技能统计方法驱动状态管理器（fl_app_client_cubit/lib/features/resume/cubit/resume_cubit.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（features/resume/cubit/），对外提供直接可调用的方法接口。
// - 【作用与原理】
//   负责管理首屏简历数据包、技能分类统计报表、经过排序和筛选后的技能列表 `filteredSkills`、
//   分类标签列表 `skillCategories` 以及当前选中的分类 `selectedCategory`。
//   本类本身不直接写排序、过滤或网络降级细节，而是把这些业务规则分别交给两个领域用例处理，
//   自己只专注于接收方法调用并按顺序发出不可变状态快照。
// - 【依赖来源】
//   * 构造器参数 `_loadResumeOverviewUseCase`（类型 `LoadResumeOverviewUseCase` 定义于
//     `lib/domain/usecases/load_resume_overview_use_case.dart`）：
//     - 该类标有 `@injectable`，由 `lib/di/injection.config.dart` 自动从 `get_it` 取出
//       `ResumeRepository` 单例构造后注入本类；
//   * 构造器参数 `_filterSkillsByCategoryUseCase`（类型 `FilterSkillsByCategoryUseCase` 定义于
//     `lib/domain/usecases/filter_skills_by_category_use_case.dart`）：
//     - 该类标有 `@injectable` 且无外部依赖，由 `lib/di/injection.config.dart` 自动实例化并注入本类；
//   * 本类自身标有 `@injectable`，在 `lib/main.dart` 的 `MultiBlocProvider` 中通过 `getIt<ResumeCubit>()` 获取。
// - 【调用链路】
//   * 上游调用方：`lib/main.dart` 启动时立即调用 `load()`；`lib/pages/portfolio_shell_page.dart`
//     在用户点击分类标签时通过 `context.read<ResumeCubit>().selectCategory(category)` 触发筛选；
//   * 下游依赖方：`LoadResumeOverviewUseCase` 与 `FilterSkillsByCategoryUseCase`；
//   * 界面订阅方：`PortfolioShellPage` 与 `ProjectDetailRouteOverlay` 通过 `BlocListener`、`BlocBuilder` 读取状态。
// - 【数据流向】
//   1. 首屏加载：`load()` ──▶ 发出 `ResumeState.loading()` ──▶ 调用 `LoadResumeOverviewUseCase()`
//      ──▶ 调用 `FilterSkillsByCategoryUseCase(allSkills: overview.bundle.skills)`
//      ──▶ 发出包含有序简历、分类标签和筛选结果的 `ResumeState.loaded(...)`；
//   2. 切换分类：`selectCategory(category)` ──▶ 仅当当前处于 `ResumeLoaded` 时调用 `FilterSkillsByCategoryUseCase`
//      ──▶ 用 `copyWith` 发出新的 `selectedCategory` 与 `filteredSkills`。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/features/resume/bloc/resume_bloc.dart` 相比，两者复用一模一样的两个领域用例
//   和几乎对称的不可变状态类，但 Cubit 路线无需定义 `ResumeEvent` 密封类，也无需在构造器里注册
//   `on<Event>` 处理器，页面直接调用 `load()` 和 `selectCategory(...)` 即可。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

import '../../../domain/usecases/filter_skills_by_category_use_case.dart';
import '../../../domain/usecases/load_resume_overview_use_case.dart';

// 【规则级别】[框架强制] 严禁手动编辑下面这行引入的自动生成文件；增删状态字段后需运行 `dart run build_runner build`。
part 'resume_cubit.freezed.dart';

// 【分区】简历模块不可变状态定义

/// 简历加载生命周期与技能筛选状态的不可变联合类型。
///
/// 【作用与原理】配合 Dart 3 的 `sealed class`，界面层在使用 `switch (resumeState)` 匹配分支时，
/// 编译器会强制检查是否覆盖了初始、加载中、已加载、失败全部四种状态，不会遗漏分支。
// 【注解】@freezed（来自 `package:freezed_annotation`）：在编译期生成不可变状态子类、按值相等比较
//   `==`/`hashCode` 以及空安全的 `copyWith(...)` 方法。
@freezed
sealed class ResumeState with _$ResumeState {
  /// 状态管理器刚刚创建、尚未调用 `load()` 时的初始状态。
  const factory ResumeState.initial() = ResumeInitial;

  /// 正在等待 `LoadResumeOverviewUseCase` 并发拉取并整理简历数据时的加载状态。
  const factory ResumeState.loading() = ResumeLoading;

  /// 首屏简历数据加载完成后的稳定状态，同时保存全量简历、统计报表、当前筛选后的技能列表和分类标签。
  const factory ResumeState.loaded({
    required ResumeBundleDto bundle,
    required ResumeAnalyticsDto analytics,
    // 【注解】@Default(<SkillDto>[])（来自 `package:freezed_annotation`）：保存由 `FilterSkillsByCategoryUseCase`
    //   计算出的当前可见技能有序列表，未显式传入时默认为空列表。
    @Default(<SkillDto>[]) List<SkillDto> filteredSkills,
    // 【注解】@Default(<String>['全部'])（来自 `package:freezed_annotation`）：保存由 `LoadResumeOverviewUseCase`
    //   提取的去重技能分类标签列表，默认至少包含 `'全部'` 这一项。
    @Default(<String>['全部']) List<String> skillCategories,
    String? selectedCategory,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记本份数据是否来自本地离线演示快照，
    //   只有后端连不上、由仓储自动切换本地数据时才会置为 `true`。
    @Default(false) bool usingDemoFallback,
    String? notice,
  }) = ResumeLoaded;

  /// 预留的显式错误状态分支，供未来必须强依赖远程接口的页面展示错误提示时使用。
  const factory ResumeState.failure(String message) = ResumeFailure;
}

// 【分区】简历模块方法驱动状态管理器实现

/// 简历与技能统计的方法驱动状态管理器，对外暴露 `load()` 和 `selectCategory(...)` 两个业务方法。
// 【注解】@injectable（来自 `package:injectable`）：注册为每次从容器获取都新建独立实例的工厂对象，
//   生命周期交给根部的 `MultiBlocProvider` 管理，页面卸载时自动调用 `close()` 释放状态流。
@injectable
class ResumeCubit extends Cubit<ResumeState> {
  /// 通过构造器注入首屏加载用例与技能筛选用例，初始状态设为 `ResumeState.initial()`。
  ResumeCubit(
    this._loadResumeOverviewUseCase,
    this._filterSkillsByCategoryUseCase,
  ) : super(const ResumeState.initial());

  /// 负责拉取首屏简历并完成技能排序、履历排序与分类提取的业务用例。
  final LoadResumeOverviewUseCase _loadResumeOverviewUseCase;

  /// 负责按选中分类过滤并排序技能列表的纯内存业务用例。
  final FilterSkillsByCategoryUseCase _filterSkillsByCategoryUseCase;

  /// 加载首屏简历总览数据，并在加载完毕后计算出默认的全部有序技能列表。
  ///
  /// 【作用与原理】即使后端未启动，`ResumeRepository` 也会返回本地演示数据并把 `isDemoMode` 标为 `true`，
  /// 因此这里始终可以稳定进入 `ResumeState.loaded`，避免首屏出现空白或报错页。
  Future<void> load() async {
    emit(const ResumeState.loading());
    final overview = await _loadResumeOverviewUseCase();
    final filteredSkills = _filterSkillsByCategoryUseCase(
      allSkills: overview.bundle.skills,
    );
    emit(
      ResumeState.loaded(
        bundle: overview.bundle,
        analytics: overview.analytics,
        filteredSkills: filteredSkills,
        skillCategories: overview.skillCategories,
        usingDemoFallback: overview.isDemoMode,
        notice: overview.notice,
      ),
    );
  }

  /// 更新「02 技术栈与架构」选中的技能分类，并重新计算对应的 `filteredSkills`。
  ///
  /// 【避坑提醒】传入 `null`、空字符串或 `'全部'` 都会被整理成 `selectedCategory = null` 并展示全部技能，
  /// 这样 `SkillsSectionView` 顶部的「全部」标签能正确高亮，不会出现状态值与高亮状态不一致的问题。
  void selectCategory(String? category) {
    final current = state;
    if (current is! ResumeLoaded) return;

    final trimmed = category?.trim();
    final normalizedCategory =
        (trimmed == null || trimmed.isEmpty || trimmed == '全部')
        ? null
        : trimmed;
    final filteredSkills = _filterSkillsByCategoryUseCase(
      allSkills: current.bundle.skills,
      selectedCategory: normalizedCategory,
    );
    emit(
      current.copyWith(
        selectedCategory: normalizedCategory,
        filteredSkills: filteredSkills,
      ),
    );
  }
}
