// =============================================================================
// 【文件定位】按分类筛选并排序技能用例（fl_app_client_cubit/lib/domain/usecases/filter_skills_by_category_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），无任何外部网络或界面依赖的纯函数式用例。
// - 【作用与原理】
//   当用户在「02 技术栈与架构」点击不同分类标签（或者刚加载完简历首次计算展示列表）时，
//   本用例根据选中的分类过滤技能列表，并统一按“熟练度从高到低、名称忽略大小写从 A 到 Z”排序后返回只读列表。
// - 【依赖来源】
//   * 本类没有任何构造器依赖，提供一个编译期常量构造器 `const FilterSkillsByCategoryUseCase()`；
//   * 由 `@injectable` 注解交给 `lib/di/injection.config.dart` 自动注册到 `get_it`，再注入给 `ResumeCubit`。
// - 【调用链路】
//   * 上游调用方：`lib/features/resume/cubit/resume_cubit.dart` 中的 `ResumeCubit.load()` 与 `ResumeCubit.selectCategory(...)`；
//   * 返回结果：不可修改的 `List<SkillDto>`，保存在 `ResumeState.loaded.filteredSkills` 中供界面层读取。
// - 【数据流向】
//   全量技能列表 `allSkills` + 用户选中的分类 `selectedCategory`
//   ──▶ 判断是展示全部还是按分类精确筛选
//   ──▶ 拷贝并按熟练度降序、名称升序排序
//   ──▶ 返回 `List<SkillDto>.unmodifiable(...)`。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/domain/usecases/filter_skills_by_category_use_case.dart` 逻辑完全一致，
//   用来展示纯内存业务规则无需依赖 Bloc 或 Cubit 基类，也能实现毫秒级纯 Dart 单元测试。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:injectable/injectable.dart';

// 【分区】技能分类筛选与排序用例实现

/// 按选中分类筛选技能并统一按熟练度降序、名称升序排列的纯业务用例。
///
/// 【规则级别】[架构取舍] 即使共享展示组件内部也具备兜底过滤能力，仍然在领域层通过独立用例维护
/// 规范的 `filteredSkills` 列表，保证业务规则有唯一出处且能脱离界面单独做单元测试。
// 【注解】@injectable（来自 `package:injectable`）：通知代码生成器把本类注册进 `get_it` 容器，
//   供 `ResumeCubit` 自动注入使用。
@injectable
class FilterSkillsByCategoryUseCase {
  /// 创建无状态的技能筛选用例常量实例。
  const FilterSkillsByCategoryUseCase();

  /// 根据 `selectedCategory` 筛选并排序技能列表，返回不可修改的结果列表。
  ///
  /// 【作用与原理】当 `selectedCategory` 为 `null`、空字符串、纯空白或 `'全部'` 时保留全部技能；
  /// 否则先去掉首尾空白，再精确匹配 `skill.category == normalized`，最后统一按熟练度降序、名称升序排列。
  List<SkillDto> call({
    required List<SkillDto> allSkills,
    String? selectedCategory,
  }) {
    final normalized = selectedCategory?.trim();
    final showAll =
        normalized == null || normalized.isEmpty || normalized == '全部';

    // 先过滤出目标技能并生成新的可写列表，避免改动调用方传入的原始列表。
    final matched = showAll
        ? List<SkillDto>.of(allSkills)
        : allSkills.where((skill) => skill.category == normalized).toList();

    matched.sort((a, b) {
      final proficiencyCompare = b.proficiency.compareTo(a.proficiency);
      if (proficiencyCompare != 0) return proficiencyCompare;
      return a.name.toLowerCase().compareTo(b.name.toLowerCase());
    });

    return List<SkillDto>.unmodifiable(matched);
  }
}
