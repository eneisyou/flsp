// =============================================================================
// 【文件定位】技能分类筛选用例（fl_app_client_bloc/lib/domain/usecases/filter_skills_by_category_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（`domain/usecases/`），负责技术栈列表的纯内存筛选与排序。
// - 【作用与原理】
//   用户在「02 技术栈与架构」专栏切换分类筛选胶囊时，前端已持有完整技能列表，无需再发网络请求。
//   本用例根据选中分类名执行纯内存过滤：分类为 `null`、空白或 `'全部'` 时保留全部技能；
//   否则仅保留分类名完全匹配的技能，并统一按熟练度降序、名称不区分大小写升序返回不可修改新列表。
// - 【依赖来源与调用链路】
//   * 依赖装配：本类无外部依赖，标注 `@injectable` 后由 `fl_app_client_bloc/lib/di/injection.config.dart` 自动注册并注入 `ResumeBloc`；
//   * 上游调用方：`fl_app_client_bloc/lib/features/resume/bloc/resume_bloc.dart` 中的 `_onStarted` 与 `_onSkillFilterChanged`；
//   * 单测覆盖：`fl_app_client_bloc/test/usecases_test.dart` 与 `fl_app_client_bloc/test/bloc_suite_test.dart`。
// - 【数据流向】
//   传入全量 `allSkills` 与当前 `selectedCategory` ──▶ 清理空白并判断是否展示全部
//   ──▶ 过滤并按熟练度降序、名称升序排序 ──▶ 返回 `List<SkillDto>.unmodifiable(...)` 写入 `ResumeLoaded.filteredSkills`。
// =============================================================================

// 引入纯 Dart 共享数据层，获取不可变技能模型 `SkillDto`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入依赖注入注解库，使用 `@injectable` 将本用例注册进 `get_it` 工厂。
import 'package:injectable/injectable.dart';

// 【分区】技能分类筛选用例实现类

/// 按分类筛选并排序技术技能列表的无状态业务用例。
///
/// 【规则级别】《工程规范》 将纯计算筛选与排序口径收敛到独立用例类，确保首屏加载与交互切换时的展示顺序完全一致。
// 【注解】@injectable（来自 `package:injectable`）：
// - 实际效果：在 `lib/di/injection.config.dart` 中注册 `gh.factory<FilterSkillsByCategoryUseCase>`，供 `ResumeBloc` 自动构造注入；
// - 等效写法：等效于 `@Injectable()`；因本类无状态，也可改用 `@lazySingleton`，本工程对全部用例统一使用 `@injectable`；
// - 选用理由：与其余 4 个用例保持统一注册约定，免去手工传参。
@injectable
class FilterSkillsByCategoryUseCase {
  /// 创建一个无外部依赖的技能分类筛选用例常量实例。
  const FilterSkillsByCategoryUseCase();

  /// 根据 `selectedCategory` 从 `allSkills` 中筛选技能，并按熟练度降序、名称升序返回不可修改列表。
  ///
  /// 【避坑提醒】调用方传入的 `allSkills` 可能是不可修改集合，本方法始终先构造可变新列表再排序，
  /// 既避免污染原始数据，也防止对只读列表调用 `.sort()` 抛出 `UnsupportedError`。
  List<SkillDto> call({
    // 全量待筛选技能列表，来自 `ResumeOverviewResult.bundle.skills` 或 `ResumeLoaded.bundle.skills`。
    required List<SkillDto> allSkills,
    // 当前选中的技能分类名称（可为 `null`、空白或 `'全部'`，表示不过滤），来自 `ResumeEvent.skillFilterChanged`。
    String? selectedCategory,
  }) {
    final normalizedCategory = selectedCategory?.trim();
    final showAll =
        normalizedCategory == null ||
        normalizedCategory.isEmpty ||
        normalizedCategory == '全部';

    // 构造可变中间列表供后续就地排序，避免直接改动输入参数 `allSkills`。
    final matched = showAll
        ? List<SkillDto>.of(allSkills)
        : allSkills
              .where((skill) => skill.category == normalizedCategory)
              .toList();

    matched.sort((
      // 参与比较的前一项技能。
      a,
      // 参与比较的后一项技能。
      b,
    ) {
      final byProficiency = b.proficiency.compareTo(a.proficiency);
      if (byProficiency != 0) return byProficiency;
      return a.name.toLowerCase().compareTo(b.name.toLowerCase());
    });

    return List<SkillDto>.unmodifiable(matched);
  }
}
