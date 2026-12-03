// =============================================================================
// 【L1 文件定位】简历与技能统计事件驱动状态机（fl_app_client_bloc/lib/features/resume/bloc/resume_bloc.dart）
// -----------------------------------------------------------------------------
// - 职责：在纯 Bloc 对照应用中负责管理首屏简历聚合包、MyBatis 技能聚合统计报表以及
//   「02 技术栈与架构」当前选中的技能分类过滤条件。
// - 分层协作亮点：
//   并发请求后端双接口与断网回退到 `DemoResumeData` 的容错逻辑已经下沉到 `da_pkg_common`
//   的 `ResumeRepository` 中；因此本状态机保持极其精炼，只专注接收不可变事件并产出新的状态快照。
// - 上下游联动：
//   * 上游依赖：通过构造函数接收由 `get_it` 注入的 `ResumeRepository` 单例；
//   * 下游消费：`lib/pages/portfolio_shell_page.dart` 使用 `BlocListener` 监听离线提示并用
//     `BlocBuilder` 渲染主界面，`test/bloc_suite_test.dart` 用 `blocTest` 校验全量状态流转。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 引入由 Freezed 编译器自动生成的不可变事件类与状态类实现文件。
part 'resume_bloc.freezed.dart';

/// 简历模块全部输入事件的密封联合类型，界面层必须通过派发这里的事件来表达用户意图。
///
/// 【注解】`@freezed`（来自 `package:freezed_annotation`）：让代码生成器自动补全不可变字段、
/// 按值比较的相等运算符以及可读的字符串输出，同时配合 `sealed` 关键字让编译器在 `switch` 匹配时
/// 检查是否遗漏了任何事件分支。
@freezed
sealed class ResumeEvent with _$ResumeEvent {
  /// 应用首屏挂载或需要手动刷新简历数据时派发的启动加载事件。
  const factory ResumeEvent.started() = ResumeStarted;

  /// 用户点击技能分类筛选胶囊时派发的切换事件，传入 `null` 代表切回「全部」技能视图。
  const factory ResumeEvent.skillFilterChanged(String? category) =
      ResumeSkillFilterChanged;
}

/// 简历模块生命周期状态联合类型，清晰区分初始空白、加载中、数据就绪和异常失败四种互斥形态。
///
/// 【注解】`@freezed`（来自 `package:freezed_annotation`）：自动生成不可变状态子类与空安全 `copyWith`，
/// 使得 `flutter_bloc` 在发出新状态时能通过值相等判断精准过滤重复刷新。
@freezed
sealed class ResumeState with _$ResumeState {
  /// 状态机刚刚创建完成、尚未开始拉取数据时的初始状态。
  const factory ResumeState.initial() = ResumeInitial;

  /// 正在调用 `ResumeRepository` 并发拉取首屏简历和聚合报表时的加载状态。
  const factory ResumeState.loading() = ResumeLoading;

  /// 首屏数据准备就绪状态，同时携带主简历包、聚合报表、当前筛选分类与离线模式提示信息。
  const factory ResumeState.loaded({
    required ResumeBundleDto bundle,
    required ResumeAnalyticsDto analytics,
    String? selectedCategory,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：为离线降级标志提供编译期默认值 `false`，
    // 调用方只在命中离线演示数据集时才需要显式传入 `true`。
    @Default(false) bool usingDemoFallback,
    String? notice,
  }) = ResumeLoaded;

  /// 保留的显式失败状态分支，便于未来在需要强制阻断展示的业务场景中呈现错误提示。
  const factory ResumeState.failure(String message) = ResumeFailure;
}

/// 简历与技能统计事件驱动状态机，严格遵守「输入事件 -> 异步仓储调用 -> 产出不可变状态」的单向数据流。
///
/// 【注解】`@injectable`（来自 `package:injectable`）：注册为每次获取都新建一个独立实例的工厂依赖；
/// 因为每个 Bloc 内部都持有需要随界面销毁而关闭的 `StreamController`，绝不能注册为全局单例。
@injectable
class ResumeBloc extends Bloc<ResumeEvent, ResumeState> {
  /// 构造简历状态机并注册全部事件处理器，初始状态为 `ResumeState.initial()`。
  ResumeBloc(this._resumeRepository) : super(const ResumeState.initial()) {
    on<ResumeStarted>(_onStarted);
    on<ResumeSkillFilterChanged>(_onSkillFilterChanged);
  }

  /// 纯 Dart 简历数据仓储，内部已封装并发请求与断网平滑降级逻辑。
  final ResumeRepository _resumeRepository;

  /// 响应首屏启动事件：先发出加载态提示顶栏细进度条，再等待仓储返回快照并切换到就绪态。
  Future<void> _onStarted(
    ResumeStarted event,
    Emitter<ResumeState> emit,
  ) async {
    emit(const ResumeState.loading());
    // 直接信任仓储层返回的结构化快照，在线数据与离线演示降级都通过同一条清晰路径汇总成就绪状态。
    final result = await _resumeRepository.loadResumeSnapshot();
    emit(
      ResumeState.loaded(
        bundle: result.bundle,
        analytics: result.analytics,
        usingDemoFallback: result.isDemoMode,
        notice: result.notice,
      ),
    );
  }

  /// 响应技能分类筛选变化：只有在数据已经就绪时，才通过 `copyWith` 生成带有新分类条件的新状态。
  void _onSkillFilterChanged(
    ResumeSkillFilterChanged event,
    Emitter<ResumeState> emit,
  ) {
    final current = state;
    if (current is ResumeLoaded) {
      emit(current.copyWith(selectedCategory: event.category));
    }
  }
}
