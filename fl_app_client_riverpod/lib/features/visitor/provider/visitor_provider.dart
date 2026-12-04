// =============================================================================
// 【文件定位】访客留言与项目点赞 Riverpod 状态控制器（fl_app_client_riverpod/lib/features/visitor/provider/visitor_provider.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（features/visitor/provider/）。
// - 【作用与原理】
//   通过 `@Riverpod(keepAlive: true)` 声明 `VisitorNotifier`（代码生成器去掉 `Notifier` 后缀产出 `visitorProvider`），
//   统一管理公开访客留言列表、各项目点赞与浏览统计、当前会话已点赞项目集合、表单提交过程以及底部提示文案。
//   其中表单校验与提交委托给 `SubmitVisitorInquiryUseCase`，两阶段乐观点赞委托给 `ToggleProjectLikeUseCase`。
// - 【依赖来源】
//   * `visitorRepositoryProvider`：定义于 `lib/providers/data_providers.dart` 的 `visitorRepository(Ref ref)`，
//     负责首屏并发加载公开留言与项目统计；
//   * `submitVisitorInquiryUseCaseProvider`：定义于 `lib/providers/data_providers.dart` 的 `submitVisitorInquiryUseCase(Ref ref)`，
//     内部通过 `ref.watch(visitorRepositoryProvider)` 取得访客仓储，负责输入清理、校验与提交；
//   * `toggleProjectLikeUseCaseProvider`：定义于 `lib/providers/data_providers.dart` 的 `toggleProjectLikeUseCase(Ref ref)`，
//     内部同样依赖 `visitorRepositoryProvider`，负责计算本地乐观加一并与后端对齐真实点赞数。
// - 【调用链路】
//   * 上游调用方：`lib/main.dart`（首帧后调用 `loadInitial`）与 `lib/pages/portfolio_shell_page.dart`
//     （点击点赞、提交留言及清除提示条）；
//   * 下游依赖方：`VisitorRepository`、`SubmitVisitorInquiryUseCase` 与 `ToggleProjectLikeUseCase`；
//   * 结果去向：`PortfolioShellPage` 用 `ref.watch(visitorProvider)` 渲染留言墙与点赞数字，并用
//     `ref.listen(visitorProvider, ...)` 在产生新 `feedbackMessage` 时弹出悬浮提示条。
// - 【数据流向】
//   页面表单/点赞按钮触发 `VisitorNotifier` 方法
//   ──▶ 调用对应的纯 Dart 业务用例完成校验、乐观计算与仓储请求
//   ──▶ 产出新的不可变 `VisitorState` 替换 `state`
//   ──▶ Riverpod 通知 `PortfolioShellPage` 与 `ProjectDetailRouteOverlay` 局部刷新。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../../../providers/data_providers.dart';

// 【规则级别】[框架强制] 引入 Freezed 生成的不可变状态实现文件与 Riverpod 生成的 Provider 文件，严禁手改。
part 'visitor_provider.freezed.dart';
part 'visitor_provider.g.dart';

// 【分区】一、访客模块不可变状态模型

/// 访客留言墙、项目点赞统计表与表单提交过程的不可变状态快照。
// 【注解】@freezed（来自 `package:freezed_annotation`）：自动生成不可变实现类 `_VisitorState`、
//   按字段值比较的 `==`/`hashCode` 以及 `copyWith(...)`，确保只有状态真变化时才通知界面重建。
// 【规则级别】[框架强制] Freezed 3 规定单个构造器的不可变类需写作 `abstract class 类名 with _$类名`。
@freezed
abstract class VisitorState with _$VisitorState {
  /// 创建一个带有安全默认值的访客状态快照。
  const factory VisitorState({
    // 【注解】@Default(<VisitorMessageDto>[])（来自 `package:freezed_annotation`）：初始默认为空留言列表。
    @Default(<VisitorMessageDto>[]) List<VisitorMessageDto> messages,
    // 【注解】@Default(<String, ProjectLikeStatsDto>{})（来自 `package:freezed_annotation`）：
    //   以项目路由标识 `slug` 为键的点赞与浏览量查询表，初始默认为空表。
    @Default(<String, ProjectLikeStatsDto>{})
    Map<String, ProjectLikeStatsDto> projectStats,
    // 【注解】@Default(<String>{})（来自 `package:freezed_annotation`）：记录当前浏览器会话内已经点过赞的
    //   项目 `slug` 集合，既用于高亮爱心图标，也用来防止重复点击刷赞。
    @Default(<String>{}) Set<String> likedSlugs,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记首屏访客初始化数据是否正在加载中。
    @Default(false) bool isLoading,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记留言或邀约表单是否正在提交中。
    @Default(false) bool isSubmitting,
    // 提交成功、离线演示收录或表单校验失败后的一次性中文提示文案；弹出 `SnackBar` 后由 `clearFeedback()` 清空。
    String? feedbackMessage,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记当前访客模块是否处于本地离线演示模式。
    @Default(false) bool usingDemoFallback,
  }) = _VisitorState;
}

// 【分区】二、访客互动业务控制器

/// 访客留言墙与项目点赞状态控制器，代码生成器自动导出为 `visitorProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：设为全局常驻状态，
//   确保在作品列表与项目详情页之间跳转时，已点赞项目集合和新提交的留言不会丢失。
@Riverpod(keepAlive: true)
class VisitorNotifier extends _$VisitorNotifier {
  // 【注解】@override（Dart 内置注解）：覆写生成基类的 `build()`，返回初始空快照。
  @override
  VisitorState build() => const VisitorState();

  /// 并发拉取公开访客留言墙与全部项目的点赞统计，拿到结果后一次性更新状态。
  ///
  /// 【依赖来源】通过 `ref.read(visitorRepositoryProvider)` 按需取出 `data_providers.dart` 缓存的 `VisitorRepository`。
  Future<void> loadInitial() async {
    state = state.copyWith(isLoading: true);
    final result = await ref.read(visitorRepositoryProvider).loadInitialData();
    // 异步返回前先确认当前 Provider 仍存活，避免页面或测试容器已释放后写 `state` 报错。
    if (!ref.mounted) return;
    state = state.copyWith(
      messages: result.messages,
      projectStats: result.projectStats,
      isLoading: false,
      usingDemoFallback: result.isDemoMode,
    );
  }

  /// 校验并提交访客留言或面试邀约：校验不通过时只更新提示语；校验通过后把新留言插到列表最前面。
  ///
  /// 【依赖来源】通过 `ref.read(submitVisitorInquiryUseCaseProvider)` 获取 `data_providers.dart` 缓存的
  /// `SubmitVisitorInquiryUseCase`（内部依赖 `visitorRepositoryProvider`）。
  Future<void> submitMessage(SubmitVisitorMessageRequest request) async {
    state = state.copyWith(isSubmitting: true, feedbackMessage: null);
    final outcome = await ref.read(submitVisitorInquiryUseCaseProvider)(
      request,
    );
    if (!ref.mounted) return;

    // 表单必填项缺失时不会改动留言列表，仅关闭提交中状态并把中文校验提示交给页面弹出提示条。
    if (!outcome.isValid || outcome.submission == null) {
      state = state.copyWith(
        isSubmitting: false,
        feedbackMessage: outcome.feedbackMessage,
      );
      return;
    }

    final submission = outcome.submission!;
    state = state.copyWith(
      messages: <VisitorMessageDto>[submission.message, ...state.messages],
      isSubmitting: false,
      usingDemoFallback: submission.isDemoMode,
      feedbackMessage: outcome.feedbackMessage,
    );
  }

  /// 执行项目两阶段乐观点赞：先在本地立刻把点赞数加一并点亮爱心，再异步同步后端真实点赞数。
  ///
  /// 【依赖来源】通过 `ref.read(toggleProjectLikeUseCaseProvider)` 获取 `data_providers.dart` 缓存的
  /// `ToggleProjectLikeUseCase`（内部依赖 `visitorRepositoryProvider`）。
  Future<void> likeProject(String slug) async {
    // 同一个浏览器会话内已点过赞的项目直接返回，避免重复发请求。
    if (state.likedSlugs.contains(slug)) return;

    final toggleLikeUseCase = ref.read(toggleProjectLikeUseCaseProvider);
    final optimisticStats = toggleLikeUseCase.buildOptimisticStats(
      slug: slug,
      currentStats: state.projectStats,
    );

    // 第一阶段：立刻把本地加一后的乐观统计写进状态并加入已点赞集合，让用户点下瞬间看到变化。
    state = state.copyWith(
      projectStats: <String, ProjectLikeStatsDto>{
        ...state.projectStats,
        slug: optimisticStats,
      },
      likedSlugs: <String>{...state.likedSlugs, slug},
    );

    // 第二阶段：后台调用后端点赞接口对齐真实计数；断网时用例与仓储会原样返回乐观统计，数字不会回退。
    final reconciledStats = await toggleLikeUseCase.syncWithServer(
      slug: slug,
      optimisticStats: optimisticStats,
    );
    if (!ref.mounted) return;
    state = state.copyWith(
      projectStats: <String, ProjectLikeStatsDto>{
        ...state.projectStats,
        slug: reconciledStats,
      },
    );
  }

  /// 清空已经被 `ref.listen` 弹出 `SnackBar` 显示过的一次性提示文案，防止页面重建时重复弹窗。
  void clearFeedback() {
    state = state.copyWith(feedbackMessage: null);
  }
}
