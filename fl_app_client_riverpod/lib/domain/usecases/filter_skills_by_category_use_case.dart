// =============================================================================
// 【文件定位】按分类筛选技能业务用例（fl_app_client_riverpod/lib/domain/usecases/filter_skills_by_category_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），无外部依赖的纯计算规则类。
// - 【作用与原理】
//   统一封装技能矩阵的分类过滤与排序规则：
//   当选中分类为 `null`、空字符串、纯空白或 `'全部'` 时保留全部技能；
//   当选中某个具体分类时，仅保留 `category` 与去空白后的分类名完全一致的技能；
//   最终都按熟练度从高到低、名称忽略大小写升序返回不可修改的新列表。
// - 【依赖来源】
//   * 本类自身没有任何外部构造依赖，使用常量构造器 `const FilterSkillsByCategoryUseCase()`；
//   * 在 `fl_app_client_riverpod/lib/providers/data_providers.dart` 中，由 `@Riverpod(keepAlive: true)` 函数
//     `filterSkillsByCategoryUseCase(Ref ref)` 创建并返回常量实例，暴露为 `filterSkillsByCategoryUseCaseProvider`。
// - 【调用链路】
//   * 上游调用方：`lib/features/resume/provider/resume_providers.dart` 中的派生 Provider 函数
//     `filteredSkills(Ref ref)`，通过 `ref.watch(filterSkillsByCategoryUseCaseProvider)` 获取本用例并执行；
//   * 结果去向：产出过滤排序后的 `List<SkillDto>`，供测试和按分类展示技能的界面组件消费。
// - 【数据流向】
//   输入全量 `allSkills` 与当前选中的 `selectedCategory`
//   ──▶ 清理分类字符串前后空白，判断是看全部还是按具体分类过滤
//   ──▶ 对筛选结果按熟练度降序、名称升序排序并封装为不可修改列表输出。
// - 【对比学习】
//   与 `fl_app_client_bloc`、`fl_app_client_cubit` 共用完全一致的筛选排序算法，
//   在 Riverpod 路线中直接放进自动重算的 `@riverpod` 派生函数 `filteredSkills` 里，无需手动派发筛选事件。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';

// 【分区】技能分类筛选用例实现

/// 根据选中分类过滤并排序技能列表的纯 Dart 业务用例。
class FilterSkillsByCategoryUseCase {
  /// 创建一个无状态的常量用例实例，运行期无需反复在内存中分配对象。
  const FilterSkillsByCategoryUseCase();

  /// 从 `allSkills` 中筛选出符合 `selectedCategory` 的技能，并按熟练度降序、名称升序返回不可修改列表。
  ///
  /// 【作用与原理】不管调用方传进来的 `allSkills` 是否已经排好序，本方法都会在副本上重新排序，
  /// 保证单测直接传入乱序技能列表时也能稳定输出一致的展示顺序，同时绝不改动调用方的原始列表。
  List<SkillDto> call({
    required List<SkillDto> allSkills,
    String? selectedCategory,
  }) {
    final normalizedCategory = selectedCategory?.trim();
    final showAll =
        normalizedCategory == null ||
        normalizedCategory.isEmpty ||
        normalizedCategory == '全部';

    final filtered = showAll
        ? List<SkillDto>.of(allSkills)
        : allSkills
              .where((skill) => skill.category == normalizedCategory)
              .toList(growable: false);

    // 统一按熟练度从高到低排序；熟练度相同时按技能名称忽略大小写升序排列。
    final sorted = List<SkillDto>.of(filtered)
      ..sort((a, b) {
        final proficiencyDiff = b.proficiency.compareTo(a.proficiency);
        if (proficiencyDiff != 0) return proficiencyDiff;
        return a.name.toLowerCase().compareTo(b.name.toLowerCase());
      });

    return List<SkillDto>.unmodifiable(sorted);
  }
}
