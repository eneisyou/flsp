// =============================================================================
// 【文件定位】按分类筛选技能业务用例（fl_app_client_riverpod/lib/domain/usecases/filter_skills_by_category_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（`domain/usecases/`），无任何外部依赖的纯计算规则类。
// - 【作用与原理】
//   统一封装「02 技术栈与架构」专栏的分类过滤与排序规则：
//   当选中分类为 `null`、空字符串、纯空白或 `'全部'` 时保留全部技能；
//   当选中具体分类时，仅保留 `category` 与去空白后的分类名完全一致的技能；
//   最终统一按熟练度从高到低、熟练度相同时按名称忽略大小写升序返回不可修改的新列表。
// - 【依赖来源与调用链路】
//   * 依赖装配：`fl_app_client_riverpod/lib/providers/data_providers.dart` 中的 `filterSkillsByCategoryUseCase(Ref ref)`
//     返回编译期常量实例并暴露为 `filterSkillsByCategoryUseCaseProvider`；
//   * 上游调用方：`fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart` 的派生 Provider `filteredSkills(Ref ref)`；
//   * 单测覆盖：`fl_app_client_riverpod/test/usecases_test.dart` 与 `fl_app_client_riverpod/test/riverpod_suite_test.dart`。
// - 【数据流向】
//   输入全量 `allSkills` 与当前 `selectedCategory`
//   ──▶ 清理分类字符串前后空白，判断展示全部还是精确按分类过滤
//   ──▶ 在副本上按熟练度降序、名称升序排序并封装为不可修改列表输出。
// - 【对比学习】
//   与 `fl_app_client_bloc`、`fl_app_client_cubit` 同名用例共用 100% 一致的筛选排序算法；
//   在 Riverpod 路线中直接放入自动重算的 `@riverpod` 派生函数 `filteredSkills` 里，分类变化时自动重新求值。
// =============================================================================

// 引入纯 Dart 共享数据层，获取不可变技能模型 `SkillDto`。
import 'package:da_pkg_common/da_pkg_common.dart';

// 【分区】技能分类筛选用例实现

/// 根据选中分类过滤并排序技能列表的纯 Dart 业务用例。
class FilterSkillsByCategoryUseCase {
  /// 创建一个无状态的编译期常量用例实例，运行期无需重复分配内存。
  const FilterSkillsByCategoryUseCase();

  /// 从 `allSkills` 中筛选符合 `selectedCategory` 的技能，并按熟练度降序、名称忽略大小写升序返回不可修改列表。
  ///
  /// 【作用与原理】无论调用方传入的 `allSkills` 是否预先排好序，本方法均在拷贝副本上重新排序，
  /// 确保单元测试直接传入乱序数据也能产出一致顺序，同时绝不修改调用方原始列表。
  List<SkillDto> call({
    // 全量待筛选技能列表，来自 `ResumeOverviewResult.bundle.skills` 或 `DemoResumeData.skills`。
    required List<SkillDto> allSkills,
    // 当前选中的技能分类名称（可为 `null`、空白或 `'全部'`，表示不过滤），来自 `selectedSkillCategoryProvider`。
    String? selectedCategory,
  }) {
    // 清理选中分类前后可能夹带的空白字符。
    final normalizedCategory = selectedCategory?.trim();
    // 为 `null`、空串或 `'全部'` 时不按分类过滤，保留全部技能条目。
    final showAll =
        normalizedCategory == null ||
        normalizedCategory.isEmpty ||
        normalizedCategory == '全部';

    // 生成待排序的中间列表，避免直接改动传入的 `allSkills`。
    final filtered = showAll
        ? List<SkillDto>.of(allSkills)
        : allSkills
              .where((skill) => skill.category == normalizedCategory)
              .toList(growable: false);

    // 在可变副本上按熟练度降序排序；熟练度相同时按技能名称忽略大小写升序排列。
    final sorted = List<SkillDto>.of(filtered)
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

    // 返回不可修改列表，防止下游界面或状态层意外调用 `.add()` / `.sort()` 修改结果。
    return List<SkillDto>.unmodifiable(sorted);
  }
}
