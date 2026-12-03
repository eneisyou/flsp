// =============================================================================
// 【L1 文件定位】访客留言与项目点赞纯 Bloc 状态机（fl_app_client_bloc/lib/features/visitor/bloc/visitor_bloc.dart）
// -----------------------------------------------------------------------------
// - 职责：在纯 Bloc 对照应用中以纯事件驱动方式管理公开访客留言墙、面试邀约表单提交、
//   项目点赞实时统计以及一次性轻提示消息，让读者能够与 `fl_app_client_cubit` 中的 `VisitorCubit`
//   做逐行控制变量对比。
// - 核心交互亮点：
//   1) `VisitorEvent.started()`：通过 `VisitorRepository.loadInitialData()` 一次原子化加载留言和点赞表；
//   2) `VisitorEvent.projectLiked(slug)`：先在本地立刻加一并点亮爱心，再异步调用仓储同步后端权威计数；
//   3) `VisitorEvent.messageSubmitted(request)`：提交表单并把服务端入库或本地演示收录的新留言插到顶部；
//   4) `VisitorEvent.feedbackCleared()`：待页面弹出 `SnackBar` 后及时清零提示文案，避免重复弹窗。
// - 上下游联动：
//   * 上游依赖：通过构造函数注入 `VisitorRepository`；
//   * 下游消费：`lib/pages/portfolio_shell_page.dart` 使用 `BlocConsumer<VisitorBloc, VisitorState>`
//     同时处理弹窗提示与界面数据刷新。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 引入由 Freezed 编译器自动生成的不可变事件联合类与访客状态实现文件。
part 'visitor_bloc.freezed.dart';

/// 访客互动模块全部输入事件的密封联合类型，将页面上的每一次加载、留言和点赞都建模为可追踪事件。
///
/// 【注解】`@freezed`（来自 `package:freezed_annotation`）：为四个事件子类自动生成不可变构造器与
/// 深度值相等能力，配合 `sealed` 确保所有事件都能被编译器严格校验。
@freezed
sealed class VisitorEvent with _$VisitorEvent {
  /// 首屏挂载时派发的初始化事件，触发并发拉取公开留言墙与项目点赞统计表。
  const factory VisitorEvent.started() = VisitorStarted;

  /// 用户填完访客留言或面试邀约表单并点击提交按钮时派发的事件。
  const factory VisitorEvent.messageSubmitted(
    SubmitVisitorMessageRequest request,
  ) = VisitorMessageSubmitted;

  /// 用户在作品集列表或项目详情页点击爱心点赞按钮时派发的事件。
  const factory VisitorEvent.projectLiked(String slug) = VisitorProjectLiked;

  /// 页面上的 `BlocConsumer` 完成一次 `SnackBar` 弹窗后派发的清理事件，防止重建时反复弹窗。
  const factory VisitorEvent.feedbackCleared() = VisitorFeedbackCleared;
}

/// 访客留言墙、项目点赞字典与表单提交流程的不可变状态快照。
///
/// 【注解】`@freezed`（来自 `package:freezed_annotation`）：自动生成不可变状态实现和 `copyWith`，
/// 确保每次更新留言列表或单个项目点赞数时都会产出全新快照对象。
@freezed
abstract class VisitorState with _$VisitorState {
  /// 构造访客模块状态快照，所有集合与布尔标志均提供安全默认值以避免空指针判断。
  const factory VisitorState({
    // 【注解】`@Default(<VisitorMessageDto>[])`（来自 `package:freezed_annotation`）：默认使用空留言列表，
    // 等待首屏初始化事件加载远程留言或本地离线种子数据。
    @Default(<VisitorMessageDto>[]) List<VisitorMessageDto> messages,
    // 【注解】`@Default(<String, ProjectLikeStatsDto>{})`（来自 `package:freezed_annotation`）：默认使用空统计字典，
    // 键是项目的唯一标识 `slug`，值是该项目当前的点赞与浏览数据。
    @Default(<String, ProjectLikeStatsDto>{})
    Map<String, ProjectLikeStatsDto> projectStats,
    // 【注解】`@Default(<String>{})`（来自 `package:freezed_annotation`）：记录当前浏览器会话内已经点过赞的
    // 项目标识集合，用来高亮爱心图标并防止连续重复刷赞。
    @Default(<String>{}) Set<String> likedSlugs,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识首屏访客数据是否正在异步加载中。
    @Default(false) bool isLoading,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识留言表单是否正在提交，控制按钮禁用态。
    @Default(false) bool isSubmitting,
    // 存放一次性的提交结果反馈文案，被界面弹窗消费后会立刻被清零。
    String? feedbackMessage,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识当前访客数据是否来自本地离线演示模式。
    @Default(false) bool usingDemoFallback,
  }) = _VisitorState;
}

/// 访客留言墙与项目点赞纯事件驱动状态机，展示如何用 `Bloc` 完整承载表单提交与乐观点赞流程。
///
/// 【注解】`@injectable`（来自 `package:injectable`）：注册为按需创建的独立实例，交由页面根部的
/// `MultiBlocProvider` 负责创建与销毁。
@injectable
class VisitorBloc extends Bloc<VisitorEvent, VisitorState> {
  /// 构造访客状态机并注册四类事件对应的处理函数。
  VisitorBloc(this._visitorRepository) : super(const VisitorState()) {
    on<VisitorStarted>(_onStarted);
    on<VisitorMessageSubmitted>(_onMessageSubmitted);
    on<VisitorProjectLiked>(_onProjectLiked);
    on<VisitorFeedbackCleared>(_onFeedbackCleared);
  }

  /// 纯 Dart 访客数据仓储，统一处理远程接口调用和离线演示兜底。
  final VisitorRepository _visitorRepository;

  /// 处理首屏初始化事件：通过仓储一次性取回公开留言列表与合并后的项目统计表。
  Future<void> _onStarted(
    VisitorStarted event,
    Emitter<VisitorState> emit,
  ) async {
    emit(state.copyWith(isLoading: true));
    final result = await _visitorRepository.loadInitialData();
    emit(
      state.copyWith(
        messages: result.messages,
        projectStats: result.projectStats,
        isLoading: false,
        usingDemoFallback: result.isDemoMode,
      ),
    );
  }

  /// 处理留言表单提交事件：置位提交状态，等待仓储返回新留言与提示语后再插入留言墙最顶端。
  Future<void> _onMessageSubmitted(
    VisitorMessageSubmitted event,
    Emitter<VisitorState> emit,
  ) async {
    emit(state.copyWith(isSubmitting: true, feedbackMessage: null));
    final result = await _visitorRepository.submitMessageDetailed(
      event.request,
    );
    emit(
      state.copyWith(
        messages: <VisitorMessageDto>[result.message, ...state.messages],
        isSubmitting: false,
        usingDemoFallback: result.isDemoMode,
        feedbackMessage: result.feedbackMessage,
      ),
    );
  }

  /// 处理项目点赞事件：先执行零延迟本地乐观加一，再把乐观结果作为断网回退值交给仓储同步后端。
  Future<void> _onProjectLiked(
    VisitorProjectLiked event,
    Emitter<VisitorState> emit,
  ) async {
    final slug = event.slug;
    if (state.likedSlugs.contains(slug)) return;

    final currentStats =
        state.projectStats[slug] ?? ProjectLikeStatsDto(projectSlug: slug);
    final optimisticStats = currentStats.copyWith(
      likeCount: currentStats.likeCount + 1,
    );

    // 第一阶段：不等网络返回，立刻更新点赞数与已赞集合，让点击瞬间获得跟手反馈。
    emit(
      state.copyWith(
        projectStats: <String, ProjectLikeStatsDto>{
          ...state.projectStats,
          slug: optimisticStats,
        },
        likedSlugs: <String>{...state.likedSlugs, slug},
      ),
    );

    // 第二阶段：静默同步服务端权威计数；若后端离线，仓储会原样返还乐观快照以防数字回跳。
    final reconciledStats = await _visitorRepository.likeProject(
      slug,
      fallback: optimisticStats,
    );
    emit(
      state.copyWith(
        projectStats: <String, ProjectLikeStatsDto>{
          ...state.projectStats,
          slug: reconciledStats,
        },
      ),
    );
  }

  /// 处理提示文案清理事件：把一次性 `feedbackMessage` 恢复为 `null`。
  void _onFeedbackCleared(
    VisitorFeedbackCleared event,
    Emitter<VisitorState> emit,
  ) {
    emit(state.copyWith(feedbackMessage: null));
  }
}
