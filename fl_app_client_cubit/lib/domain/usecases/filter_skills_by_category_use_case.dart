// =============================================================================
// 【文件定位】按分类筛选并排序技能用例（fl_app_client_cubit/lib/domain/usecases/filter_skills_by_category_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（lib/domain/usecases/），无网络、无持久化、无 UI 依赖的
//   纯内存计算用例。
// - 【作用与原理】
//   当首屏简历刚加载完成需要算出初始展示技能列表，或用户在「02 技术栈与架构」点击不同分类标签时，
//   本用例根据传入的 `selectedCategory` 从全量技能中过滤出匹配项，并统一按「熟练度降序 ->
//   技能名称忽略大小写升序」排序，最终返回不可修改的 `List<SkillDto>`。
// - 【依赖来源】
//   * 本类无外部依赖，提供编译期常量构造器 `const FilterSkillsByCategoryUseCase()`；
//   * 通过 `@injectable` 注解由 `fl_app_client_cubit/lib/di/injection.config.dart` 自动注册到 `getIt`，
//     再自动注入到 `fl_app_client_cubit/lib/features/resume/cubit/resume_cubit.dart` 中的 `ResumeCubit`。
// - 【调用链路】
//   * 上游调用方：`ResumeCubit.load()`（首屏初始化全部技能）与 `ResumeCubit.selectCategory(category)`
//     （用户点击分类标签切换筛选）；单元测试 `fl_app_client_cubit/test/usecases_test.dart` 也直接调用本类；
//   * 下游消费方：返回值存入 `ResumeLoaded.filteredSkills`，供状态层与测试断言使用。
// - 【数据流向】
//   全量技能列表 `allSkills` + 用户选中的分类 `selectedCategory`
//   ──▶ 去除首尾空白并判断是否应展示全部（`null` / 空串 / `'全部'`）
//   ──▶ 拷贝全部或精确过滤 `skill.category == normalized`
//   ──▶ 按熟练度降序、名称忽略大小写升序排序
//   ──▶ 包装为 `List<SkillDto>.unmodifiable(matched)` 返回。
// - 【对比学习】
//   本文件与 `fl_app_client_bloc/lib/domain/usecases/filter_skills_by_category_use_case.dart` 实现完全一致，
//   展示纯内存筛选排序逻辑不依赖任何状态管理框架，可在毫秒级纯 Dart 单元测试中完整验证。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），提供 `SkillDto` 数据模型。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 `injectable` 包，提供 `@injectable` 注解把本类注册进 `get_it` 容器。
import 'package:injectable/injectable.dart';

// 【分区】技能分类筛选与排序用例实现

/// 按选中分类筛选技能并统一按熟练度降序、名称忽略大小写升序排列的纯业务用例。
///
/// 【规则级别】《架构取舍》尽管共享视图 `fl_pkg_widget` 内部也具备按分类兜底过滤的能力，
/// 仍在应用领域层维护规范的 `filteredSkills` 计算入口，确保筛选排序规则只有一处权威定义且可独立单测。
// 【注解】@injectable（来自 `package:injectable`）：
//   1. 实际效果：指令 `injectable_generator` 将本类注册为 `getIt` 工厂依赖，供 `ResumeCubit` 自动注入；
//   2. 等效写法：`@Injectable()` 构造注解，或手写 `getIt.registerFactory(() => const FilterSkillsByCategoryUseCase())`；
//   3. 选择原因：让五个领域用例统一采用 `@injectable` 风格自动装配，减少手工注册模板代码。
@injectable
class FilterSkillsByCategoryUseCase {
  /// 创建无状态的技能筛选用例常量实例，允许在测试与测试替身装配中以 `const` 零开销复用。
  const FilterSkillsByCategoryUseCase();

  /// 根据 `selectedCategory` 筛选并排序技能列表，返回不可修改的结果列表 `List<SkillDto>`。
  ///
  /// 【作用与原理】当 `selectedCategory` 为 `null`、空字符串、纯空白或 `'全部'` 时保留全部技能；
  /// 否则去除首尾空白后精确匹配 `skill.category == normalized`，再统一按熟练度降序、名称升序排列。
  List<SkillDto> call({
    // 全量技能列表；由 `ResumeCubit` 从当前简历包 `bundle.skills` 传入，或由单元测试传入样本技能列表。
    required List<SkillDto> allSkills,
    // 当前选中的分类标签；来自 `ResumeCubit.selectCategory(...)`，未选或传入 `'全部'` 时展示全部技能。
    String? selectedCategory,
  }) {
    // 去掉分类字符串首尾可能存在的空白字符（当入参为 `null` 时保持 `null`）。
    final normalized = selectedCategory?.trim();
    // 只要分类为空、`null` 或等于 `'全部'`，就视为不过滤分类、展示全部技能。
    final showAll =
        normalized == null || normalized.isEmpty || normalized == '全部';

    // 始终生成一份新的可写列表（全量拷贝或过滤转列表），避免直接修改调用方持有的原始列表。
    final matched = showAll
        ? List<SkillDto>.of(allSkills)
        : allSkills
              .where(
                // 逐项检查技能对象（来自 `allSkills`），仅保留所属分类与标准化目标分类精确一致的技能。
                (skill) => skill.category == normalized,
              )
              .toList();

    // 对筛选后的技能列表执行原地排序：熟练度高的排前面，同熟练度按名称小写字母表升序排列。
    matched.sort((
      // 参与排序比较的前一项技能对象，来自 `matched`。
      a,
      // 参与排序比较的后一项技能对象，来自 `matched`。
      b,
    ) {
      // `b.proficiency` 与 `a.proficiency` 比较得到降序排列结果。
      final proficiencyCompare = b.proficiency.compareTo(a.proficiency);
      // 熟练度存在差异时直接按熟练度分出先后。
      if (proficiencyCompare != 0) return proficiencyCompare;
      // 熟练度相同时按名称小写字典序升序排列，避免大小写导致展示顺序飘忽。
      return a.name.toLowerCase().compareTo(b.name.toLowerCase());
    });

    // 返回不可修改视图，防止状态层或展示层误调用 `add`/`remove` 破坏状态快照的不可变性。
    return List<SkillDto>.unmodifiable(matched);
  }
}
