// =============================================================================
// 【文件定位】访客留言与项目点赞纯 Bloc 状态机（fl_app_client_bloc/lib/features/visitor/bloc/visitor_bloc.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（features/visitor/bloc/）。
// - 【作用与原理】
//   以纯事件驱动方式管理公开访客留言墙、面试邀约表单提交、项目点赞实时统计和一次性底部提示语：
//   1. 首屏加载直接通过 `VisitorRepository.loadInitialData()` 取回公开留言和项目点赞表；
//   2. 提交留言时委托 `SubmitVisitorInquiryUseCase` 先做空白清理与必填项校验，校验失败直接返回提示，
//      校验通过后再把新留言插到列表最前面；
//   3. 给项目点赞时委托 `ToggleProjectLikeUseCase` 先算出本地加一数值立刻刷新界面，再异步同步后端计数；
//   4. 页面弹出一次 `SnackBar` 后立刻发送 `VisitorEvent.feedbackCleared()` 清空提示，避免页面重绘时重复弹窗。
// - 【依赖来源】
//   * `_visitorRepository`（类型 `VisitorRepository` 定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`）：
//     在 `lib/di/injection.dart` 中由 `DataDependencyModule.visitorRepository` 注册为 `get_it` 懒加载单例；
//   * `_submitVisitorInquiryUseCase`（类型定义于 `lib/domain/usecases/submit_visitor_inquiry_use_case.dart`）：
//     标注 `@injectable`，由 `lib/di/injection.config.dart` 自动装配后注入本类；
//   * `_toggleProjectLikeUseCase`（类型定义于 `lib/domain/usecases/toggle_project_like_use_case.dart`）：
//     标注 `@injectable`，由 `lib/di/injection.config.dart` 自动装配后注入本类。
// - 【调用链路】
//   * 上游调用方：`lib/main.dart` 的 `MultiBlocProvider` 在启动时创建本类并派发 `VisitorEvent.started()`；
//     `lib/pages/portfolio_shell_page.dart` 使用 `BlocConsumer<VisitorBloc, VisitorState>` 监听提示并刷新界面；
//   * 下游依赖方：`VisitorRepository`、`SubmitVisitorInquiryUseCase` 与 `ToggleProjectLikeUseCase`。
// - 【数据流向】
//   用户输入留言或点击点赞 ──▶ 界面派发 `VisitorEvent`
//   ──▶ `VisitorBloc` 调用对应领域用例做校验或本地加一计算，再访问 `VisitorRepository`
//   ──▶ 产出新的不可变 `VisitorState` ──▶ `BlocConsumer` 刷新留言墙/点赞数并在需要时弹出提示条。
// - 【对比学习】
//   本文件展示如何用纯事件 `Bloc` 处理表单提交和乐观点赞；可与 `fl_app_client_cubit` 中的 `VisitorCubit`
//   对照阅读，观察显式事件建模与直接方法调用在代码结构上的差异。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

import '../../../domain/usecases/submit_visitor_inquiry_use_case.dart';
import '../../../domain/usecases/toggle_project_like_use_case.dart';

// 【规则级别】[框架强制] 引入 Freezed 自动生成文件，绝不能手工编辑 `visitor_bloc.freezed.dart`。
part 'visitor_bloc.freezed.dart';

// 【分区】一、输入事件密封联合类

/// 访客互动模块全部输入事件的密封联合类型，把首屏加载、提交留言、点赞项目和清除提示都表达为明确事件。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为四个事件子类自动生成不可变构造器与值相等判断，
//   搭配 `sealed` 在编译期确保所有事件分支都得到处理。
@freezed
sealed class VisitorEvent with _$VisitorEvent {
  /// 首屏挂载时派发的初始化事件，触发加载公开留言墙与全部项目的点赞统计。
  const factory VisitorEvent.started() = VisitorStarted;

  /// 用户提交访客留言或面试邀约表单时派发的事件。
  const factory VisitorEvent.messageSubmitted(
    SubmitVisitorMessageRequest request,
  ) = VisitorMessageSubmitted;

  /// 用户在作品列表或项目详情页点击爱心点赞按钮时派发的事件。
  const factory VisitorEvent.projectLiked(String slug) = VisitorProjectLiked;

  /// 页面弹出一次 `SnackBar` 后派发的清理事件，用来把 `feedbackMessage` 重置为 `null`。
  const factory VisitorEvent.feedbackCleared() = VisitorFeedbackCleared;
}

// 【分区】二、不可变状态数据类

/// 访客留言墙、项目点赞统计表和表单提交流程的不可变状态快照。
// 【注解】@freezed（来自 `package:freezed_annotation`）：自动生成不可变状态实现类和 `copyWith(...)`，
//   保证每次更新留言列表、点赞表或提示语时都会产出全新快照对象。
@freezed
abstract class VisitorState with _$VisitorState {
  /// 构造访客模块状态快照，所有集合和布尔标志均设置明确默认值。
  const factory VisitorState({
    // 【注解】@Default(<VisitorMessageDto>[])（来自 `package:freezed_annotation`）：默认空留言列表，
    //   等待首屏初始化事件加载远程公开留言或本地演示留言。
    @Default(<VisitorMessageDto>[]) List<VisitorMessageDto> messages,
    // 【注解】@Default(<String, ProjectLikeStatsDto>{})（来自 `package:freezed_annotation`）：默认空统计表，
    //   键是项目的路由标识 `slug`，值是该项目的点赞数与浏览量对象。
    @Default(<String, ProjectLikeStatsDto>{})
    Map<String, ProjectLikeStatsDto> projectStats,
    // 【注解】@Default(<String>{})（来自 `package:freezed_annotation`）：记录当前浏览器会话内已经点过赞的
    //   项目标识集合，用于点亮爱心图标并防止同一会话连续重复点赞。
    @Default(<String>{}) Set<String> likedSlugs,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标识首屏访客数据是否正在加载中。
    @Default(false) bool isLoading,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标识留言表单是否正在提交，用于禁用提交按钮。
    @Default(false) bool isSubmitting,
    // 存放一次性的中文提示文案（包括表单校验提醒和提交结果回执），被页面弹窗消费后会立即清空。
    String? feedbackMessage,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标识当前访客数据是否来自本地离线演示模式。
    @Default(false) bool usingDemoFallback,
  }) = _VisitorState;
}

// 【分区】三、访客互动事件驱动状态机

/// 访客留言墙与项目点赞纯事件驱动状态机。
// 【注解】@injectable（来自 `package:injectable`）：注册为每次获取都新建独立实例的工厂依赖，
//   由 `lib/main.dart` 中的 `MultiBlocProvider` 创建并在应用卸载时自动关闭。
@injectable
class VisitorBloc extends Bloc<VisitorEvent, VisitorState> {
  /// 创建访客状态机并注册四类事件的处理函数。
  VisitorBloc(
    this._visitorRepository,
    this._submitVisitorInquiryUseCase,
    this._toggleProjectLikeUseCase,
  ) : super(const VisitorState()) {
    on<VisitorStarted>(_onStarted);
    on<VisitorMessageSubmitted>(_onMessageSubmitted);
    on<VisitorProjectLiked>(_onProjectLiked);
    on<VisitorFeedbackCleared>(_onFeedbackCleared);
  }

  /// 访客互动数据仓储，此处专门用于首屏一次性拉取公开留言墙与合并后的项目统计表。
  final VisitorRepository _visitorRepository;

  /// 访客留言与面试邀约提交用例，负责空白清理、必填项校验、类型规范化与提交执行。
  final SubmitVisitorInquiryUseCase _submitVisitorInquiryUseCase;

  /// 项目点赞用例，负责计算本地先加一快照并与后端同步最终计数。
  final ToggleProjectLikeUseCase _toggleProjectLikeUseCase;

  /// 处理首屏初始化事件：通过仓储一次性拉取公开留言列表和项目统计表。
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

  /// 处理留言表单提交事件：先交由用例做校验与提交；校验失败只更新提示语，校验通过则把新留言插到顶部。
  Future<void> _onMessageSubmitted(
    VisitorMessageSubmitted event,
    Emitter<VisitorState> emit,
  ) async {
    emit(state.copyWith(isSubmitting: true, feedbackMessage: null));
    final outcome = await _submitVisitorInquiryUseCase(event.request);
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

  /// 处理项目点赞事件：第一阶段立即发出本地加一结果让界面变亮，第二阶段再异步与后端对齐计数。
  Future<void> _onProjectLiked(
    VisitorProjectLiked event,
    Emitter<VisitorState> emit,
  ) async {
    final slug = event.slug;
    // 同一次浏览会话内已经点过赞的项目不再重复加一。
    if (state.likedSlugs.contains(slug)) return;

    final optimisticStats = _toggleProjectLikeUseCase.buildOptimisticStats(
      slug: slug,
      currentStats: state.projectStats,
    );

    // 第一阶段：不等网络响应，立刻刷新本地计数并把该项目加入已赞集合。
    emit(
      state.copyWith(
        projectStats: <String, ProjectLikeStatsDto>{
          ...state.projectStats,
          slug: optimisticStats,
        },
        likedSlugs: <String>{...state.likedSlugs, slug},
      ),
    );

    // 第二阶段：静默把点赞发给后端同步；若后端离线，用例会通过仓储原样返还 `optimisticStats`，避免数字回跳。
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

  /// 处理提示语清理事件：把已经弹出过的一次性 `feedbackMessage` 恢复为 `null`。
  void _onFeedbackCleared(
    VisitorFeedbackCleared event,
    Emitter<VisitorState> emit,
  ) {
    emit(state.copyWith(feedbackMessage: null));
  }
}
