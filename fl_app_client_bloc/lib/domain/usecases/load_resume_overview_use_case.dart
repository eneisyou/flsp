// =============================================================================
// 【文件定位】首屏简历总览加载用例（fl_app_client_bloc/lib/domain/usecases/load_resume_overview_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），位于状态机 `ResumeBloc` 与
//   数据仓储 `ResumeRepository` 之间。
// - 【作用与原理】
//   拉取首屏简历数据后，并不是原样扔给界面，而是需要统一执行三条业务整理规则：
//   1. 把技能列表按熟练度从高到低排列，熟练度相同时再按技能名称不区分大小写升序排列；
//   2. 把个人履历节点按 `displayOrder` 从小到大排序，保证时间线展示顺序稳定；
//   3. 按技能出现顺序提取去重后的技能分类列表，并在最前面固定放一个 `'全部'` 选项，供筛选区直接使用。
//   把这些规则放进独立用例类后，`ResumeBloc` 只管处理事件和切换状态，规则本身也能在纯单元测试里单独验证。
// - 【依赖来源】
//   * 构造器参数 `_resumeRepository`（类型 `ResumeRepository` 定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`）：
//     - 在正式运行应用时，由 `lib/di/injection.dart` 中的 `DataDependencyModule.resumeRepository(FlspApiClient apiClient)`
//       创建并注册为 `get_it` 懒加载单例；
//     - 因为本类标注了 `@injectable`，运行 `dart run build_runner build` 后，`lib/di/injection.config.dart`
//       会自动从 `get_it` 取出 `ResumeRepository` 并传入本类构造器；
//     - 在组件或单元测试中，可以直接手动传入模拟的 `ResumeRepository`。
// - 【调用链路】
//   * 上游调用方：`lib/features/resume/bloc/resume_bloc.dart` 中的 `ResumeBloc._onStarted`；
//   * 下游依赖方：`da_pkg_common` 中的 `ResumeRepository.loadResumeSnapshot()`。
// - 【数据流向】
//   `ResumeBloc` 收到 `ResumeEvent.started()`
//   ──▶ 调用 `LoadResumeOverviewUseCase()`
//   ──▶ 向 `ResumeRepository.loadResumeSnapshot()` 拉取原始快照（在线接口或本地演示数据）
//   ──▶ 复制并排序技能列表与履历列表，提取带 `'全部'` 的去重分类列表
//   ──▶ 返回不可变的 `ResumeOverviewResult` 给 `ResumeBloc` 生成 `ResumeState.loaded`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 【分区】用例返回结果不可变数据类

/// 首屏简历总览加载用例的返回结果，包含排好序的简历包、统计报表、技能分类选项与离线模式提示。
// 【注解】@immutable（来自 `package:freezed_annotation` 导出的 `meta` 注解）：要求静态分析器
//   检查本类全部字段均为只读 `final`，防止结果对象在用例层与状态层之间传递时被意外修改。
@immutable
final class ResumeOverviewResult {
  /// 创建一个不可变的首屏简历总览结果对象。
  const ResumeOverviewResult({
    required this.bundle,
    required this.analytics,
    required this.skillCategories,
    required this.isDemoMode,
    this.notice,
  });

  /// 已经按业务规则排好序的简历主数据包（技能按熟练度降序，履历按展示序号升序）。
  final ResumeBundleDto bundle;

  /// 简历统计报表，包含技能总数、项目总数、精选项目数和各分类聚合指标。
  final ResumeAnalyticsDto analytics;

  /// 以 `'全部'` 开头的去重技能分类名称列表，直接对应技术栈区域的筛选标签。
  final List<String> skillCategories;

  /// 为 `true` 表示当前数据来自本地离线演示数据集，为 `false` 表示来自真实后端接口。
  final bool isDemoMode;

  /// 进入离线演示模式时附带的说明文案，连上真实后端时为 `null`。
  final String? notice;

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.==`，逐字段和逐元素比较两个结果对象是否一致。
  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    if (other is! ResumeOverviewResult || runtimeType != other.runtimeType) {
      return false;
    }
    if (bundle != other.bundle ||
        analytics != other.analytics ||
        isDemoMode != other.isDemoMode ||
        notice != other.notice ||
        skillCategories.length != other.skillCategories.length) {
      return false;
    }
    for (var i = 0; i < skillCategories.length; i++) {
      if (skillCategories[i] != other.skillCategories[i]) return false;
    }
    return true;
  }

  // 【注解】@override（Dart 内置注解）：与 `==` 配套覆写基类 `Object.hashCode`，混合全部字段算出一致哈希值。
  @override
  int get hashCode => Object.hash(
    bundle,
    analytics,
    Object.hashAll(skillCategories),
    isDemoMode,
    notice,
  );

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.toString`，方便打印日志和查看测试断言差异。
  @override
  String toString() =>
      'ResumeOverviewResult(bundle: $bundle, analytics: $analytics, '
      'skillCategories: $skillCategories, isDemoMode: $isDemoMode, '
      'notice: $notice)';
}

// 【分区】首屏简历总览加载用例实现类

/// 加载并整理首屏简历总览数据的业务用例。
///
/// 【规则级别】[工程规范] 用例类只依赖仓储接口与领域数据模型，不依赖 Flutter 界面库和状态管理库，
/// 这样可以保持业务逻辑独立、清晰且易于复用。
// 【注解】@injectable（来自 `package:injectable`）：告诉 `injectable_generator` 在
//   `lib/di/injection.config.dart` 中自动注册本类的工厂方法，并在创建 `ResumeBloc` 时自动注入。
@injectable
class LoadResumeOverviewUseCase {
  /// 创建首屏简历总览加载用例实例，由依赖注入容器或测试代码传入 `ResumeRepository`。
  const LoadResumeOverviewUseCase(this._resumeRepository);

  /// 简历与统计报表数据仓储，负责实际发起远程请求并在后端未连接时切换到本地演示数据。
  final ResumeRepository _resumeRepository;

  /// 执行首屏简历加载并完成技能排序、履历排序和分类提取。
  ///
  /// 【避坑提醒】仓储返回的列表很可能是编译期常量或不可修改列表，排序前必须先用 `List.of(...)`
  /// 复制出新列表再调用 `sort`，绝不能直接对原始列表就地排序，否则运行时会抛出不可修改异常。
  Future<ResumeOverviewResult> call() async {
    final snapshot = await _resumeRepository.loadResumeSnapshot();

    // 先复制技能列表，再按熟练度从高到低排序；熟练度相同时按名称小写字母顺序稳定排布。
    final sortedSkills = List<SkillDto>.of(snapshot.bundle.skills)
      ..sort((a, b) {
        final byProficiency = b.proficiency.compareTo(a.proficiency);
        if (byProficiency != 0) return byProficiency;
        return a.name.toLowerCase().compareTo(b.name.toLowerCase());
      });

    // 复制履历列表并按 `displayOrder` 从小到大排序，保证时间线始终按设定顺序展示。
    final sortedExperiences = List<ExperienceDto>.of(
      snapshot.bundle.experiences,
    )..sort((a, b) => a.displayOrder.compareTo(b.displayOrder));

    // 按排序后技能的首次出现顺序收集非空分类名，并在首位固定加入 `'全部'`。
    final seenCategories = <String>{};
    final categories = <String>['全部'];
    for (final skill in sortedSkills) {
      final category = skill.category.trim();
      if (category.isNotEmpty && seenCategories.add(category)) {
        categories.add(category);
      }
    }

    return ResumeOverviewResult(
      bundle: snapshot.bundle.copyWith(
        skills: List<SkillDto>.unmodifiable(sortedSkills),
        experiences: List<ExperienceDto>.unmodifiable(sortedExperiences),
      ),
      analytics: snapshot.analytics,
      skillCategories: List<String>.unmodifiable(categories),
      isDemoMode: snapshot.isDemoMode,
      notice: snapshot.notice,
    );
  }
}
