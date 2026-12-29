// =============================================================================
// 【文件定位】首屏简历总览加载用例（fl_app_client_bloc/lib/domain/usecases/load_resume_overview_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（`domain/usecases/`），位于 `ResumeBloc` 与 `ResumeRepository` 之间，纯 Dart 实现。
// - 【作用与原理】
//   拉取首屏简历快照后统一执行三条业务整理规则：
//   1. 将技能列表按熟练度降序排序，熟练度相同时按技能名称不区分大小写升序排列；
//   2. 将个人履历列表按 `displayOrder` 升序排序，保证时间线展示顺序稳定；
//   3. 按排好序的技能首次出现顺序收集非空去重分类名，并在首位固定加入 `'全部'` 供筛选区展示。
// - 【依赖来源与调用链路】
//   * 构造器依赖：`ResumeRepository`（定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`），
//     由 `fl_app_client_bloc/lib/di/injection.dart` 的 `DataDependencyModule.resumeRepository` 注册为 `@lazySingleton`，
//     再由 `fl_app_client_bloc/lib/di/injection.config.dart` 自动注入本类；
//   * 上游调用方：`fl_app_client_bloc/lib/features/resume/bloc/resume_bloc.dart` 中的 `ResumeBloc._onStarted`；
//   * 单测覆盖：`fl_app_client_bloc/test/usecases_test.dart` 与 `fl_app_client_bloc/test/bloc_suite_test.dart`。
// - 【数据流向】
//   `ResumeBloc` 收到 `ResumeEvent.started()` ──▶ 调用 `LoadResumeOverviewUseCase()`
//   ──▶ `ResumeRepository.loadResumeSnapshot()` 拉取原始快照
//   ──▶ 复制排序 `skills` / `experiences` 并提取 `skillCategories` ──▶ 输出 `ResumeOverviewResult` 生成 `ResumeState.loaded`。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `ResumeRepository`、`ResumeBundleDto`、`ResumeAnalyticsDto`、`SkillDto` 与 `ExperienceDto`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Freezed 注解库以使用其转发的 `@immutable` 注解。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入编译期依赖注入注解库，使用 `@injectable` 将本用例注册进 `get_it`。
import 'package:injectable/injectable.dart';

// 【分区】用例返回结果不可变数据类

/// 首屏简历总览加载用例的返回结果，包含排好序的简历包、统计报表、技能分类选项与离线模式提示。
// 【注解】@immutable（由 `package:freezed_annotation` 转发自 `package:meta`）：要求静态分析器检查全部字段为只读 `final`；
// Dart 中无替代注解，配合 `final class` 防止结果快照在用例层与状态层之间被误改。
@immutable
final class ResumeOverviewResult {
  /// 创建一个不可变的首屏简历总览结果对象。
  const ResumeOverviewResult({
    // 已按熟练度与 `displayOrder` 排好序且列表不可修改的简历主数据包。
    required this.bundle,
    // 简历全局与分类聚合统计报表，来自 `ResumeLoadResult.analytics`。
    required this.analytics,
    // 以 `'全部'` 开头、按首次出现顺序去重后的不可修改分类名列表。
    required this.skillCategories,
    // 为 `true` 表示当前展示本地离线演示数据，为 `false` 表示来自真实后端模块化单体。
    required this.isDemoMode,
    // 进入离线演示模式时附带的一次性中文提示文案，连上真实后端时为 `null`。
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

  // 【注解】@override（Dart 内置常量注解）：覆写 `Object.==`，逐字段和逐元素比较两个结果对象是否按值相等；无等效替代注解。
  @override
  bool operator ==(
    // 待比较的另一个对象，由运行期或单元测试 `expect` 传入。
    Object other,
  ) {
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

  // 【注解】@override（Dart 内置常量注解）：与 `==` 配套覆写 `Object.hashCode`；无等效替代注解。
  @override
  int get hashCode => Object.hash(
    bundle,
    analytics,
    Object.hashAll(skillCategories),
    isDemoMode,
    notice,
  );

  // 【注解】@override（Dart 内置常量注解）：覆写 `Object.toString`，方便打印日志和查看测试断言差异；无等效替代注解。
  @override
  String toString() =>
      'ResumeOverviewResult(bundle: $bundle, analytics: $analytics, '
      'skillCategories: $skillCategories, isDemoMode: $isDemoMode, '
      'notice: $notice)';
}

// 【分区】首屏简历总览加载用例实现类

/// 加载并整理首屏简历总览数据的纯 Dart 业务用例。
///
/// 【规则级别】《工程规范》 用例类只依赖仓储与领域模型，不依赖 Flutter 界面库和 `flutter_bloc`，确保业务规则独立可测。
// 【注解】@injectable（来自 `package:injectable`）：
// - 实际效果：指示 `injectable_generator` 在 `lib/di/injection.config.dart` 中生成 `gh.factory<LoadResumeOverviewUseCase>(...)`，
//   自动从 `getIt` 取出 `ResumeRepository` 构造本类并注入 `ResumeBloc`；
// - 等效写法：与 `@Injectable()` 完全等效（`@injectable` 是其常量简写）；若无状态用例想共享实例也可换 `@lazySingleton`，
//   本工程统一对用例层使用 `@injectable` 保持轻量无共享状态约束；
// - 选用理由：零手工接线样板，修改构造参数后执行 `build_runner` 即可同步更新依赖图。
@injectable
class LoadResumeOverviewUseCase {
  /// 创建首屏简历总览加载用例实例，由 `get_it` 容器或单元测试传入 `ResumeRepository`。
  const LoadResumeOverviewUseCase(
    // 简历与统计报表数据仓储实例，生产环境来自 `DataDependencyModule.resumeRepository`，测试环境来自 Mock。
    this._resumeRepository,
  );

  /// 简历与统计报表数据仓储，负责实际发起远程请求并在后端未连接时切换到本地演示数据。
  final ResumeRepository _resumeRepository;

  /// 执行首屏简历加载并完成技能排序、履历排序和分类提取。
  ///
  /// 【避坑提醒】仓储返回的列表可能是编译期常量或不可修改列表，排序前必须先用 `List.of(...)`
  /// 复制出可变副本再调用 `.sort()`，否则运行期会抛出 `UnsupportedError`。
  Future<ResumeOverviewResult> call() async {
    final snapshot = await _resumeRepository.loadResumeSnapshot();

    // 复制技能列表并按熟练度从高到低排序；熟练度相同时按名称忽略大小写升序排列。
    final sortedSkills = List<SkillDto>.of(snapshot.bundle.skills)
      ..sort((
        // 参与比较的前一项技能。
        a,
        // 参与比较的后一项技能。
        b,
      ) {
        final byProficiency = b.proficiency.compareTo(a.proficiency);
        if (byProficiency != 0) return byProficiency;
        return a.name.toLowerCase().compareTo(b.name.toLowerCase());
      });

    // 复制履历列表并按 `displayOrder` 从小到大排序，保证时间线顺序稳定。
    final sortedExperiences =
        List<ExperienceDto>.of(snapshot.bundle.experiences)..sort(
          (
            // 参与比较的前一条履历。
            a,
            // 参与比较的后一条履历。
            b,
          ) => a.displayOrder.compareTo(b.displayOrder),
        );

    // 按排序后技能首次出现顺序收集去除首尾空白后的非空分类名，并在首位固定加入 `'全部'`。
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
