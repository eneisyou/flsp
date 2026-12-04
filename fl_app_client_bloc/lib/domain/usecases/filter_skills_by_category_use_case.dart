// =============================================================================
// 【文件定位】技能分类筛选用例（fl_app_client_bloc/lib/domain/usecases/filter_skills_by_category_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），负责技术栈列表的纯内存筛选与排序。
// - 【作用与原理】
//   当用户在页面上切换技能分类标签时，前端已经拿到了全部技能数据，不需要再次请求后端接口。
//   本用例根据选中的分类名过滤技能列表：当分类为 `null`、空白字符串或 `'全部'` 时保留全部技能；
//   否则只保留分类名完全匹配的技能，并统一按熟练度从高到低、名称不区分大小写升序返回不可修改的新列表。
// - 【依赖来源】
//   * 本用例不依赖任何外部网络客户端或数据仓储，只需无参常量构造器即可创建；
//   * 在正式运行应用时，由于标注了 `@injectable`，`lib/di/injection.config.dart` 会自动把它注册进 `get_it`，
//     并在构造 `ResumeBloc` 时自动传入。
// - 【调用链路】
//   * 上游调用方：`lib/features/resume/bloc/resume_bloc.dart` 中的 `ResumeBloc._onStarted` 与
//     `ResumeBloc._onSkillFilterChanged`；
//   * 下游消费方：筛选结果存入 `ResumeState.loaded.filteredSkills`，供界面层或测试直接读取。
// - 【数据流向】
//   传入全量技能 `allSkills` 与用户选中的 `selectedCategory`
//   ──▶ 清理首尾空白并判断是否命中 `'全部'` 或空值
//   ──▶ 过滤匹配的技能并按熟练度降序、名称升序排列
//   ──▶ 返回 `List<SkillDto>.unmodifiable(...)` 供 `ResumeBloc` 写入新状态。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:injectable/injectable.dart';

// 【分区】技能分类筛选用例实现类

/// 按分类筛选并排序技术技能列表的无状态业务用例。
///
/// 【规则级别】[工程规范] 即使是不访问网络的纯计算业务规则，放进独立用例类后也能让状态机与
/// 业务规则各司其职，同时让相同排序口径在首屏加载和交互切换时始终保持一致。
// 【注解】@injectable（来自 `package:injectable`）：让代码生成器在 `lib/di/injection.config.dart` 中
//   自动注册本类，方便 `ResumeBloc` 通过构造器自动获取。
@injectable
class FilterSkillsByCategoryUseCase {
  /// 创建一个无依赖的技能分类筛选用例实例。
  const FilterSkillsByCategoryUseCase();

  /// 根据 `selectedCategory` 从 `allSkills` 中筛选技能，并按熟练度降序、名称升序返回不可修改列表。
  ///
  /// 【避坑提醒】调用方传入的 `allSkills` 可能是不可修改集合，本方法始终先构造新列表再排序，
  /// 既避免修改原数据导致其他视图受影响，也避免对只读列表调用 `sort` 引发运行时异常。
  List<SkillDto> call({
    required List<SkillDto> allSkills,
    String? selectedCategory,
  }) {
    final normalizedCategory = selectedCategory?.trim();
    final showAll =
        normalizedCategory == null ||
        normalizedCategory.isEmpty ||
        normalizedCategory == '全部';

    final matched = showAll
        ? List<SkillDto>.of(allSkills)
        : allSkills
              .where((skill) => skill.category == normalizedCategory)
              .toList();

    matched.sort((a, b) {
      final byProficiency = b.proficiency.compareTo(a.proficiency);
      if (byProficiency != 0) return byProficiency;
      return a.name.toLowerCase().compareTo(b.name.toLowerCase());
    });

    return List<SkillDto>.unmodifiable(matched);
  }
}
