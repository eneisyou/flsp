// =============================================================================
// 【L1 文件定位】访客留言与项目点赞方法驱动 Cubit（fl_app_client_cubit/lib/features/visitor/cubit/visitor_cubit.dart）
// -----------------------------------------------------------------------------
// - 职责：在纯 Cubit 对照应用中通过语义化方法直接管理公开访客留言墙、面试邀约提交、
//   项目乐观点赞与一次性反馈提示清零，所有网络通信与断网回退细节全部委托给 `VisitorRepository`。
// - 教学对照要点：
//   与 `fl_app_client_bloc` 中的 `VisitorBloc` 逐行对照，可以看到两者发出的状态序列一模一样，
//   但本文件省掉了 `VisitorEvent` 联合类与构造器中的四个 `on<Event>` 处理器注册，代码更加紧凑直观。
// - 上下游联动：
//   * 上游依赖：通过构造函数接收 `VisitorRepository` 单例；
//   * 下游消费：`lib/pages/portfolio_shell_page.dart` 使用 `BlocConsumer<VisitorCubit, VisitorState>`
//     处理 `SnackBar` 弹窗与界面渲染。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 引入由 Freezed 编译器自动生成的不可变访客状态实现文件。
part 'visitor_cubit.freezed.dart';

/// 访客留言墙、项目点赞字典与表单提交流程的不可变状态快照。
///
/// 【注解】`@freezed`（来自 `package:freezed_annotation`）：自动生成不可变字段、按值相等比较和
/// `copyWith` 方法，确保状态更新可预测且界面只在实际内容变化时才重建。
@freezed
abstract class VisitorState with _$VisitorState {
  /// 构造访客模块状态快照，所有列表、字典与布尔开关均具备安全默认值。
  const factory VisitorState({
    // 【注解】`@Default(<VisitorMessageDto>[])`（来自 `package:freezed_annotation`）：默认空留言列表。
    @Default(<VisitorMessageDto>[]) List<VisitorMessageDto> messages,
    // 【注解】`@Default(<String, ProjectLikeStatsDto>{})`（来自 `package:freezed_annotation`）：
    // 默认空映射表，以项目唯一标识 `slug` 为键存储点赞数与浏览量。
    @Default(<String, ProjectLikeStatsDto>{})
    Map<String, ProjectLikeStatsDto> projectStats,
    // 【注解】`@Default(<String>{})`（来自 `package:freezed_annotation`）：记录本次会话中已经点过赞的
    // 项目标识集合，用来高亮按钮并避免重复连点。
    @Default(<String>{}) Set<String> likedSlugs,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识首屏初始化加载是否进行中。
    @Default(false) bool isLoading,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识留言表单是否正在提交。
    @Default(false) bool isSubmitting,
    // 存放一次性的操作回执文案，被界面弹窗展示后立刻清零。
    String? feedbackMessage,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识当前是否命中了离线演示模式。
    @Default(false) bool usingDemoFallback,
  }) = _VisitorState;
}

/// 访客留言墙与项目点赞方法驱动状态管理器。
///
/// 【注解】`@injectable`（来自 `package:injectable`）：注册为按需创建的独立实例，交由根部
/// `MultiBlocProvider` 统一托管生命周期。
@injectable
class VisitorCubit extends Cubit<VisitorState> {
  /// 构造访客 Cubit，以空初始快照启动。
  VisitorCubit(this._visitorRepository) : super(const VisitorState());

  /// 纯 Dart 访客数据仓储，负责与后端访客微服务交互并在断网时无缝切换离线演示数据。
  final VisitorRepository _visitorRepository;

  /// 并发拉取公开访客留言与项目点赞统计，一次性更新整个访客模块初始快照。
  Future<void> loadInitial() async {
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

  /// 提交访客留言或面试邀约，拿到服务端入库记录或离线演示记录后立刻插到留言墙最前面。
  Future<void> submitMessage(SubmitVisitorMessageRequest request) async {
    emit(state.copyWith(isSubmitting: true, feedbackMessage: null));
    final result = await _visitorRepository.submitMessageDetailed(request);
    emit(
      state.copyWith(
        messages: <VisitorMessageDto>[result.message, ...state.messages],
        isSubmitting: false,
        usingDemoFallback: result.isDemoMode,
        feedbackMessage: result.feedbackMessage,
      ),
    );
  }

  /// 对指定项目执行两阶段乐观点赞：先瞬间加一并点亮爱心，再异步向仓储同步后端权威总数。
  Future<void> likeProject(String slug) async {
    if (state.likedSlugs.contains(slug)) return;

    final currentStats =
        state.projectStats[slug] ?? ProjectLikeStatsDto(projectSlug: slug);
    final optimisticStats = currentStats.copyWith(
      likeCount: currentStats.likeCount + 1,
    );

    // 第一阶段：立刻发出本地乐观加一后的状态，消除点击后的网络等待卡顿感。
    emit(
      state.copyWith(
        projectStats: <String, ProjectLikeStatsDto>{
          ...state.projectStats,
          slug: optimisticStats,
        },
        likedSlugs: <String>{...state.likedSlugs, slug},
      ),
    );

    // 第二阶段：请求后端权威点赞计数，网络断开时仓储会稳妥返还乐观快照防止数字回退。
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

  /// 在页面弹出反馈提示条后清空 `feedbackMessage`，防止组件重建时再次弹出同一条消息。
  void clearFeedback() {
    emit(state.copyWith(feedbackMessage: null));
  }
}
