// =============================================================================
// 【文件定位】首屏简历总览加载业务用例（fl_app_client_riverpod/lib/domain/usecases/load_resume_overview_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（`domain/usecases/`），纯 Dart 实现，零 Flutter UI 依赖。
// - 【作用与原理】
//   数据仓储 `ResumeRepository` 只负责把原始简历包和统计报表从后端或本地演示数据拉取回来，不掺杂前端展示排序规则。
//   本用例在收到仓储结果后统一执行三项纯业务加工：
//   1. 将技能列表按熟练度降序排序，熟练度相同时按技能名称忽略大小写升序排列；
//   2. 将成长履历列表按 `displayOrder` 升序排序，保证 Stage 2 时间线顺序稳定；
//   3. 从排好序的技能列表提取去重后的分类名称，并在首位固定插入 `'全部'`，供界面筛选区直接展示。
// - 【依赖来源与调用链路】
//   * 构造器依赖：`ResumeRepository`（定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`），
//     在 `fl_app_client_riverpod/lib/providers/data_providers.dart` 中由 `loadResumeOverviewUseCase(Ref ref)` 注入并缓存；
//   * 上游调用方：`fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart` 中的
//     `ResumeSnapshotNotifier.build()` 与 `refresh()`；
//   * 单测覆盖：`fl_app_client_riverpod/test/usecases_test.dart` 与 `fl_app_client_riverpod/test/riverpod_suite_test.dart`。
// - 【数据流向】
//   `ResumeSnapshotNotifier` 调用 `call()` ──▶ `ResumeRepository.loadResumeSnapshot()` 拉取主包与统计
//   ──▶ 复制排序 `skills` 与 `experiences`，提取以 `'全部'` 开头的去重 `skillCategories`
//   ──▶ 输出不可变 `ResumeOverviewResult` 交由 `AsyncNotifier` 包装为 `AsyncValue<ResumeOverviewResult>`。
// - 【对比学习】
//   与 `fl_app_client_bloc`、`fl_app_client_cubit` 同名用例的业务规则完全一致；
//   区别仅在于本应用不加 `@injectable` 注解，而是由 `data_providers.dart` 的 Riverpod 函数直接组装与缓存。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `ResumeRepository`、`ResumeBundleDto`、`ResumeAnalyticsDto`、`SkillDto` 与 `ExperienceDto`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 仅按需导入 `@immutable` 元数据注解（由 `package:freezed_annotation` 转发自 `package:meta`），保持依赖最小化。
import 'package:freezed_annotation/freezed_annotation.dart' show immutable;

// 【分区】首屏简历总览不可变结果对象

/// 首屏简历总览加工结果，包含排好序的简历主包、统计报表、去重技能分类清单及演示模式信息。
// 【注解】@immutable（由 `package:freezed_annotation` 转发自 `package:meta`）：
// - 实际效果：让 Dart 静态分析器启用 `must_be_immutable` 校验，要求本类全部实例字段均为只读 `final`；
// - 等效写法：Dart 中无替代注解；`const` 构造器配合 `final class` 能在编译期阻止非常量字段，`@immutable` 则显式向分析器与协作者声明不可变值对象契约；
// - 选用理由：结果快照会被 `AsyncValue` 缓存并跨组件树传递，必须确保绝对只读。
@immutable
final class ResumeOverviewResult {
  /// 创建一个不可变的首屏简历总览结果快照。
  const ResumeOverviewResult({
    // 已按熟练度与 `displayOrder` 排好序且列表不可修改的简历主包，由 `LoadResumeOverviewUseCase.call` 构造传入。
    required this.bundle,
    // 后端分组统计报表或本地演示统计报表，来自 `ResumeLoadResult.analytics`。
    required this.analytics,
    // 以 `'全部'` 开头、按排好序技能首次出现顺序去重的不可修改分类名称列表。
    required this.skillCategories,
    // 当前是否处于本地离线演示模式，透传自 `ResumeLoadResult.isDemoMode`。
    required this.isDemoMode,
    // 切入离线演示模式时附带的一次性中文提示文案，连接真实后端时为 `null`，透传自 `ResumeLoadResult.notice`。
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

  // 【注解】@override（Dart 内置常量注解）：覆写基类 `Object.==`，逐项比对全部字段与分类列表元素，
  // 让 `AsyncNotifier` 状态比较和单元测试都能按值判断相等；无等效替代注解。
  @override
  bool operator ==(
    // 待与当前快照比较的另一个对象，由 Dart 运行时或测试 `expect` 传入。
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
    // 逐项对比分类列表内容，避免 Dart 默认的 `List ==` 仅比较内存引用地址。
    for (var i = 0; i < skillCategories.length; i++) {
      if (skillCategories[i] != other.skillCategories[i]) return false;
    }
    return true;
  }

  // 【注解】@override（Dart 内置常量注解）：与 `==` 配套覆写 `Object.hashCode`，用 `Object.hashAll` 把分类列表元素顺序算入哈希；无等效替代注解。
  @override
  int get hashCode => Object.hash(
    bundle,
    analytics,
    Object.hashAll(skillCategories),
    isDemoMode,
    notice,
  );

  // 【注解】@override（Dart 内置常量注解）：覆写 `Object.toString`，便于日志排查与测试断言失败时清晰输出关键字段；无等效替代注解。
  @override
  String toString() =>
      'ResumeOverviewResult(profile: ${bundle.profile.fullName}, '
      'skills: ${bundle.skills.length}, experiences: ${bundle.experiences.length}, '
      'skillCategories: $skillCategories, isDemoMode: $isDemoMode, notice: $notice)';
}

// 【分区】首屏简历总览加载用例实现

/// 加载并整理首屏简历总览数据的纯 Dart 业务用例。
///
/// 【作用与原理】将「拉取原始数据」与「按熟练度/显示顺序排序、提取技能分类清单」解耦后，
/// 无需启动浏览器或 Riverpod 容器，就能在 `test/usecases_test.dart` 中独立验证每条业务规则。
class LoadResumeOverviewUseCase {
  /// 通过构造器接收 `ResumeRepository`；不自行实例化仓储，便于 `data_providers.dart` 与单元测试替换。
  const LoadResumeOverviewUseCase(
    // 简历与统计报表数据仓储实例，来自 `data_providers.dart` 的 `ref.watch(resumeRepositoryProvider)` 或单元测试 Mock。
    this._resumeRepository,
  );

  /// 简历与统计报表数据仓储，负责实际发起远程请求并在断网时回退本地演示数据。
  final ResumeRepository _resumeRepository;

  /// 执行首屏简历加载并输出排好序、带分类清单的 `ResumeOverviewResult`。
  ///
  /// 【避坑提醒】排序前必须先用 `List.of(...)` 拷贝原列表，绝不能直接对仓储返回的不可修改列表调用 `.sort()`，
  /// 否则在运行期会立刻抛出 `UnsupportedError: Cannot modify an unmodifiable list`。
  Future<ResumeOverviewResult> call() async {
    // 并发拉取主简历包与分组统计报表（仓储内部已处理断网演示降级）。
    final loadResult = await _resumeRepository.loadResumeSnapshot();

    // 复制技能列表并按熟练度降序排序；熟练度相同时按名称忽略大小写升序排列，保证跨端展示顺序确定。
    final sortedSkills = List<SkillDto>.of(loadResult.bundle.skills)
      ..sort((
        // 参与比较的前一项技能。
        a,
        // 参与比较的后一项技能。
        b,
      ) {
        final proficiencyDiff = b.proficiency.compareTo(a.proficiency);
        if (proficiencyDiff != 0) return proficiencyDiff;
        return a.name.toLowerCase().compareTo(b.name.toLowerCase());
      });

    // 复制履历列表并按 `displayOrder` 从小到大排序，确保时间线顺序不依赖后端返回顺序。
    final sortedExperiences =
        List<ExperienceDto>.of(loadResult.bundle.experiences)..sort(
          (
            // 参与比较的前一条履历。
            a,
            // 参与比较的后一条履历。
            b,
          ) => a.displayOrder.compareTo(b.displayOrder),
        );

    // 固定以 `'全部'` 作为首项，再按排好序的技能首次出现顺序收集不重复的分类名。
    final seenCategories = <String>{};
    final skillCategories = <String>['全部'];
    for (final skill in sortedSkills) {
      if (seenCategories.add(skill.category)) {
        skillCategories.add(skill.category);
      }
    }

    // 封装为不可修改列表与不可变结果对象返回，防止外层状态或页面误改内部集合。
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
