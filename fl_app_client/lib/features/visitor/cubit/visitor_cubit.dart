// =============================================================================
// 【L1 文件定位】访客留言与项目点赞状态管理器（fl_app_client/lib/features/visitor/cubit/visitor_cubit.dart）
// -----------------------------------------------------------------------------
// - 职责：实现**状态管理双对照·方案 B（轻量方法驱动 `Cubit<State>`）**，负责首屏并发拉取
//   公开留言墙与项目点赞统计、提交访客留言/面试邀约，以及执行项目点赞的**乐观更新（Optimistic UI）**。
// - 教学对照（为何访客模块选 `Cubit`，而简历/分身保留 `Bloc`？）：
//   1) `Cubit` 是 `Bloc` 的轻量化父类：省去 `VisitorEvent` 联合类与 `on<Event>` 注册样板，
//      UI 层直接调用 `context.read<VisitorCubit>().likeProject(slug)` 即可内部 `emit(...)`；
//   2) 适合交互路径直接、无需复杂事件流转换（debounce/throttle/restartable）的表单与计数场景；
//   3) 与 `ResumeBloc` 并排阅读，即可清晰把握何时用 `Cubit` 降噪、何时上 `Bloc` 做事件流管控。
// - 上下游引用：
//   * 上游装配：由 `@injectable` 注册进 `lib/di/injection.dart`，在 `lib/main.dart` 的 `MultiBlocProvider` 挂载；
//   * 下游消费：`ProjectsColumnView`（`BlocBuilder` 消费点赞数）、`ScopedProjectDetailView`（详情页点赞按钮）、
//     `VisitorColumnView`（`BlocConsumer` 表单提交 + 列表 + 一次性 SnackBar 反馈）及 `test/resume_bloc_test.dart`；
//   * 对应后端服务：直连 `sp_svc_visitor`（8082）—— `GET /api/v1/visitor/messages`、
//     `POST /api/v1/visitor/messages`、`GET /api/v1/visitor/stats`、`POST /api/v1/visitor/stats/{slug}/like`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 【L4 代码生成边界】`visitor_cubit.freezed.dart` 生成不可变 `_VisitorState`、`copyWith` 与深度值相等。
part 'visitor_cubit.freezed.dart';

/// 访客留言墙、项目点赞统计与表单提交流程的统一状态快照。
///
/// 【注解】`@freezed`：触发 Freezed 3 代码生成（对标 Java `record` / Lombok `@Value + @Builder`），
/// 产出不可变状态类与安全 `copyWith`，保障 `BlocBuilder` / `BlocConsumer` 能通过值相等精准触发重建。[规范]
@freezed
abstract class VisitorState with _$VisitorState {
  const factory VisitorState({
    // 【注解】`@Default(<VisitorMessageDto>[])`：Freezed 编译期默认值注解（对标 Java `@Builder.Default`），默认空留言列表
    @Default(<VisitorMessageDto>[]) List<VisitorMessageDto> messages,
    // 【注解】`@Default(<String, ProjectLikeStatsDto>{})`：默认空映射，键为项目 `slug`、值为点赞与浏览统计 DTO
    @Default(<String, ProjectLikeStatsDto>{})
    Map<String, ProjectLikeStatsDto> projectStats,
    // 【注解】`@Default(<String>{})`：记录当前浏览器会话内已点赞的项目 `slug` 集合，防止重复连点刷赞
    @Default(<String>{}) Set<String> likedSlugs,
    // 【注解】`@Default(false)`：标记首屏并发拉取留言与统计是否进行中
    @Default(false) bool isLoading,
    // 【注解】`@Default(false)`：标记留言/邀约表单是否正在提交，用于置灰按钮并显示 `CircularProgressIndicator`
    @Default(false) bool isSubmitting,
    // 一次性操作反馈消息，由 `VisitorColumnView` 的 `BlocConsumer.listener` 弹出 `SnackBar` 后立刻清零
    String? feedbackMessage,
    // 【注解】`@Default(false)`：标记当前数据是否来自本地离线演示回退模式
    @Default(false) bool usingDemoFallback,
  }) = _VisitorState;
}

/// 访客互动方法驱动 `Cubit`。
///
/// 【注解】`@injectable`：注册为 `get_it` 原型工厂依赖（对标 Spring `@Scope("prototype")`），
/// 每次由 `BlocProvider` 获取独立状态实例并自动注入单例 `FlspApiClient`，防止单例关闭失效。[强制]
@injectable
class VisitorCubit extends Cubit<VisitorState> {
  VisitorCubit(this._apiClient) : super(const VisitorState());

  final FlspApiClient _apiClient;

  /// 并发拉取公开留言墙与全部项目点赞统计。
  ///
  /// 【Dart 3 现代并发技巧】使用 Dart 3 Record 并发扩展 `(future1, future2).wait` 同时发出两个 HTTP 请求，
  /// 保留精确的元组强类型解构 `(messages, statsList)`，比传统 `Future.wait<dynamic>` 更安全且延迟减半！
  Future<void> loadInitial() async {
    emit(state.copyWith(isLoading: true));
    final statsMap = <String, ProjectLikeStatsDto>{
      ...DemoResumeData.initialProjectStats,
    };

    try {
      final (messages, statsList) = await (
        _apiClient.fetchVisitorMessages(),
        _apiClient.fetchProjectStats(),
      ).wait;
      for (final stat in statsList) {
        statsMap[stat.projectSlug] = stat;
      }
      emit(
        state.copyWith(
          messages: messages,
          projectStats: statsMap,
          isLoading: false,
          usingDemoFallback: false,
        ),
      );
    } catch (_) {
      emit(
        state.copyWith(
          messages: DemoResumeData.visitorMessages,
          projectStats: statsMap,
          isLoading: false,
          usingDemoFallback: true,
        ),
      );
    }
  }

  /// 提交访客留言或面试邀约（在线写入 `sp_svc_visitor` PostgreSQL，离线则优雅插入本地演示列表顶部）。
  Future<void> submitMessage(SubmitVisitorMessageRequest request) async {
    emit(state.copyWith(isSubmitting: true, feedbackMessage: null));
    try {
      final created = await _apiClient.submitVisitorMessage(request);
      emit(
        state.copyWith(
          messages: <VisitorMessageDto>[created, ...state.messages],
          isSubmitting: false,
          feedbackMessage: '已成功提交至 sp_svc_visitor，感谢你的留言与邀约！',
        ),
      );
    } catch (_) {
      final localMessage = VisitorMessageDto(
        id: DateTime.now().millisecondsSinceEpoch,
        visitorName: request.visitorName,
        company: request.company,
        role: request.role,
        contact: request.contact,
        messageType: request.messageType,
        content: request.content,
        approved: true,
        createdAt: DateTime.now(),
      );
      emit(
        state.copyWith(
          messages: <VisitorMessageDto>[localMessage, ...state.messages],
          isSubmitting: false,
          usingDemoFallback: true,
          feedbackMessage: '演示模式已收录你的留言（连接后端后将持久化至 PostgreSQL）',
        ),
      );
    }
  }

  /// **乐观更新（Optimistic UI Update）**项目点赞数：
  /// 用户点击爱心瞬间立即 `+1` 点亮状态（零延迟丝滑反馈），后台静默同步 `POST /stats/{slug}/like`，
  /// 待后端返回权威总数后再校准覆盖！
  Future<void> likeProject(String slug) async {
    if (state.likedSlugs.contains(slug)) return;

    final currentStats =
        state.projectStats[slug] ?? ProjectLikeStatsDto(projectSlug: slug);

    // 1. 立即乐观 +1 刷新界面
    final optimisticStats = currentStats.copyWith(
      likeCount: currentStats.likeCount + 1,
    );
    emit(
      state.copyWith(
        projectStats: <String, ProjectLikeStatsDto>{
          ...state.projectStats,
          slug: optimisticStats,
        },
        likedSlugs: <String>{...state.likedSlugs, slug},
      ),
    );

    // 2. 异步同步后端权威计数
    try {
      final remoteStats = await _apiClient.likeProject(slug);
      emit(
        state.copyWith(
          projectStats: <String, ProjectLikeStatsDto>{
            ...state.projectStats,
            slug: remoteStats,
          },
        ),
      );
    } catch (_) {
      // 后端离线时保留本地乐观计数，避免回滚破坏离线演示体验
    }
  }

  /// 消费完一次性 Toast 提示后清空 `feedbackMessage`，防止页面重建时重复弹出 `SnackBar`。
  void clearFeedback() {
    emit(state.copyWith(feedbackMessage: null));
  }
}
