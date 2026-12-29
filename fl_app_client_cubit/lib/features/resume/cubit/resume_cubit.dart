// =============================================================================
// 【文件定位】简历与技能统计方法驱动状态管理器（fl_app_client_cubit/lib/features/resume/cubit/resume_cubit.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（lib/features/resume/cubit/），对外直接暴露
//   `load()` 与 `selectCategory(...)` 两个业务方法，不定义任何 Event 类。
// - 【作用与原理】
//   负责管理首屏简历主包、技能与作品集统计报表、按分类过滤排序后的 `filteredSkills`、
//   去重分类标签列表 `skillCategories`、当前选中分类 `selectedCategory` 及离线降级标志。
//   本类不直接实现网络降级、列表排序或分类过滤规则，而是将这些纯逻辑全部委托给两个领域用例，
//   自身只负责编排异步调用时序并通过 `emit(...)` 发出新的不可变 `ResumeState` 快照。
// - 【依赖来源】
//   * 构造器参数 `_loadResumeOverviewUseCase`（定义于
//     `fl_app_client_cubit/lib/domain/usecases/load_resume_overview_use_case.dart`）：
//     由 `fl_app_client_cubit/lib/di/injection.config.dart` 自动从 `getIt` 解析 `ResumeRepository`
//     单例构造并注入；
//   * 构造器参数 `_filterSkillsByCategoryUseCase`（定义于
//     `fl_app_client_cubit/lib/domain/usecases/filter_skills_by_category_use_case.dart`）：
//     无外部依赖，由 `injection.config.dart` 自动实例化并注入；
//   * 本类自身标有 `@injectable`，在 `fl_app_client_cubit/lib/main.dart` 的 `MultiBlocProvider` 中
//     通过 `getIt<ResumeCubit>()` 解析并立即级联执行 `..load()`。
// - 【调用链路】
//   * 上游调用方：`fl_app_client_cubit/lib/main.dart` 启动时调用 `load()`；
//     `fl_app_client_cubit/lib/pages/portfolio_shell_page.dart` 在用户点击分类标签时通过
//     `context.read<ResumeCubit>().selectCategory(category)` 触发筛选；
//   * 下游依赖方：`LoadResumeOverviewUseCase` 与 `FilterSkillsByCategoryUseCase`；
//   * 界面订阅方：`PortfolioShellPage` 与 `ProjectDetailRouteOverlay` 通过 `BlocListener`、`BlocBuilder` 读取状态。
// - 【数据流向】
//   1. 首屏加载：`load()` ──▶ `emit(ResumeState.loading())` ──▶ `LoadResumeOverviewUseCase()`
//      ──▶ `FilterSkillsByCategoryUseCase(allSkills: overview.bundle.skills)`
//      ──▶ `emit(ResumeState.loaded(...))`；
//   2. 切换分类：`selectCategory(category)` ──▶ 确认当前为 `ResumeLoaded` ──▶ 标准化分类名称
//      ──▶ 调用 `FilterSkillsByCategoryUseCase` 重算 `filteredSkills` ──▶ `emit(current.copyWith(...))`。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/features/resume/bloc/resume_bloc.dart` 相比，两者复用完全对称的
//   领域用例与不可变状态联合类型，但本 Cubit 版本省去了 `ResumeEvent` 密封类定义与构造器里的
//   `on<ResumeEvent>` 处理器注册，调用方直接调用公开方法即可触发状态迁移。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），提供 `ResumeBundleDto`、
// `ResumeAnalyticsDto` 与 `SkillDto`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 `flutter_bloc` 包，提供轻量级方法驱动状态基类 `Cubit<State>`。
import 'package:flutter_bloc/flutter_bloc.dart';
// 引入 `freezed_annotation` 包，提供 `@freezed` 与 `@Default` 不可变状态声明注解。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入 `injectable` 包，提供 `@injectable` 注解把本 Cubit 注册进 `get_it` 编译期容器。
import 'package:injectable/injectable.dart';

// 引入按分类筛选技能用例（`fl_app_client_cubit/lib/domain/usecases/filter_skills_by_category_use_case.dart`）。
import '../../../domain/usecases/filter_skills_by_category_use_case.dart';
// 引入首屏简历总览加载用例（`fl_app_client_cubit/lib/domain/usecases/load_resume_overview_use_case.dart`）。
import '../../../domain/usecases/load_resume_overview_use_case.dart';

// 【规则级别】《框架强制》引入由 `freezed` 自动生成的同目录代码文件；严禁手动编辑该生成文件，
// 修改下方 `ResumeState` 字段或分支后必须在 `fl_app_client_cubit/` 运行 `dart run build_runner build`。
part 'resume_cubit.freezed.dart';

// 【分区】简历模块不可变状态定义

/// 简历加载生命周期与技能筛选状态的不可变密封联合类型。
///
/// 【作用与原理】声明为 Dart 3 `sealed class` 后，界面层使用 `switch (resumeState)` 模式匹配时，
/// 编译器会静态检查是否穷尽了 `ResumeInitial`、`ResumeLoading`、`ResumeLoaded`、`ResumeFailure` 四个分支。
// 【注解】@freezed（来自 `package:freezed_annotation`）：
//   1. 实际效果：由 `freezed` 生成器在 `resume_cubit.freezed.dart` 中生成四个不可变子类、深值相等
//      `==`/`hashCode`、`toString()` 以及空安全 `copyWith(...)` 方法；
//   2. 等效写法：手写 `sealed class ResumeState` 及其 4 个 `final class` 子类，并手工编写全部字段的 `==`、
//      `hashCode` 和 `copyWith`（或搭配 `equatable`）；
//   3. 选择原因：保证状态对象严格不可变且按值去重（`Cubit.emit` 遇到与上次相等的状态会自动跳过重绘），大幅减少样板代码。
@freezed
sealed class ResumeState with _$ResumeState {
  /// 状态管理器刚刚创建、尚未调用 `load()` 时的初始状态。
  const factory ResumeState.initial() = ResumeInitial;

  /// 正在等待 `LoadResumeOverviewUseCase` 并发拉取并整理简历数据时的加载中状态。
  const factory ResumeState.loading() = ResumeLoading;

  /// 首屏简历数据加载完成后的稳定状态，同时保存全量简历、统计报表、当前筛选技能列表与分类标签。
  const factory ResumeState.loaded({
    // 已按熟练度与显示顺序排好序的简历主包，由 `LoadResumeOverviewUseCase` 产出。
    required ResumeBundleDto bundle,
    // 与当前简历配套的技能分类统计和作品集汇总报表，来自 `ResumeOverviewResult.analytics`。
    required ResumeAnalyticsDto analytics,
    // 【注解】@Default(<SkillDto>[])（来自 `package:freezed_annotation`）：
    //   1. 实际效果：告诉 `freezed` 生成器在调用方未显式传入 `filteredSkills` 时默认赋值为空 `const` 列表；
    //   2. 等效写法：手写普通构造器参数 `List<SkillDto> filteredSkills = const <SkillDto>[]`；
    //   3. 选择原因：Dart `factory` 转发构造器语法不允许直接写 `= const ...` 默认值，必须通过 `@Default(...)` 声明；
    // 参数含义与来源：当前选中分类下的有序技能列表，由 `FilterSkillsByCategoryUseCase` 计算传入。
    @Default(<SkillDto>[]) List<SkillDto> filteredSkills,
    // 【注解】@Default(<String>['全部'])（来自 `package:freezed_annotation`）：
    //   1. 实际效果：未显式传入时默认提供仅含 `'全部'` 的只读分类列表，保证分类栏永不为空；
    //   2. 等效写法：普通类构造器参数默认值 `List<String> skillCategories = const <String>['全部']`；
    //   3. 选择原因：满足 `freezed` 工厂构造器的默认值声明规范；
    // 参数含义与来源：去重后的技能分类标签列表，由 `LoadResumeOverviewUseCase` 提取传入。
    @Default(<String>['全部']) List<String> skillCategories,
    // 当前用户选中的技能分类标签；`null` 表示展示「全部」技能，由 `selectCategory(...)` 更新。
    String? selectedCategory,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：
    //   1. 实际效果：未传入时默认设为 `false`（在线真实后端模式）；
    //   2. 等效写法：普通构造器默认参数 `bool usingDemoFallback = false`；
    //   3. 选择原因：`freezed` 工厂构造器规定非必填有默认值的字段统一使用 `@Default` 标注；
    // 参数含义与来源：本份数据是否来自离线演示快照，来自 `ResumeOverviewResult.isDemoMode`。
    @Default(false) bool usingDemoFallback,
    // 离线降级时附带的中文提示文案（在线时为 `null`），由 `PortfolioShellPage` 的 `BlocListener` 读取并打印日志。
    String? notice,
  }) = ResumeLoaded;

  /// 预留的显式失败状态分支，供未来强依赖远端接口且不做离线兜底的页面展示错误提示时使用。
  const factory ResumeState.failure(
    // 人类可读的错误提示说明文本，由失败捕获方传入。
    String message,
  ) = ResumeFailure;
}

// 【分区】简历模块方法驱动状态管理器实现

/// 简历与技能统计的方法驱动状态管理器，对外暴露 `load()` 与 `selectCategory(...)` 两个公开方法。
// 【注解】@injectable（来自 `package:injectable`）：
//   1. 实际效果：将该 Cubit 注册为工厂依赖（每次调用 `getIt<ResumeCubit>()` 都创建独立新实例），
//      并自动从容器注入 `LoadResumeOverviewUseCase` 与 `FilterSkillsByCategoryUseCase`；
//   2. 等效写法：`@Injectable()` 或手写 `getIt.registerFactory(() => ResumeCubit(getIt(), getIt()))`；
//   3. 选择原因：Cubit 拥有独立的状态流生命周期（随 `BlocProvider` 挂载创建、卸载自动 `close()`），
//      绝不能注册成 `@lazySingleton`，否则销毁后再进入会导致向已关闭的 Stream 发送状态的异常。
@injectable
class ResumeCubit extends Cubit<ResumeState> {
  /// 通过构造器注入首屏加载用例与技能筛选用例，并将初始状态设为 `const ResumeState.initial()`。
  ResumeCubit(
    // 首屏简历总览加载用例；运行期由 `getIt` 自动注入，测试期由测试代码传入包装模拟仓储的真实用例。
    this._loadResumeOverviewUseCase,
    // 按分类筛选并排序技能用例；运行期由 `getIt` 自动注入，测试期传入 `const FilterSkillsByCategoryUseCase()`。
    this._filterSkillsByCategoryUseCase,
  ) : super(const ResumeState.initial());

  /// 负责拉取首屏简历并完成技能排序、履历排序与分类提取的领域用例。
  final LoadResumeOverviewUseCase _loadResumeOverviewUseCase;

  /// 负责按当前分类标签过滤并排序技能列表的纯内存领域用例。
  final FilterSkillsByCategoryUseCase _filterSkillsByCategoryUseCase;

  /// 加载首屏简历总览数据，并在加载完毕后计算出默认的全部有序技能列表。
  ///
  /// 【作用与原理】即使后端未启动，`ResumeRepository` 也会自动返回本地离线演示快照并将 `isDemoMode`
  /// 置为 `true`，因此本方法总能稳定推进到 `ResumeState.loaded`，避免首屏白屏或崩溃。
  Future<void> load() async {
    // 第一阶段：发出加载中状态，通知界面展示首屏骨架或加载指示。
    emit(const ResumeState.loading());
    // 调用首屏简历加载用例，并发拉取并排好序的简历主包、统计报表与去重分类列表。
    final overview = await _loadResumeOverviewUseCase();
    // 使用筛选用例计算未选分类（全部技能）时的规范展示技能列表。
    final filteredSkills = _filterSkillsByCategoryUseCase(
      allSkills: overview.bundle.skills,
    );
    // 第二阶段：发出已加载完成状态，把所有整理好的数据一次性交给订阅组件渲染。
    emit(
      ResumeState.loaded(
        bundle: overview.bundle,
        analytics: overview.analytics,
        filteredSkills: filteredSkills,
        skillCategories: overview.skillCategories,
        usingDemoFallback: overview.isDemoMode,
        notice: overview.notice,
      ),
    );
  }

  /// 更新「02 技术栈与架构」选中的技能分类，并重新计算对应的 `filteredSkills`。
  ///
  /// 【避坑提醒】传入 `null`、空字符串、纯空白或 `'全部'` 时均统一归为 `selectedCategory = null`
  /// 并展示全部技能，确保 `SkillsSectionView` 顶部的「全部」筛选胶囊始终高亮正确。
  void selectCategory(
    // 用户在 `SkillsSectionView` 点击的分类标签名称（或 `null` 表示重置为全部）；由 `PortfolioShellPage` 回调传入。
    String? category,
  ) {
    // 取出当前状态快照到本地变量，便于做类型守卫与类型提升。
    final current = state;
    // 若简历尚未加载完成（仍处于 `initial`、`loading` 或 `failure`），直接忽略本次分类切换。
    if (current is! ResumeLoaded) return;

    // 去除分类标签首尾可能多余的空格。
    final trimmed = category?.trim();
    // 将 `null`、空串以及 `'全部'` 统一规范为 `null`，其余有效分类保留去空白后的精确字符串。
    final normalizedCategory =
        (trimmed == null || trimmed.isEmpty || trimmed == '全部')
        ? null
        : trimmed;
    // 委托纯业务用例基于当前全量技能重新筛选并按熟练度降序、名称升序排列。
    final filteredSkills = _filterSkillsByCategoryUseCase(
      allSkills: current.bundle.skills,
      selectedCategory: normalizedCategory,
    );
    // 基于当前 `ResumeLoaded` 复制生成新状态快照，仅更新选中分类与筛选后的技能列表。
    emit(
      current.copyWith(
        selectedCategory: normalizedCategory,
        filteredSkills: filteredSkills,
      ),
    );
  }
}
