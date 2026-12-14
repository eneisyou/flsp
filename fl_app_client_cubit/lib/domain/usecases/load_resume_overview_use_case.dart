// =============================================================================
// 【文件定位】首屏简历总览加载用例（fl_app_client_cubit/lib/domain/usecases/load_resume_overview_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（lib/domain/usecases/），位于状态层 `ResumeCubit`
//   与数据层 `ResumeRepository` 之间，承载不依赖 UI 与状态框架的纯业务整理规则。
// - 【作用与原理】
//   负责将仓储返回的原始首屏简历快照加工成界面可直接展示的有序、只读结果 `ResumeOverviewResult`：
//   1. 调用 `ResumeRepository.loadResumeSnapshot()` 并行获取简历主包和技能统计报表（当后端
//      不可达时，由仓储自动返回本地演示数据并标记 `isDemoMode = true`）；
//   2. 对 `skills` 按「熟练度从高到低 -> 名称忽略大小写从 A 到 Z」排序；
//   3. 对 `experiences` 按 `displayOrder` 从小到大排序，保证履历时间线按既定顺序呈现；
//   4. 遍历排好序的技能列表，按首次出现顺序提取去重且非空的分类名称，并在最前面固定放入 `'全部'`。
// - 【依赖来源】
//   * 构造器参数 `_resumeRepository`（类型 `ResumeRepository` 定义于
//     `da_pkg_common/lib/src/repository/resume_repository.dart`）：
//     - 运行期由 `fl_app_client_cubit/lib/di/injection.dart` 中的 `DataDependencyModule.resumeRepository`
//       创建为 `@lazySingleton`，并由 `fl_app_client_cubit/lib/di/injection.config.dart` 自动注入本类；
//     - 单元测试（`fl_app_client_cubit/test/usecases_test.dart`、`test/cubit_suite_test.dart`、
//       `test/widget_test.dart`）直接向构造器传入 `mocktail` 模拟仓储对象。
// - 【调用链路】
//   * 上游调用方：`fl_app_client_cubit/lib/features/resume/cubit/resume_cubit.dart` 中的 `ResumeCubit.load()`；
//   * 下游依赖方：`da_pkg_common/lib/src/repository/resume_repository.dart` 中的 `ResumeRepository.loadResumeSnapshot()`；
//   * 返回产物：`ResumeOverviewResult`，被 `ResumeCubit.load()` 读取并转换为 `ResumeState.loaded(...)`。
// - 【数据流向】
//   `ResumeCubit.load()` ──▶ `LoadResumeOverviewUseCase.call()`
//   ──▶ `ResumeRepository.loadResumeSnapshot()`（返回 `ResumeLoadResult`）
//   ──▶ 复制并排序 `skills` 与 `experiences`，提取以 `'全部'` 开头的 `skillCategories`
//   ──▶ 封口为不可修改列表并返回 `ResumeOverviewResult` ──▶ `ResumeCubit` 发出 `ResumeState.loaded`。
// - 【对比学习】
//   本文件与 `fl_app_client_bloc/lib/domain/usecases/load_resume_overview_use_case.dart` 规则完全一致，
//   体现同一套领域用例可无缝服务于 Bloc 与 Cubit 两种不同的状态管理实现。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），提供 `ResumeRepository`、
// `ResumeBundleDto`、`ResumeAnalyticsDto`、`SkillDto` 与 `ExperienceDto`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 `freezed_annotation` 包，仅使用其重新导出的 `@immutable` 静态不可变校验注解。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入 `injectable` 包，使用 `@injectable` 注解把本用例纳入编译期依赖注入扫描范围。
import 'package:injectable/injectable.dart';

// 【分区】首屏简历总览用例返回值

/// 首屏简历总览加载用例的不可变返回结果，打包排好序的简历主包、统计报表、分类标签与离线状态。
// 【注解】@immutable（来自 `package:meta`，经由 `package:freezed_annotation` 导出）：
//   1. 实际效果：静态分析器强制检查本类及子类所有实例字段都必须是 `final` 只读，若误写可变字段会立刻给出告警；
//   2. 等效写法：直接 `import 'package:meta/meta.dart'` 并标注 `@immutable`（两者指向同一个注解常量）；
//   3. 选择原因：复用当前包已依赖的 `freezed_annotation` 导出即可，无需额外在 `pubspec.yaml` 中单独引入 `meta`。
@immutable
final class ResumeOverviewResult {
  /// 创建一个不可变的首屏简历总览结果快照。
  const ResumeOverviewResult({
    // 已经完成技能排序和履历排序的简历主包，由 `LoadResumeOverviewUseCase.call()` 加工后传入。
    required this.bundle,
    // 与当前简历快照配套的统计报表，直接透传自 `ResumeLoadResult.analytics`。
    required this.analytics,
    // 以 `'全部'` 开头并按首次出现顺序去重后的只读技能分类列表，由 `LoadResumeOverviewUseCase.call()` 计算生成。
    required this.skillCategories,
    // 当前数据是否来自本地离线演示快照，直接透传自 `ResumeLoadResult.isDemoMode`。
    required this.isDemoMode,
    // 进入本地离线演示模式时的中文提示语（在线时为 `null`），直接透传自 `ResumeLoadResult.notice`。
    this.notice,
  });

  /// 已经完成技能排序和履历排序的简历主数据包（字段 `skills` 与 `experiences` 均为不可修改列表）。
  final ResumeBundleDto bundle;

  /// 与本次简历快照配套的技能分类与作品集统计报表。
  final ResumeAnalyticsDto analytics;

  /// 以 `'全部'` 开头、随后按技能中首次出现顺序去重排列的技能分类标签列表。
  final List<String> skillCategories;

  /// 为 `true` 表示后端当前不可达、数据来自本地演示快照；为 `false` 表示来自真实后端接口。
  final bool isDemoMode;

  /// 当进入本地离线演示模式时附带的中文提示语；连接真实后端时为 `null`。
  final String? notice;

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：覆写 `Object.==` 运算符，按各字段值与 `skillCategories` 逐项元素判断是否相等；
  //   2. 等效写法：省略注解语法等效但会触发 `annotate_overrides` 告警；或改用 `@freezed` 自动生成值相等；
  //   3. 选择原因：本类仅做简单结果打包，手写精确 `==` 可免去再生成一个 `.freezed.dart` 文件。
  @override
  bool operator ==(
    // 待与当前 `ResumeOverviewResult` 比较的目标对象，由 Dart 相等表达式 `a == b` 或测试断言传入。
    Object other,
  ) {
    // 若两者指向内存中的同一对象引用，必然相等，直接短路返回 `true`。
    if (identical(this, other)) return true;
    // 类型不匹配或运行期具体类型不同，直接判定不相等。
    if (other is! ResumeOverviewResult || runtimeType != other.runtimeType) {
      return false;
    }
    // 先比较全部标量/DTO 字段及分类列表长度，任意一项不等立刻返回 `false`。
    if (bundle != other.bundle ||
        analytics != other.analytics ||
        isDemoMode != other.isDemoMode ||
        notice != other.notice ||
        skillCategories.length != other.skillCategories.length) {
      return false;
    }
    // 按索引逐个比对分类标签字符串，确保列表内容与排列顺序都完全一致。
    for (var i = 0; i < skillCategories.length; i++) {
      if (skillCategories[i] != other.skillCategories[i]) return false;
    }
    // 所有字段和列表元素全部匹配，返回相等。
    return true;
  }

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：与 `operator ==` 成对覆写 `Object.hashCode`，保证相等对象的哈希值相同；
  //   2. 等效写法：省略注解会触发分析告警，若只写 `==` 不写 `hashCode` 会破坏 `Set`/`Map` 查找约定；
  //   3. 选择原因：用 `Object.hash` 与 `Object.hashAll` 把列表元素也纳入哈希计算。
  @override
  int get hashCode => Object.hash(
    bundle,
    analytics,
    Object.hashAll(skillCategories),
    isDemoMode,
    notice,
  );

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：覆写 `Object.toString`，返回可读的关键摘要信息；
  //   2. 等效写法：默认继承 `Object.toString()` 只会打印 `Instance of 'ResumeOverviewResult'`；
  //   3. 选择原因：测试断言失败或调试打印时可直接看到技能数、履历数、分类列表与离线标志。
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
/// 【作用与原理】将「排序规则」与「提取以 `'全部'` 开头的去重分类列表」沉淀在独立用例中后，
/// `ResumeCubit` 只需关心 `loading` / `loaded` 状态切换，排序逻辑本身可在纯 Dart 单元测试中独立验证。
// 【注解】@injectable（来自 `package:injectable`）：
//   1. 实际效果：通知 `injectable_generator` 在 `fl_app_client_cubit/lib/di/injection.config.dart` 中
//      将本类注册为工厂依赖，每次解析时自动从 `getIt` 取出 `ResumeRepository` 单例注入构造器；
//   2. 等效写法：`@Injectable()` 构造注解，或手写 `getIt.registerFactory(() => LoadResumeOverviewUseCase(getIt()))`；
//   3. 选择原因：用例对象轻量无状态，交给生成器自动注册并连线，无需维护手写工厂代码。
@injectable
class LoadResumeOverviewUseCase {
  /// 通过构造器注入简历数据仓储，便于依赖容器自动装配以及单元测试传入 `mocktail` 替身。
  const LoadResumeOverviewUseCase(
    // 简历与统计报表数据仓储；运行期由 `getIt` 注入单例，测试期由测试代码传入模拟仓储。
    this._resumeRepository,
  );

  /// 简历与统计报表数据仓储实例（定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`）。
  final ResumeRepository _resumeRepository;

  /// 执行首屏简历加载并输出排好序的简历主包、统计报表与去重分类列表。
  ///
  /// 【避坑提醒】`ResumeRepository` 返回的 `skills` 与 `experiences` 在离线模式下为编译期不可修改的 `const` 列表，
  /// 因此排序前必须先用 `List.of(...)` 拷贝出可变副本再调用 `sort(...)`，最后用 `List.unmodifiable(...)` 封口返回。
  Future<ResumeOverviewResult> call() async {
    // 并发请求后端简历主包与技能统计报表；若后端不可达，仓储会自动回退到本地离线演示快照。
    final snapshot = await _resumeRepository.loadResumeSnapshot();

    // 拷贝一份新的可写技能列表并原地排序：先按熟练度降序，熟练度相同时按技能名小写字母升序。
    final sortedSkills = List<SkillDto>.of(snapshot.bundle.skills)
      ..sort((
        // 参与比较的前一项技能对象，来自 `snapshot.bundle.skills`。
        a,
        // 参与比较的后一项技能对象，来自 `snapshot.bundle.skills`。
        b,
      ) {
        // 用 `b` 与 `a` 的 `proficiency` 比较实现降序，熟练度更高的核心技能排在前面。
        final proficiencyCompare = b.proficiency.compareTo(a.proficiency);
        // 熟练度不同时直接采用熟练度比较结果。
        if (proficiencyCompare != 0) return proficiencyCompare;
        // 熟练度相同则将技能名称统一转小写后按字母表升序排列，保证跨平台结果稳定。
        return a.name.toLowerCase().compareTo(b.name.toLowerCase());
      });

    // 拷贝一份新的可写履历列表，按后端配置的 `displayOrder` 从小到大排序以固定时间线顺序。
    final sortedExperiences =
        List<ExperienceDto>.of(snapshot.bundle.experiences)..sort(
          (
            // 参与比较的前一条履历对象，来自 `snapshot.bundle.experiences`。
            a,
            // 参与比较的后一条履历对象，来自 `snapshot.bundle.experiences`。
            b,
          ) => a.displayOrder.compareTo(b.displayOrder),
        );

    // 使用保持插入顺序的 `LinkedHashSet`（Dart 默认 `Set` 字面量实现）收集分类名，并固定把 `'全部'` 放在首位。
    final categorySet = <String>{'全部'};
    // 按已排序技能的顺序遍历，提取去重且去除首尾空白后非空的分类名称。
    for (final skill in sortedSkills) {
      // 去掉分类名首尾可能残留的空格，避免 `'后端'` 与 `' 后端 '` 被误当成两个不同分类。
      final category = skill.category.trim();
      // 仅收集非空分类名，跳过未填分类或纯空白的异常数据。
      if (category.isNotEmpty) {
        categorySet.add(category);
      }
    }

    // 组装不可变总览结果返回给 `ResumeCubit.load()`，并将排序后的集合包装为不可修改视图。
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
