// =============================================================================
// 【文件定位】简历与技能统计事件驱动状态机（fl_app_client_bloc/lib/features/resume/bloc/resume_bloc.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（`features/resume/bloc/`）。
// - 【作用与原理】
//   在纯 Bloc 对照应用中，本状态机以「显式事件（`ResumeEvent`） -> 状态机处理函数 -> 不可变状态（`ResumeState`）」
//   单向数据流管理首屏简历加载与技能分类筛选：
//   1. `ResumeStarted` 触发 `LoadResumeOverviewUseCase` 加载、排序并提取去重分类，再计算全量 `filteredSkills` 发射 `ResumeLoaded`；
//   2. `ResumeSkillFilterChanged` 在已就绪态下调用 `FilterSkillsByCategoryUseCase` 重新筛选并更新 `selectedCategory` 与 `filteredSkills`。
// - 【依赖来源与调用链路】
//   * 构造器依赖：`LoadResumeOverviewUseCase` 与 `FilterSkillsByCategoryUseCase`（均标注 `@injectable`，由
//     `fl_app_client_bloc/lib/di/injection.config.dart` 自动装配后注入本类）；
//   * 上游挂载与事件派发：`fl_app_client_bloc/lib/main.dart`（创建并立即派发 `ResumeEvent.started()`）与
//     `fl_app_client_bloc/lib/pages/portfolio_shell_page.dart`（切换技能分类派发 `ResumeEvent.skillFilterChanged(...)`）；
//   * 单测覆盖：`fl_app_client_bloc/test/bloc_suite_test.dart`。
// - 【数据流向】
//   `ResumeEvent.started()` ──▶ `ResumeState.loading()` ──▶ 两用例加工 ──▶ `ResumeState.loaded(...)`；
//   `ResumeEvent.skillFilterChanged(category)` ──▶ `FilterSkillsByCategoryUseCase` ──▶ `current.copyWith(...)`。
// - 【对比学习】
//   本文件用显式事件 `Bloc<ResumeEvent, ResumeState>` 驱动；`fl_app_client_cubit` 的 `ResumeCubit` 直接暴露方法调用省略事件类；
//   `fl_app_client_riverpod` 的 `ResumeSnapshotNotifier` 则直接返回 `Future<ResumeOverviewResult>` 由框架自动托管加载与错误态。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `ResumeBundleDto`、`ResumeAnalyticsDto` 与 `SkillDto`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Bloc 9 核心库，获取 `Bloc<Event, State>` 基类与状态发射器 `Emitter`。
import 'package:flutter_bloc/flutter_bloc.dart';
// 引入 Freezed 3 注解库，获取 `@freezed` 与 `@Default(...)` 用于生成密封事件与不可变状态联合类。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入依赖注入注解库，使用 `@injectable` 将本状态机注册为工厂依赖。
import 'package:injectable/injectable.dart';

// 引入两个简历领域用例。
import '../../../domain/usecases/filter_skills_by_category_use_case.dart';
import '../../../domain/usecases/load_resume_overview_use_case.dart';

// 【规则级别】《框架强制》 引入 `freezed` 生成的事件/状态实现文件，严禁手动修改 `resume_bloc.freezed.dart`。
part 'resume_bloc.freezed.dart';

// 【分区】一、输入事件密封联合类

/// 简历模块全部输入事件的密封联合类型，界面层必须通过 `bloc.add(ResumeEvent.xxx)` 表达用户意图。
// 【注解】@freezed（来自 `package:freezed_annotation`）：
// - 实际效果：为每个 `const factory` 自动生成独立不可变事件子类（`ResumeStarted`、`ResumeSkillFilterChanged`）、按值比较的 `==`/`hashCode` 与 `toString()`；
// - 等效写法：手写 `sealed class ResumeEvent` 及每个子类与 `Equatable` 覆写；
// - 选用理由：配合 Dart 3 `sealed class` 让编译器在 `switch` 匹配中做穷尽检查，同时把多子类事件样板压缩到几行。
@freezed
sealed class ResumeEvent with _$ResumeEvent {
  /// 应用首屏挂载或需要手动重新拉取简历数据时派发的启动事件。
  const factory ResumeEvent.started() = ResumeStarted;

  /// 用户点击技能分类筛选胶囊时派发的切换事件，传入 `null` 或 `'全部'` 代表恢复显示全部技能。
  const factory ResumeEvent.skillFilterChanged(
    // 目标技能分类名（如 `'Java / Spring'` 或 `null`），来自 `SkillsSectionView.onCategorySelected` 回调。
    String? category,
  ) = ResumeSkillFilterChanged;
}

// 【分区】二、不可变状态密封联合类

/// 简历模块生命周期状态联合类型，以互斥子类型区分初始态、加载中、数据就绪与显式失败四种形态。
// 【注解】@freezed（来自 `package:freezed_annotation`）：生成四个不可变状态子类与 `copyWith(...)`，
// 让 `flutter_bloc` 在每次 `emit` 时按字段值去重，避免内容相同引起无效重绘；等效于手写 4 个 `Equatable` 密封子类。
@freezed
sealed class ResumeState with _$ResumeState {
  /// 状态机刚刚创建完成、尚未开始拉取数据时的初始状态。
  const factory ResumeState.initial() = ResumeInitial;

  /// 正在执行 `LoadResumeOverviewUseCase` 加载首屏简历与统计报表时的加载状态。
  const factory ResumeState.loading() = ResumeLoading;

  /// 首屏数据就绪状态，携带排好序的简历包、统计报表、当前筛选后的技能列表和可选分类列表。
  const factory ResumeState.loaded({
    // 已排好序的完整简历数据包，来自 `ResumeOverviewResult.bundle`。
    required ResumeBundleDto bundle,
    // 简历全局与分类聚合统计报表，来自 `ResumeOverviewResult.analytics`。
    required ResumeAnalyticsDto analytics,
    // 【注解】@Default(<SkillDto>[])（来自 `package:freezed_annotation`）：默认空列表（等效手写默认常量 `[]`），
    // 正常加载后由 `FilterSkillsByCategoryUseCase` 计算并写入当前过滤结果。
    @Default(<SkillDto>[]) List<SkillDto> filteredSkills,
    // 【注解】@Default(<String>['全部'])（来自 `package:freezed_annotation`）：默认包含 `'全部'` 选项，
    // 正常加载后由 `LoadResumeOverviewUseCase` 填入完整去重分类清单。
    @Default(<String>['全部']) List<String> skillCategories,
    // 当前选中的技能分类过滤值（`null` 表示显示全部技能）。
    String? selectedCategory,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：默认 `false`，切入本地离线演示数据时置为 `true`。
    @Default(false) bool usingDemoFallback,
    // 切入离线演示模式时附带的中文说明文案，在线加载时为 `null`。
    String? notice,
  }) = ResumeLoaded;

  /// 保留的显式失败状态分支，供未来需要阻断页面展示的错误场景承载错误说明。
  const factory ResumeState.failure(
    // 面向界面或日志展示的错误说明文本。
    String message,
  ) = ResumeFailure;
}

// 【分区】三、纯事件驱动简历状态机

/// 简历与技能统计事件驱动状态机，把用户输入事件委托给领域用例并输出新的不可变状态。
// 【注解】@injectable（来自 `package:injectable`）：
// - 实际效果：注册为工厂依赖（每次 `getIt<ResumeBloc>()` 都返回全新实例），完全等效于 `@Injectable()`；
// - 选用理由（为什么绝不能改成 `@lazySingleton`）：每个 `Bloc` 内部持有会在 `BlocProvider` 销毁时被关闭的 `StreamController`，
//   如果误注册成全局单例，页面重建后再次向已关闭的 Bloc 调用 `add(...)` 会直接抛出 `Bad state` 崩溃。
@injectable
class ResumeBloc extends Bloc<ResumeEvent, ResumeState> {
  /// 创建简历状态机并注册两类事件处理器，初始状态为 `ResumeState.initial()`。
  ResumeBloc(
    // 首屏简历加载与排序用例，生产环境由 `get_it` 自动注入，测试环境由调用方传入。
    this._loadResumeOverviewUseCase,
    // 技能分类筛选与排序用例，生产环境由 `get_it` 自动注入，测试环境由调用方传入。
    this._filterSkillsByCategoryUseCase,
  ) : super(const ResumeState.initial()) {
    // 为两种密封事件子类型分别绑定处理方法，由 Bloc 基类内部按事件流顺序调度执行。
    on<ResumeStarted>(_onStarted);
    on<ResumeSkillFilterChanged>(_onSkillFilterChanged);
  }

  /// 首屏简历加载与排序用例，负责拉取快照、整理技能与履历顺序并提取分类列表。
  final LoadResumeOverviewUseCase _loadResumeOverviewUseCase;

  /// 技能分类筛选用例，负责按当前选中分类过滤技能并维持统一排序规则。
  final FilterSkillsByCategoryUseCase _filterSkillsByCategoryUseCase;

  /// 处理首屏启动事件：先发出 `loading` 态，再调用两个用例产出排好序的总览快照与全量 `filteredSkills`。
  Future<void> _onStarted(
    // 启动事件实例（来自 `main.dart` 的 `..add(const ResumeEvent.started())`）。
    ResumeStarted event,
    // Bloc 9 提供的受控状态发射器，保证仅在当前事件处理生命周期内安全输出状态。
    Emitter<ResumeState> emit,
  ) async {
    emit(const ResumeState.loading());
    final overview = await _loadResumeOverviewUseCase();
    final filteredSkills = _filterSkillsByCategoryUseCase(
      allSkills: overview.bundle.skills,
      selectedCategory: null,
    );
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

  /// 处理技能分类切换事件：仅在当前处于 `ResumeLoaded` 就绪态时调用筛选用例重算 `filteredSkills` 并发射新快照。
  void _onSkillFilterChanged(
    // 分类切换事件实例，携带用户点击的目标分类 `event.category`（来自 `PortfolioShellPage`）。
    ResumeSkillFilterChanged event,
    // Bloc 9 状态发射器。
    Emitter<ResumeState> emit,
  ) {
    final current = state;
    if (current is ResumeLoaded) {
      final filteredSkills = _filterSkillsByCategoryUseCase(
        allSkills: current.bundle.skills,
        selectedCategory: event.category,
      );
      emit(
        current.copyWith(
          selectedCategory: event.category,
          filteredSkills: filteredSkills,
        ),
      );
    }
  }
}
