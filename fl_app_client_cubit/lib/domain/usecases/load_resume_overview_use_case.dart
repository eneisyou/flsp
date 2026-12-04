// =============================================================================
// 【文件定位】首屏简历总览加载用例（fl_app_client_cubit/lib/domain/usecases/load_resume_overview_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），介于状态层 `ResumeCubit` 与数据层 `ResumeRepository` 之间。
// - 【作用与原理】
//   负责把仓储返回的原始简历数据包加工成页面可以直接使用的有序结果：
//   1. 调用 `ResumeRepository.loadResumeSnapshot()` 并发获取简历主包和技能统计报表（后端离线时由仓储返回本地演示数据）；
//   2. 按熟练度从高到低、名称字母从 A 到 Z 对技能列表重新排序，确保高熟练度核心技能排在前面；
//   3. 按 `displayOrder` 从小到大排列履历时间线，保证成长经历按预设顺序展示；
//   4. 从排序后的技能中按首次出现顺序提取去重分类列表，并在最前面固定加上 `'全部'` 选项。
// - 【依赖来源】
//   * 构造器参数 `_resumeRepository`（类型 `ResumeRepository` 定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`）：
//     - 具体实例由 `lib/di/injection.dart` 中的 `DataDependencyModule.resumeRepository(FlspApiClient)` 创建并注册为 `@lazySingleton`；
//     - 运行 `dart run build_runner build` 后，`lib/di/injection.config.dart` 会把容器里的 `ResumeRepository` 单例自动注入本类。
// - 【调用链路】
//   * 上游调用方：`lib/features/resume/cubit/resume_cubit.dart` 中的 `ResumeCubit.load()`；
//   * 下游依赖方：`da_pkg_common` 中的 `ResumeRepository.loadResumeSnapshot()`；
//   * 返回结果：不可变的 `ResumeOverviewResult`，交由 `ResumeCubit` 组装为 `ResumeState.loaded(...)` 驱动界面渲染。
// - 【数据流向】
//   `ResumeCubit.load()` ──▶ `LoadResumeOverviewUseCase.call()`
//   ──▶ `ResumeRepository.loadResumeSnapshot()`（返回 `ResumeLoadResult`）
//   ──▶ 复制并排序 `skills` 与 `experiences`，提取以 `'全部'` 开头的 `skillCategories`
//   ──▶ 返回 `ResumeOverviewResult` ──▶ `ResumeCubit` 发出 `ResumeState.loaded`。
// - 【对比学习】
//   本文件与 `fl_app_client_bloc/lib/domain/usecases/load_resume_overview_use_case.dart` 保持完全一致的业务规则；
//   无论是事件驱动的 Bloc 还是方法驱动的 Cubit，都可以直接复用这套不依赖 UI 框架的纯业务用例。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 【分区】首屏简历总览用例返回值

/// 首屏简历总览加载用例的不可变返回结果，打包排序后的简历主包、统计报表、分类标签与离线状态。
// 【注解】@immutable（由 `package:freezed_annotation` 导出的只读检查注解）：
//   让静态分析器强制校验本类全部字段均为只读 `final`，防止状态层或测试代码在拿到结果后误修改内部字段。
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

  /// 已经完成技能排序和履历排序的简历主数据包。
  final ResumeBundleDto bundle;

  /// 与本次简历快照配套的技能分类与作品集统计报表。
  final ResumeAnalyticsDto analytics;

  /// 以 `'全部'` 开头、随后按出现顺序去重排列的技能分类标签列表。
  final List<String> skillCategories;

  /// 为 `true` 表示后端当前不可达、数据来自本地演示快照；为 `false` 表示来自真实后端接口。
  final bool isDemoMode;

  /// 当进入本地离线演示模式时附带的中文提示语；连接真实后端时为 `null`。
  final String? notice;

  // 【注解】@override（Dart 内置注解）：覆写 `Object.==`，逐字段和逐元素比较两个总览结果是否内容相等。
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

  // 【注解】@override（Dart 内置注解）：与 `==` 配套覆写 `Object.hashCode`，把列表元素一并算进哈希值。
  @override
  int get hashCode => Object.hash(
    bundle,
    analytics,
    Object.hashAll(skillCategories),
    isDemoMode,
    notice,
  );

  // 【注解】@override（Dart 内置注解）：覆写 `Object.toString`，方便在测试失败或调试日志里查看关键摘要。
  @override
  String toString() =>
      'ResumeOverviewResult(skills: ${bundle.skills.length}, '
      'experiences: ${bundle.experiences.length}, '
      'skillCategories: $skillCategories, isDemoMode: $isDemoMode, '
      'notice: $notice)';
}

// 【分区】首屏简历总览加载用例实现

/// 加载首屏简历数据并执行技能排序、履历排序与分类提取的业务用例。
///
/// 【作用与原理】把“排序规则”和“提取 `'全部'` 分类标签”从 Cubit 抽离到独立用例后，
/// `ResumeCubit` 只负责管理加载中/已加载的状态切换，业务规则本身可以直接在纯 Dart 单元测试里独立验证。
// 【注解】@injectable（来自 `package:injectable`）：标记本类由代码生成器自动注册进 `get_it` 容器，
//   并在创建时自动从容器取出已注册的 `ResumeRepository` 单例传入构造器。
@injectable
class LoadResumeOverviewUseCase {
  /// 通过构造器注入简历数据仓储；不在内部自行创建仓储实例，方便依赖容器组装和单元测试替换模拟仓储。
  const LoadResumeOverviewUseCase(this._resumeRepository);

  /// 简历与统计报表数据仓储，由 `get_it` 容器自动注入。
  final ResumeRepository _resumeRepository;

  /// 执行首屏简历加载并输出排好序的简历主包、统计报表与去重分类列表。
  ///
  /// 【避坑提醒】仓储返回的 `skills` 和 `experiences` 很可能是不可修改的 `const` 列表，
  /// 因此排序前必须先用 `List.of(...)` 拷贝出新的可写列表，再调用 `sort(...)`，最后用 `unmodifiable` 封口返回。
  Future<ResumeOverviewResult> call() async {
    final snapshot = await _resumeRepository.loadResumeSnapshot();

    // 拷贝一份新的技能列表再排序：先按熟练度降序，同分时再按技能名称忽略大小写升序排列。
    final sortedSkills = List<SkillDto>.of(snapshot.bundle.skills)
      ..sort((a, b) {
        final proficiencyCompare = b.proficiency.compareTo(a.proficiency);
        if (proficiencyCompare != 0) return proficiencyCompare;
        return a.name.toLowerCase().compareTo(b.name.toLowerCase());
      });

    // 拷贝一份新的履历列表，按 `displayOrder` 从小到大排好时间线展示顺序。
    final sortedExperiences = List<ExperienceDto>.of(
      snapshot.bundle.experiences,
    )..sort((a, b) => a.displayOrder.compareTo(b.displayOrder));

    // 按排序后技能中出现的先后顺序收集不重复的分类名，并在最前面放上 `'全部'`。
    final categorySet = <String>{'全部'};
    for (final skill in sortedSkills) {
      final category = skill.category.trim();
      if (category.isNotEmpty) {
        categorySet.add(category);
      }
    }

    return ResumeOverviewResult(
      bundle: snapshot.bundle.copyWith(
        skills: List<SkillDto>.unmodifiable(sortedSkills),
        experiences: List<ExperienceDto>.unmodifiable(sortedExperiences),
      ),
      analytics: snapshot.analytics,
      skillCategories: List<String>.unmodifiable(categorySet),
      isDemoMode: snapshot.isDemoMode,
      notice: snapshot.notice,
    );
  }
}
