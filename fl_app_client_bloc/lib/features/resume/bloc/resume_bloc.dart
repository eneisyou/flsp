// =============================================================================
// 【文件定位】简历与技能统计事件驱动状态机（fl_app_client_bloc/lib/features/resume/bloc/resume_bloc.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（features/resume/bloc/）。
// - 【作用与原理】
//   在纯 Bloc 对照应用中，本状态机负责接收与简历相关的用户事件（首屏加载、切换技能分类），
//   并依次产出不可变状态快照（初始态、加载态、就绪态、失败态）。
//   它不自己发 HTTP 请求，也不自己写技能排序和过滤代码，而是把业务规则交给两个领域用例完成：
//   1. `LoadResumeOverviewUseCase`：加载首屏数据、排序技能和履历、提取去重分类列表；
//   2. `FilterSkillsByCategoryUseCase`：按当前选中的分类重新计算 `filteredSkills`。
// - 【依赖来源】
//   * 构造器参数 `_loadResumeOverviewUseCase`（类型定义于 `lib/domain/usecases/load_resume_overview_use_case.dart`）：
//     标注了 `@injectable`，由 `lib/di/injection.config.dart` 自动从 `get_it` 取出 `ResumeRepository`
//     单例后构造并传入本类；
//   * 构造器参数 `_filterSkillsByCategoryUseCase`（类型定义于 `lib/domain/usecases/filter_skills_by_category_use_case.dart`）：
//     标注了 `@injectable`，由 `lib/di/injection.config.dart` 自动创建并传入本类；
//   * 在测试或 `FlspApp` 覆写仓储时，由调用方直接通过构造器传入实例。
// - 【调用链路】
//   * 上游调用方：`lib/main.dart` 中的 `MultiBlocProvider` 在应用启动时创建本类并派发 `ResumeEvent.started()`；
//     `lib/pages/portfolio_shell_page.dart` 在用户点击分类按钮时派发 `ResumeEvent.skillFilterChanged(...)`；
//   * 下游依赖方：`LoadResumeOverviewUseCase` 与 `FilterSkillsByCategoryUseCase`。
// - 【数据流向】
//   `ResumeEvent.started()`
//   ──▶ 先发出 `ResumeState.loading()` 显示顶栏细进度条
//   ──▶ 调用 `LoadResumeOverviewUseCase()` 得到排好序的简历包、统计报表和 `skillCategories`
//   ──▶ 调用 `FilterSkillsByCategoryUseCase(...)` 得到初始全量 `filteredSkills`
//   ──▶ 发出 `ResumeState.loaded(...)` 供 `PortfolioShellPage` 渲染界面；
//   用户切换分类时派发 `ResumeEvent.skillFilterChanged(category)`
//   ──▶ 重新调用 `FilterSkillsByCategoryUseCase(...)` 并用 `copyWith` 更新状态。
// - 【对比学习】
//   本文件用事件驱动 `Bloc<ResumeEvent, ResumeState>` 处理每一次动作；同仓的 `fl_app_client_cubit`
//   对应 `ResumeCubit` 直接暴露方法调用，而 `fl_app_client_riverpod` 对应 `@riverpod` 控制器。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

import '../../../domain/usecases/filter_skills_by_category_use_case.dart';
import '../../../domain/usecases/load_resume_overview_use_case.dart';

// 【规则级别】[框架强制] 引入 Freezed 生成文件，绝不能手工修改 `resume_bloc.freezed.dart`。
part 'resume_bloc.freezed.dart';

// 【分区】一、输入事件密封联合类

/// 简历模块全部输入事件的密封联合类型，界面层通过发送这里的事件来表达用户操作意图。
// 【注解】@freezed（来自 `package:freezed_annotation`）：自动生成不可变事件子类、按字段值比较的
//   `==`/`hashCode` 和可读 `toString()`；搭配 Dart 3 的 `sealed` 关键字让编译器检查分支是否遗漏。
@freezed
sealed class ResumeEvent with _$ResumeEvent {
  /// 应用首屏挂载或需要手动重新拉取简历数据时发送的启动事件。
  const factory ResumeEvent.started() = ResumeStarted;

  /// 用户点击技能分类标签时发送的切换事件，传入 `null` 或 `'全部'` 代表恢复显示全部技能。
  const factory ResumeEvent.skillFilterChanged(String? category) =
      ResumeSkillFilterChanged;
}

// 【分区】二、不可变状态密封联合类

/// 简历模块生命周期状态联合类型，明确区分初始态、加载中、数据就绪和显式失败四种互斥形态。
// 【注解】@freezed（来自 `package:freezed_annotation`）：自动生成不可变状态子类与 `copyWith(...)`，
//   让 `flutter_bloc` 在每次 `emit` 时按字段值比对状态，自动跳过内容完全相同的重复重绘。
@freezed
sealed class ResumeState with _$ResumeState {
  /// 状态机刚刚创建完成、尚未开始拉取数据时的初始状态。
  const factory ResumeState.initial() = ResumeInitial;

  /// 正在执行 `LoadResumeOverviewUseCase` 加载首屏简历与统计报表时的加载状态。
  const factory ResumeState.loading() = ResumeLoading;

  /// 首屏数据就绪状态，携带排好序的简历包、统计报表、当前筛选后的技能列表和可选分类列表。
  const factory ResumeState.loaded({
    required ResumeBundleDto bundle,
    required ResumeAnalyticsDto analytics,
    // 【注解】@Default(<SkillDto>[])（来自 `package:freezed_annotation`）：为当前筛选后的技能列表提供默认空列表，
    //   正常加载后由 `FilterSkillsByCategoryUseCase` 计算并写入。
    @Default(<SkillDto>[]) List<SkillDto> filteredSkills,
    // 【注解】@Default(<String>['全部'])（来自 `package:freezed_annotation`）：为分类选项列表提供默认首项 `'全部'`，
    //   正常加载后由 `LoadResumeOverviewUseCase` 填入去重后的完整分类名列表。
    @Default(<String>['全部']) List<String> skillCategories,
    String? selectedCategory,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：为离线演示模式标志提供默认值 `false`，
    //   只有在后端未连接、改用本地演示数据时才传入 `true`。
    @Default(false) bool usingDemoFallback,
    String? notice,
  }) = ResumeLoaded;

  /// 保留的显式失败状态分支，便于在未来需要阻断页面展示的业务场景里呈现错误说明。
  const factory ResumeState.failure(String message) = ResumeFailure;
}

// 【分区】三、纯事件驱动简历状态机

/// 简历与技能统计事件驱动状态机，把用户输入事件转交给领域用例并输出新的不可变状态。
// 【注解】@injectable（来自 `package:injectable`）：注册为每次获取都新建独立实例的工厂依赖；
//   【避坑提醒】每个 `Bloc` 内部都持有需要随页面卸载而关闭的 `StreamController`，绝不能注册为全局单例。
@injectable
class ResumeBloc extends Bloc<ResumeEvent, ResumeState> {
  /// 创建简历状态机并注册两类事件的处理函数，初始状态为 `ResumeState.initial()`。
  ResumeBloc(
    this._loadResumeOverviewUseCase,
    this._filterSkillsByCategoryUseCase,
  ) : super(const ResumeState.initial()) {
    on<ResumeStarted>(_onStarted);
    on<ResumeSkillFilterChanged>(_onSkillFilterChanged);
  }

  /// 首屏简历加载与排序用例，负责拉取快照、整理技能与履历顺序并提取分类列表。
  final LoadResumeOverviewUseCase _loadResumeOverviewUseCase;

  /// 技能分类筛选用例，负责按当前选中分类过滤技能并维持统一排序规则。
  final FilterSkillsByCategoryUseCase _filterSkillsByCategoryUseCase;

  /// 处理首屏启动事件：先发出加载态，再调用两个用例生成排好序的简历总览和初始筛选结果。
  Future<void> _onStarted(
    ResumeStarted event,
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

  /// 处理技能分类切换事件：仅在数据已就绪时调用筛选用例重算 `filteredSkills` 并发出新状态。
  void _onSkillFilterChanged(
    ResumeSkillFilterChanged event,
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
