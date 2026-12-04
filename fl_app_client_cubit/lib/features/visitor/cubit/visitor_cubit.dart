// =============================================================================
// 【文件定位】访客留言与项目点赞方法驱动状态管理器（fl_app_client_cubit/lib/features/visitor/cubit/visitor_cubit.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（features/visitor/cubit/），管理留言墙、点赞状态与表单反馈。
// - 【作用与原理】
//   统一管理访客模块的全部交互状态，并将具体业务规则委托给数据仓储和两个领域用例：
//   1. `loadInitial()`：调用 `VisitorRepository.loadInitialData()` 并发加载公开留言墙与项目点赞统计；
//   2. `submitMessage(...)`：调用 `SubmitVisitorInquiryUseCase` 先做空白清理与必填校验；如果校验失败，
//      只把中文错误提示放进 `feedbackMessage` 而不往列表插脏数据；校验通过才把新留言插到列表最前面；
//   3. `likeProject(...)`：利用 `ToggleProjectLikeUseCase` 先算出本地加一结果立刻刷新页面，再异步请求后端对齐最终数字；
//   4. `clearFeedback()`：在界面弹出底部提示条后把 `feedbackMessage` 重置为 `null`，避免重复弹窗。
// - 【依赖来源】
//   * 构造器参数 `_visitorRepository`（类型 `VisitorRepository` 定义于
//     `da_pkg_common/lib/src/repository/visitor_repository.dart`）：
//     - 由 `lib/di/injection.dart` 中的 `DataDependencyModule.visitorRepository(FlspApiClient)` 创建并注册为 `@lazySingleton`；
//   * 构造器参数 `_submitVisitorInquiryUseCase`（类型 `SubmitVisitorInquiryUseCase` 定义于
//     `lib/domain/usecases/submit_visitor_inquiry_use_case.dart`）：
//     - 标有 `@injectable`，由 `lib/di/injection.config.dart` 自动注入 `VisitorRepository` 后创建并传给本类；
//   * 构造器参数 `_toggleProjectLikeUseCase`（类型 `ToggleProjectLikeUseCase` 定义于
//     `lib/domain/usecases/toggle_project_like_use_case.dart`）：
//     - 标有 `@injectable`，同样由 `lib/di/injection.config.dart` 自动组装并注入本类；
//   * 本类自身标有 `@injectable`，在 `lib/main.dart` 的 `MultiBlocProvider` 中通过 `getIt<VisitorCubit>()` 创建。
// - 【调用链路】
//   * 上游调用方：`lib/main.dart` 启动时调用 `loadInitial()`；`PortfolioShellPage` 和 `ProjectDetailRouteOverlay`
//     在用户提交留言、点赞项目或弹完提示条时直接调用 `submitMessage`、`likeProject`、`clearFeedback`；
//   * 下游依赖方：`VisitorRepository`、`SubmitVisitorInquiryUseCase` 与 `ToggleProjectLikeUseCase`。
// - 【数据流向】
//   表单提交 ──▶ `isSubmitting = true` ──▶ `SubmitVisitorInquiryUseCase(request)`
//   ──▶ 校验失败：发出 `isSubmitting = false` + 错误 `feedbackMessage`（留言列表不变）
//   ──▶ 校验通过：把 `submission.message` 插到 `messages` 首位并设置成功 `feedbackMessage`
//   ──▶ `PortfolioShellPage` 的 `BlocConsumer` 弹出 `SnackBar` 后调用 `clearFeedback()` 清空提示。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/features/visitor/bloc/visitor_bloc.dart` 相比，两者的状态模型与用例调用顺序完全一致，
//   只是 Cubit 用四个直接可调用的方法取代了四个 Event 子类和 `on<Event>` 处理器。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

import '../../../domain/usecases/submit_visitor_inquiry_use_case.dart';
import '../../../domain/usecases/toggle_project_like_use_case.dart';

// 【规则级别】[框架强制] 严禁手动编辑下面这行引入的自动生成文件；增删状态字段后需运行 `dart run build_runner build`。
part 'visitor_cubit.freezed.dart';

// 【分区】访客模块不可变状态定义

/// 访客留言墙、项目点赞统计表与表单提交过程的不可变状态快照。
// 【注解】@freezed（来自 `package:freezed_annotation`）：自动生成不可变实现类 `_VisitorState`、
//   按字段值比较的 `==`/`hashCode` 与空安全 `copyWith`，确保界面只在实际数据改变时才重绘。
@freezed
abstract class VisitorState with _$VisitorState {
  /// 构造访客模块状态快照，所有集合和开关字段均设有安全的初始默认值。
  const factory VisitorState({
    // 【注解】@Default(<VisitorMessageDto>[])（来自 `package:freezed_annotation`）：初始公开留言列表默认为空列表。
    @Default(<VisitorMessageDto>[]) List<VisitorMessageDto> messages,
    // 【注解】@Default(<String, ProjectLikeStatsDto>{})（来自 `package:freezed_annotation`）：
    //   以项目路由标识 `slug` 为键记录各项目的点赞数与浏览量，初始默认为空 Map。
    @Default(<String, ProjectLikeStatsDto>{})
    Map<String, ProjectLikeStatsDto> projectStats,
    // 【注解】@Default(<String>{})（来自 `package:freezed_annotation`）：记录当前浏览器会话里已经点过赞的项目标识，
    //   既用来让点赞图标保持高亮，也用来拦截同一项目的重复连点。
    @Default(<String>{}) Set<String> likedSlugs,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记首屏访客数据是否正在加载中。
    @Default(false) bool isLoading,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记留言或面试邀约表单是否正在提交中。
    @Default(false) bool isSubmitting,
    // 一次性中文反馈提示（例如校验失败提醒或提交成功回执），由界面弹出提示条后立刻清回 `null`。
    String? feedbackMessage,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记当前是否处于后端未连接时的本地演示模式。
    @Default(false) bool usingDemoFallback,
  }) = _VisitorState;
}

// 【分区】访客模块方法驱动状态管理器实现

/// 访客留言墙与项目点赞的方法驱动状态管理器。
// 【注解】@injectable（来自 `package:injectable`）：注册为每次从容器获取都新建实例的工厂对象，
//   生命周期交给根部 `MultiBlocProvider` 自动管理。
@injectable
class VisitorCubit extends Cubit<VisitorState> {
  /// 通过构造器注入访客仓储与两个领域用例，以空的 `const VisitorState()` 作为起始状态。
  VisitorCubit(
    this._visitorRepository,
    this._submitVisitorInquiryUseCase,
    this._toggleProjectLikeUseCase,
  ) : super(const VisitorState());

  /// 访客数据仓储，负责首屏并发加载公开留言墙与项目点赞统计。
  final VisitorRepository _visitorRepository;

  /// 负责清理表单空白、校验必填字段并提交留言或面试邀约的业务用例。
  final SubmitVisitorInquiryUseCase _submitVisitorInquiryUseCase;

  /// 负责计算本地加一乐观数值并与后端同步最新点赞数的业务用例。
  final ToggleProjectLikeUseCase _toggleProjectLikeUseCase;

  /// 并发拉取公开访客留言列表与项目点赞统计表，初始化整个访客模块状态。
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

  /// 校验并提交一条访客留言或面试邀约；校验失败时仅发出中文提醒，校验通过则把新留言插到列表最前面。
  ///
  /// 【避坑提醒】开始提交前必须先把旧的 `feedbackMessage` 清成 `null`，
  /// 否则如果用户连续两次触发完全相同的校验错误文案，`BlocConsumer.listenWhen` 会因为前后文案相同而不再弹窗。
  Future<void> submitMessage(SubmitVisitorMessageRequest request) async {
    emit(state.copyWith(isSubmitting: true, feedbackMessage: null));
    final outcome = await _submitVisitorInquiryUseCase(request);
    if (!outcome.isValid || outcome.submission == null) {
      emit(
        state.copyWith(
          isSubmitting: false,
          feedbackMessage: outcome.feedbackMessage,
        ),
      );
      return;
    }

    final submission = outcome.submission!;
    emit(
      state.copyWith(
        messages: <VisitorMessageDto>[submission.message, ...state.messages],
        isSubmitting: false,
        usingDemoFallback: submission.isDemoMode,
        feedbackMessage: outcome.feedbackMessage,
      ),
    );
  }

  /// 对指定项目执行两阶段乐观点赞：先在本地立刻加一并点亮图标，再异步请求后端对齐真实计数。
  Future<void> likeProject(String slug) async {
    // 同一项目在当前会话内已经点过赞时直接返回，防止重复刷赞。
    if (state.likedSlugs.contains(slug)) return;

    final optimisticStats = _toggleProjectLikeUseCase.buildOptimisticStats(
      slug: slug,
      currentStats: state.projectStats,
    );

    // 第一阶段：立刻把本地加一后的数字和已点赞标记发给页面，让按钮和计数零延迟响应。
    emit(
      state.copyWith(
        projectStats: <String, ProjectLikeStatsDto>{
          ...state.projectStats,
          slug: optimisticStats,
        },
        likedSlugs: <String>{...state.likedSlugs, slug},
      ),
    );

    // 第二阶段：向后端同步最新点赞数；如果后端离线，用例会通过仓储原样返回本地乐观快照。
    final reconciledStats = await _toggleProjectLikeUseCase.syncWithServer(
      slug: slug,
      optimisticStats: optimisticStats,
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

  /// 在界面弹出底部提示条之后把 `feedbackMessage` 清回 `null`，防止组件重建时再次弹出旧提示。
  void clearFeedback() {
    emit(state.copyWith(feedbackMessage: null));
  }
}
