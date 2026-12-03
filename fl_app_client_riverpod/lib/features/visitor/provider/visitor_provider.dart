// =============================================================================
// 【L1 文件定位】访客留言与项目点赞 Riverpod 控制器（fl_app_client_riverpod/lib/features/visitor/provider/visitor_provider.dart）
// -----------------------------------------------------------------------------
// - 职责：在纯 Riverpod 对照应用中通过 `@Riverpod(keepAlive: true)` 声明 `VisitorNotifier`
//   （自动生成 `visitorProvider`），统一管理公开访客留言墙、面试邀约提交、项目两阶段乐观点赞
//   以及一次性反馈提示文案清理。
// - 上下游联动：
//   * 上游依赖：通过 `ref.read(visitorRepositoryProvider)` 获取原生 DI 提供的 `VisitorRepository`；
//   * 下游消费：`lib/pages/portfolio_shell_page.dart` 使用 `ref.listen(visitorProvider, ...)` 弹出
//     悬浮 `SnackBar`，并用 `ref.watch(visitorProvider)` 将留言与点赞状态同步到共享视图。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../../../providers/data_providers.dart';

// 引入由 Freezed 自动生成的不可变访客状态实现文件。
part 'visitor_provider.freezed.dart';
// 引入由 Riverpod 代码生成器自动生成的 `visitorProvider` 与 `_$VisitorNotifier` 基类。
part 'visitor_provider.g.dart';

/// 访客留言墙、项目点赞字典与表单提交流程的不可变状态快照。
///
/// 【注解】`@freezed`（来自 `package:freezed_annotation`）：自动生成不可变字段、按值比较的相等运算符
/// 以及空安全 `copyWith`，让 Riverpod 仅在状态真正发生变化时才通知下游组件重建。
@freezed
abstract class VisitorState with _$VisitorState {
  /// 构造访客模块不可变状态快照，所有集合与布尔开关均具备安全默认值。
  const factory VisitorState({
    // 【注解】`@Default(<VisitorMessageDto>[])`（来自 `package:freezed_annotation`）：默认空留言列表。
    @Default(<VisitorMessageDto>[]) List<VisitorMessageDto> messages,
    // 【注解】`@Default(<String, ProjectLikeStatsDto>{})`（来自 `package:freezed_annotation`）：
    // 默认空统计映射表，键为项目唯一标识 `slug`，值为该项目对应的点赞和浏览数。
    @Default(<String, ProjectLikeStatsDto>{})
    Map<String, ProjectLikeStatsDto> projectStats,
    // 【注解】`@Default(<String>{})`（来自 `package:freezed_annotation`）：记录当前会话内已经点赞的
    // 项目标识集合，用于高亮爱心状态并防止重复刷赞。
    @Default(<String>{}) Set<String> likedSlugs,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识首屏访客初始化加载是否进行中。
    @Default(false) bool isLoading,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识留言表单是否正在异步提交中。
    @Default(false) bool isSubmitting,
    // 一次性提交结果反馈文案，被 `ref.listen` 弹出提示条后会立即清零。
    String? feedbackMessage,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识当前数据是否处于离线演示模式。
    @Default(false) bool usingDemoFallback,
  }) = _VisitorState;
}

/// 访客互动业务控制器（由生成器按规则去除 `Notifier` 后缀产出 `visitorProvider`）。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：声明为全局常驻控制器，
/// 保障已点赞集合与访客留言列表在路由切换期间完整保留。
@Riverpod(keepAlive: true)
class VisitorNotifier extends _$VisitorNotifier {
  // 【注解】`@override`（Dart 核心内置注解）：准确覆写生成基类的 `build()` 方法，返回干净的初始快照。
  @override
  VisitorState build() => const VisitorState();

  /// 并发拉取公开访客留言与项目点赞统计表，加载完成后一次性更新全量访客状态。
  Future<void> loadInitial() async {
    state = state.copyWith(isLoading: true);
    final result = await ref.read(visitorRepositoryProvider).loadInitialData();
    if (!ref.mounted) return;
    state = state.copyWith(
      messages: result.messages,
      projectStats: result.projectStats,
      isLoading: false,
      usingDemoFallback: result.isDemoMode,
    );
  }

  /// 提交访客留言或面试邀约，拿到后端入库记录或离线演示记录后插入留言墙最顶端。
  Future<void> submitMessage(SubmitVisitorMessageRequest request) async {
    state = state.copyWith(isSubmitting: true, feedbackMessage: null);
    final result = await ref
        .read(visitorRepositoryProvider)
        .submitMessageDetailed(request);
    if (!ref.mounted) return;
    state = state.copyWith(
      messages: <VisitorMessageDto>[result.message, ...state.messages],
      isSubmitting: false,
      usingDemoFallback: result.isDemoMode,
      feedbackMessage: result.feedbackMessage,
    );
  }

  /// 执行两阶段乐观点赞：先零延迟本地加一并点亮爱心，再异步同步服务端权威计数完成校准。
  Future<void> likeProject(String slug) async {
    if (state.likedSlugs.contains(slug)) return;

    final currentStats =
        state.projectStats[slug] ?? ProjectLikeStatsDto(projectSlug: slug);
    final optimisticStats = currentStats.copyWith(
      likeCount: currentStats.likeCount + 1,
    );

    // 第一阶段：立刻写入本地乐观加一结果，让按钮点击得到即时反馈。
    state = state.copyWith(
      projectStats: <String, ProjectLikeStatsDto>{
        ...state.projectStats,
        slug: optimisticStats,
      },
      likedSlugs: <String>{...state.likedSlugs, slug},
    );

    // 第二阶段：后台同步服务端权威数字；若网络离线，仓储会直接返回乐观快照防止数字回跳。
    final reconciledStats = await ref
        .read(visitorRepositoryProvider)
        .likeProject(slug, fallback: optimisticStats);
    if (!ref.mounted) return;
    state = state.copyWith(
      projectStats: <String, ProjectLikeStatsDto>{
        ...state.projectStats,
        slug: reconciledStats,
      },
    );
  }

  /// 清空已被 `ref.listen` 弹出提示条消费掉的一次性反馈文案。
  void clearFeedback() {
    state = state.copyWith(feedbackMessage: null);
  }
}
