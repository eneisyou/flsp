// =============================================================================
// 【文件定位】访客留言与项目点赞 Riverpod 状态控制器（fl_app_client_riverpod/lib/features/visitor/provider/visitor_provider.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（`features/visitor/provider/`）。
// - 【作用与原理】
//   本文件通过 `@freezed` 定义不可变状态快照 `VisitorState`，并通过 `@Riverpod(keepAlive: true)` 声明
//   `VisitorNotifier`（代码生成器去掉 `Notifier` 后缀导出为 `visitorProvider`），统一管理公开访客留言墙、
//   按 `slug` 索引的项目点赞与浏览统计、当前会话已赞集合、加载/提交中标志以及一次性底部提示文案。
//   其中输入校验与提交委托给 `SubmitVisitorInquiryUseCase`，两阶段乐观点赞委托给 `ToggleProjectLikeUseCase`。
// - 【依赖来源与调用链路】
//   * 上游依赖：`fl_app_client_riverpod/lib/providers/data_providers.dart` 中的 `visitorRepositoryProvider`、
//     `submitVisitorInquiryUseCaseProvider` 与 `toggleProjectLikeUseCaseProvider`；
//   * 调用方：
//     - `fl_app_client_riverpod/lib/main.dart`（首帧后调用 `loadInitial()`）；
//     - `fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart`（读取状态、触发提交/点赞并监听 `feedbackMessage` 弹提示条）；
//     - `fl_app_client_riverpod/test/riverpod_suite_test.dart`（纯 `ProviderContainer` 单元测试）。
// - 【数据流向】
//   页面表单/点赞按钮调用 `VisitorNotifier` 方法 ──▶ 执行纯 Dart 业务用例完成校验、乐观计算与仓储请求
//   ──▶ 产出新的不可变 `VisitorState` 替换 `state` ──▶ Riverpod 通知 `PortfolioShellPage` 与 `ProjectDetailRouteOverlay` 局部刷新。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `VisitorMessageDto`、`ProjectLikeStatsDto` 与 `SubmitVisitorMessageRequest`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Freezed 3 注解库，提供 `@freezed` 与 `@Default(...)` 用于生成不可变状态快照类。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入 Riverpod 代码生成注解库，提供 `@Riverpod(keepAlive: true)`。
import 'package:riverpod_annotation/riverpod_annotation.dart';

// 引入全局依赖与业务用例 Provider（`visitorRepositoryProvider`、`submitVisitorInquiryUseCaseProvider`、`toggleProjectLikeUseCaseProvider`）。
import '../../../providers/data_providers.dart';

// 【规则级别】《框架强制》 引入 `freezed` 与 `riverpod_generator` 自动生成的代码文件，严禁手动修改。
part 'visitor_provider.freezed.dart';
part 'visitor_provider.g.dart';

// 【分区】一、访客模块不可变状态模型

/// 访客留言墙、项目点赞统计表与表单提交过程的不可变状态快照。
// 【注解】@freezed（来自 `package:freezed_annotation`）：
// - 实际效果：由 `build_runner` 在 `visitor_provider.freezed.dart` 中自动生成私有实现类 `_VisitorState`、
//   按字段值比较的 `==` / `hashCode`、带哨兵值区分「未传 vs 显式传 null」的 `copyWith(...)` 以及 `toString()`；
// - 等效写法：不使用代码生成时需手写全部 `final` 字段、`==`、`hashCode`、支持置空的 `copyWith` 与 `toString`（约 120+ 行样板）；
// - 选用理由：彻底杜绝漏改某个字段导致 `==` 比较失真，且与 `fl_app_client_bloc` / `fl_app_client_cubit` 保持一致的不可变模型写法。
// 【规则级别】《框架强制》 Freezed 3 要求单构造器不可变类写作 `abstract class 类名 with _$类名`。
@freezed
abstract class VisitorState with _$VisitorState {
  /// 创建一个带有安全默认值的访客状态快照。
  const factory VisitorState({
    // 【注解】@Default(<VisitorMessageDto>[])（来自 `package:freezed_annotation`）：
    // - 实际效果：让生成器在工厂构造器未传入 `messages` 时默认赋值为空常量列表，同时保持字段非空；
    // - 等效写法：手写不可变类时等效于 `this.messages = const <VisitorMessageDto>[]`（因 Freezed 工厂签名不允许直接写默认参数，故通过 `@Default` 声明）；
    // - 选用理由：允许用 `const VisitorState()` 一键创建安全初始状态。
    // 当前公开展示的访客留言与面试邀约列表（按时间倒序），来自 `VisitorRepository.loadInitialData()` 或新增提交。
    @Default(<VisitorMessageDto>[]) List<VisitorMessageDto> messages,
    // 【注解】@Default(<String, ProjectLikeStatsDto>{})（来自 `package:freezed_annotation`）：未传时默认为空映射表，等效于手写默认常量 `{}`。
    // 按项目 `slug` 建立索引的实时点赞数与浏览量映射表，供作品集列表与详情页共用。
    @Default(<String, ProjectLikeStatsDto>{})
    Map<String, ProjectLikeStatsDto> projectStats,
    // 【注解】@Default(<String>{})（来自 `package:freezed_annotation`）：未传时默认为空集合，等效于手写默认常量 `{}`。
    // 当前浏览器会话内已经点过赞的项目 `slug` 集合，用于点亮爱心图标并阻止同会话重复点赞。
    @Default(<String>{}) Set<String> likedSlugs,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：未传时默认为 `false`，等效于手写 `this.isLoading = false`。
    // 标记首屏访客留言与点赞统计是否正在并发加载中。
    @Default(false) bool isLoading,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：未传时默认为 `false`。
    // 标记访客留言/面试邀约表单是否正在提交中（为 `true` 时禁用提交按钮并显示加载圈）。
    @Default(false) bool isSubmitting,
    // 表单校验失败、成功保存或离线演示收录后的一次性中文提示文案；弹出 `SnackBar` 后由 `clearFeedback()` 置回 `null`。
    String? feedbackMessage,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：未传时默认为 `false`。
    // 标记当前访客模块是否处于本地离线演示模式。
    @Default(false) bool usingDemoFallback,
  }) = _VisitorState;
}

// 【分区】二、访客互动业务控制器

/// 访客留言墙与项目点赞状态控制器，代码生成器自动导出为 `visitorProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：生成全局常驻的 `NotifierProvider`（`visitorProvider`），在作品列表与项目详情页之间跳转时保留已点赞集合与新提交留言；
// - 等效写法：等效于手写 `class VisitorNotifier extends Notifier<VisitorState>` + `NotifierProvider<VisitorNotifier, VisitorState>(VisitorNotifier.new)`；
// - 选用理由：兼顾零样板代码生成与跨路由状态保活。
@Riverpod(keepAlive: true)
class VisitorNotifier extends _$VisitorNotifier {
  // 【注解】@override（Dart 内置常量注解）：覆写生成基类的 `build()`，返回全默认值的初始空快照；无等效替代注解。
  @override
  VisitorState build() => const VisitorState();

  /// 并发拉取公开访客留言墙与全部项目的点赞统计，拿到结果后一次性更新状态（由 `lib/main.dart` 首帧回调触发）。
  ///
  /// 【依赖来源】通过 `ref.read(visitorRepositoryProvider)` 按需读取 `data_providers.dart` 缓存的 `VisitorRepository`。
  Future<void> loadInitial() async {
    state = state.copyWith(isLoading: true);
    final result = await ref.read(visitorRepositoryProvider).loadInitialData();
    // 异步返回前先确认当前 Provider 仍存活，避免页面或测试容器已销毁后再写 `state` 触发异常。
    if (!ref.mounted) return;
    state = state.copyWith(
      messages: result.messages,
      projectStats: result.projectStats,
      isLoading: false,
      usingDemoFallback: result.isDemoMode,
    );
  }

  /// 校验并提交访客留言或面试邀约：校验不通过时只更新提示语不改列表；校验通过后把新留言插到列表最顶端。
  ///
  /// 【依赖来源】通过 `ref.read(submitVisitorInquiryUseCaseProvider)` 获取 `data_providers.dart` 缓存的 `SubmitVisitorInquiryUseCase`。
  Future<void> submitMessage(
    // 表单组装的原始提交请求对象，来自 `PortfolioShellPage` 转发的 `VisitorSectionView.onSubmitMessage` 回调。
    SubmitVisitorMessageRequest request,
  ) async {
    // 进入提交态并先清空旧提示，确保连续提交相同结果时仍能触发 `ref.listen` 弹出新提示条。
    state = state.copyWith(isSubmitting: true, feedbackMessage: null);
    final outcome = await ref.read(submitVisitorInquiryUseCaseProvider)(
      request,
    );
    if (!ref.mounted) return;

    // 表单必填项缺失时不会改动留言列表，仅关闭提交中状态并写入中文校验提示语。
    if (!outcome.isValid || outcome.submission == null) {
      state = state.copyWith(
        isSubmitting: false,
        feedbackMessage: outcome.feedbackMessage,
      );
      return;
    }

    // 校验通过并提交成功后，将最新留言插到不可变列表首位，并更新演示标志与反馈提示语。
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
  /// 【依赖来源】通过 `ref.read(toggleProjectLikeUseCaseProvider)` 获取 `data_providers.dart` 缓存的 `ToggleProjectLikeUseCase`。
  Future<void> likeProject(
    // 被点赞项目的 URL 唯一标识（如 `'flsp-monorepo'`），来自 `ProjectsSectionView` 或 `ScopedProjectDetailView` 点击回调。
    String slug,
  ) async {
    // 同一浏览器会话内已点过赞的项目直接短路返回，防止重复点击刷赞。
    if (state.likedSlugs.contains(slug)) return;

    final toggleLikeUseCase = ref.read(toggleProjectLikeUseCaseProvider);
    final optimisticStats = toggleLikeUseCase.buildOptimisticStats(
      slug: slug,
      currentStats: state.projectStats,
    );

    // 第一阶段：立刻把本地加一后的乐观统计写入状态并加入 `likedSlugs`，让用户点击瞬间看到反馈。
    state = state.copyWith(
      projectStats: <String, ProjectLikeStatsDto>{
        ...state.projectStats,
        slug: optimisticStats,
      },
      likedSlugs: <String>{...state.likedSlugs, slug},
    );

    // 第二阶段：后台调用后端点赞接口对齐真实计数；断网时用例与仓储会原样返回 `optimisticStats`，数字不会回退。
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

  /// 清空已被 `PortfolioShellPage` 的 `ref.listen` 弹出 `SnackBar` 显示过的一次性提示文案，防止后续重建重复弹窗。
  void clearFeedback() {
    state = state.copyWith(feedbackMessage: null);
  }
}
