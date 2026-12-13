// =============================================================================
// 【文件定位】首屏简历总览加载业务用例（fl_app_client_riverpod/lib/domain/usecases/load_resume_overview_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），保持纯 Dart 实现，不依赖 Flutter 界面库。
// - 【作用与原理】
//   数据仓储 `ResumeRepository` 只负责把原始简历包和统计报表从后端或本地演示数据拉回来，不负责前端展示规则。
//   本用例在拿到仓储结果后，统一完成三件纯业务加工：
//   1. 把技能列表按熟练度从高到低排序，熟练度相同时按技能名称忽略大小写升序排列；
//   2. 把成长履历列表按 `displayOrder` 从小到大排序，保证时间线先后顺序稳定；
//   3. 从排好序的技能列表里提取去重后的分类标签，并在最前面加上 `'全部'`，供界面筛选区直接展示。
// - 【依赖来源】
//   * 构造器参数 `_resumeRepository`（类型 `ResumeRepository` 定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`）：
//     在 `fl_app_client_riverpod/lib/providers/data_providers.dart` 中，由 `@Riverpod(keepAlive: true)` 函数
//     `loadResumeOverviewUseCase(Ref ref)` 通过 `ref.watch(resumeRepositoryProvider)` 取出常驻缓存的
//     `ResumeRepository` 单例并传入本类构造器，最终暴露为 `loadResumeOverviewUseCaseProvider`。
// - 【调用链路】
//   * 上游调用方：`lib/features/resume/provider/resume_providers.dart` 中的 `ResumeSnapshotNotifier.build()`
//     与 `ResumeSnapshotNotifier.refresh()`，通过 `ref.watch/read(loadResumeOverviewUseCaseProvider)()` 调用；
//   * 下游依赖方：`ResumeRepository.loadResumeSnapshot()`；
//   * 结果去向：返回的 `ResumeOverviewResult` 由 `AsyncNotifier` 自动包进 `AsyncValue<ResumeOverviewResult>`，
//     最终提供给 `PortfolioShellPage`、`filteredSkillsProvider` 和 `projectBySlugProvider`。
// - 【数据流向】
//   `ResumeSnapshotNotifier` 调用本用例 `call()`
//   ──▶ 向 `ResumeRepository.loadResumeSnapshot()` 并发拉取主简历包与统计报表
//   ──▶ 复制并排序 `skills` 与 `experiences`，提取以 `'全部'` 开头的去重 `skillCategories`
//   ──▶ 组装不可变的 `ResumeOverviewResult` 返回给状态层与页面层。
// - 【对比学习】
//   与 `fl_app_client_bloc`、`fl_app_client_cubit` 中的同名用例拥有 100% 相同的排序与分类业务规则，
//   唯一区别在于本应用不贴 `@injectable` 注解，而是由 `data_providers.dart` 中的 Riverpod 函数直接创建与缓存。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:freezed_annotation/freezed_annotation.dart' show immutable;

// 【分区】首屏简历总览不可变结果对象

/// 首屏简历总览加工结果，包含排好序的简历主包、统计报表、去重技能分类清单及演示模式信息。
// 【注解】@immutable（由 `package:freezed_annotation` 转发自 `package:meta`）：要求静态分析器校验
//   全部字段均为只读 `final`，保证结果快照在状态层和页面层传递过程中不会被误改。
@immutable
final class ResumeOverviewResult {
  /// 创建一个不可变的首屏简历总览结果快照。
  const ResumeOverviewResult({
    required this.bundle,
    required this.analytics,
    required this.skillCategories,
    required this.isDemoMode,
    this.notice,
  });

  /// 已经按展示规则排好序的简历主包（其中的技能和履历列表均已排序并转为不可修改列表）。
  final ResumeBundleDto bundle;

  /// 简历统计报表，用于技能专栏顶部展示总数和各分类平均、最高熟练度。
  final ResumeAnalyticsDto analytics;

  /// 去重后的技能分类名称列表，首项固定为 `'全部'`，其余分类按排好序的技能首次出现顺序排列。
  final List<String> skillCategories;

  /// 为 `true` 表示当前展示的是本地离线演示数据；为 `false` 表示来自真实后端模块化单体。
  final bool isDemoMode;

  /// 切入离线演示模式时附带的一次性提示文案，连上真实后端时为 `null`。
  final String? notice;

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.==`，逐项比对全部字段与分类列表元素，
  //   让 `AsyncNotifier` 状态比较和单元测试都能按值判断相等。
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
    // 逐项对比分类列表内容，避免 Dart 默认的 `List ==` 只比较内存引用地址。
    for (var i = 0; i < skillCategories.length; i++) {
      if (skillCategories[i] != other.skillCategories[i]) return false;
    }
    return true;
  }

  // 【注解】@override（Dart 内置注解）：与 `==` 配套覆写基类 `Object.hashCode`，把全部字段和分类列表混合算进哈希值。
  @override
  int get hashCode => Object.hash(
    bundle,
    analytics,
    Object.hashAll(skillCategories),
    isDemoMode,
    notice,
  );

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.toString`，方便在日志与单元测试断言失败时一眼看清关键内容。
  @override
  String toString() =>
      'ResumeOverviewResult(profile: ${bundle.profile.fullName}, '
      'skills: ${bundle.skills.length}, experiences: ${bundle.experiences.length}, '
      'skillCategories: $skillCategories, isDemoMode: $isDemoMode, notice: $notice)';
}

// 【分区】首屏简历总览加载用例实现

/// 加载并整理首屏简历总览数据的纯 Dart 业务用例。
///
/// 【作用与原理】把“拉取原始数据”与“按熟练度/显示顺序排序、提取技能分类清单”分开后，
/// 即使不启动浏览器或 Riverpod 界面树，也可以在纯 Dart 测试里独立验证每一条排序与去重规则。
class LoadResumeOverviewUseCase {
  /// 通过构造器接收 `ResumeRepository`；不自己创建仓储实例，方便 Riverpod 依赖图和单元测试按需替换。
  const LoadResumeOverviewUseCase(this._resumeRepository);

  /// 简历与统计报表数据仓储，负责实际发起远程请求并在断网时切换本地演示数据。
  final ResumeRepository _resumeRepository;

  /// 执行首屏简历加载并输出排好序、带分类清单的 `ResumeOverviewResult`。
  ///
  /// 【避坑提醒】排序前必须先用 `List.of(...)` 拷贝原列表，绝不能直接对仓储返回的不可修改列表调用 `.sort()`，
  /// 否则在运行期会立刻抛出 `UnsupportedError: Cannot modify an unmodifiable list`。
  Future<ResumeOverviewResult> call() async {
    final loadResult = await _resumeRepository.loadResumeSnapshot();

    // 复制一份技能列表再按熟练度降序排序；熟练度相同时按英文/中文名称忽略大小写升序排列，保证顺序稳定。
    final sortedSkills = List<SkillDto>.of(loadResult.bundle.skills)
      ..sort((a, b) {
        final proficiencyDiff = b.proficiency.compareTo(a.proficiency);
        if (proficiencyDiff != 0) return proficiencyDiff;
        return a.name.toLowerCase().compareTo(b.name.toLowerCase());
      });

    // 复制一份履历列表并按 `displayOrder` 从小到大排序，确保时间线顺序不依赖接口原始顺序。
    final sortedExperiences = List<ExperienceDto>.of(
      loadResult.bundle.experiences,
    )..sort((a, b) => a.displayOrder.compareTo(b.displayOrder));

    // 以 `'全部'` 作为第一个选项，再按排好序的技能出现顺序收集不重复的分类名。
    final seenCategories = <String>{};
    final skillCategories = <String>['全部'];
    for (final skill in sortedSkills) {
      if (seenCategories.add(skill.category)) {
        skillCategories.add(skill.category);
      }
    }

    return ResumeOverviewResult(
      bundle: loadResult.bundle.copyWith(
        skills: List<SkillDto>.unmodifiable(sortedSkills),
        experiences: List<ExperienceDto>.unmodifiable(sortedExperiences),
      ),
      analytics: loadResult.analytics,
      skillCategories: List<String>.unmodifiable(skillCategories),
      isDemoMode: loadResult.isDemoMode,
      notice: loadResult.notice,
    );
  }
}
