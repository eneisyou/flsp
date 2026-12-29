// =============================================================================
// 【文件定位】访客留言与项目点赞方法驱动状态管理器（fl_app_client_cubit/lib/features/visitor/cubit/visitor_cubit.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（lib/features/visitor/cubit/），管理公开留言墙、
//   项目点赞统计表、会话已点赞集合、提交加载态与一次性提示反馈。
// - 【作用与原理】
//   对外直接暴露四个公开方法，并将数据清洗、校验和两阶段点赞规则下沉到数据仓储与领域用例：
//   1. `loadInitial()`：调用 `VisitorRepository.loadInitialData()` 并行加载公开留言墙与项目点赞统计；
//   2. `submitMessage(...)`：先清旧提示并打开 `isSubmitting`，再交由 `SubmitVisitorInquiryUseCase` 执行
//      非空校验与提交；校验失败仅发出中文提示而不污染列表，校验通过才把新留言插到 `messages` 首位；
//   3. `likeProject(...)`：防同一会话重复点赞，随后调用 `ToggleProjectLikeUseCase` 先本地加一立即
//      刷新界面，再异步同步后端对齐权威点赞数；
//   4. `clearFeedback()`：在界面 `BlocConsumer` 弹出 `SnackBar` 后立刻清空 `feedbackMessage`，防止重复弹窗。
// - 【依赖来源】
//   * `_visitorRepository`（`da_pkg_common/lib/src/repository/visitor_repository.dart`）：
//     由 `fl_app_client_cubit/lib/di/injection.dart` 注册为 `@lazySingleton` 并由 `injection.config.dart` 自动注入；
//   * `_submitVisitorInquiryUseCase`（`fl_app_client_cubit/lib/domain/usecases/submit_visitor_inquiry_use_case.dart`）：
//     标有 `@injectable`，由 `injection.config.dart` 自动组装并注入；
//   * `_toggleProjectLikeUseCase`（`fl_app_client_cubit/lib/domain/usecases/toggle_project_like_use_case.dart`）：
//     标有 `@injectable`，由 `injection.config.dart` 自动组装并注入；
//   * 本类自身标有 `@injectable`，在 `fl_app_client_cubit/lib/main.dart` 的 `MultiBlocProvider` 中解析并启动 `..loadInitial()`。
// - 【调用链路】
//   * 上游调用方：`fl_app_client_cubit/lib/main.dart` 启动时调用 `loadInitial()`；
//     `fl_app_client_cubit/lib/pages/portfolio_shell_page.dart` 中的 `PortfolioShellPage` 与
//     `ProjectDetailRouteOverlay` 在用户提交表单、点赞项目与消费提示条后直接调用对应方法；
//   * 下游依赖方：`VisitorRepository`、`SubmitVisitorInquiryUseCase` 与 `ToggleProjectLikeUseCase`。
// - 【数据流向】
//   用户提交表单 ──▶ `submitMessage(request)` ──▶ `emit(isSubmitting: true, feedbackMessage: null)`
//   ──▶ `SubmitVisitorInquiryUseCase(request)`
//   ──▶ 失败：`emit(isSubmitting: false, feedbackMessage: 中文提示)`（列表不变）
//   ──▶ 成功：`emit(messages: [新留言, ...旧留言], isSubmitting: false, feedbackMessage: 确认文案)`
//   ──▶ `PortfolioShellPage` 的 `BlocConsumer` 弹出 `SnackBar` 后调用 `clearFeedback()` 复位提示。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/features/visitor/bloc/visitor_bloc.dart` 相比，两者的状态结构、
//   用例协作与两阶段乐观更新完全一致，仅以四个公开方法替代了四个 Event 子类与 `on<Event>` 处理器。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），提供 `VisitorRepository`、
// `VisitorMessageDto`、`ProjectLikeStatsDto` 与 `SubmitVisitorMessageRequest`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 `flutter_bloc` 包，提供方法驱动状态基类 `Cubit<State>`。
import 'package:flutter_bloc/flutter_bloc.dart';
// 引入 `freezed_annotation` 包，提供 `@freezed` 与 `@Default` 不可变状态声明注解。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入 `injectable` 包，提供 `@injectable` 注解把本 Cubit 注册到 `get_it` 容器。
import 'package:injectable/injectable.dart';

// 引入访客留言与面试邀约提交用例（`fl_app_client_cubit/lib/domain/usecases/submit_visitor_inquiry_use_case.dart`）。
import '../../../domain/usecases/submit_visitor_inquiry_use_case.dart';
// 引入项目乐观点赞与远端同步用例（`fl_app_client_cubit/lib/domain/usecases/toggle_project_like_use_case.dart`）。
import '../../../domain/usecases/toggle_project_like_use_case.dart';

// 【规则级别】《框架强制》引入由 `freezed` 生成的不可变状态实现文件；严禁手动编辑该文件，
// 增删下方 `VisitorState` 字段后需在 `fl_app_client_cubit/` 运行 `dart run build_runner build`。
part 'visitor_cubit.freezed.dart';

// 【分区】访客模块不可变状态定义

/// 访客留言墙、项目点赞统计表、会话已点赞集合与表单提交过程的不可变状态快照。
// 【注解】@freezed（来自 `package:freezed_annotation`）：
//   1. 实际效果：由 `freezed` 在 `visitor_cubit.freezed.dart` 中生成不可变实现类 `_VisitorState`、
//      集合深比较 `==`/`hashCode`、`toString()` 与空安全 `copyWith(...)`；
//   2. 等效写法：手写不可变状态类并手动比较 `List`/`Map`/`Set` 内容相等与编写 `copyWith`；
//   3. 选择原因：状态里同时包含 `List`、`Map`、`Set` 三种集合，`freezed` 自动深比较能可靠避免无效重绘，
//      且空安全 `copyWith(feedbackMessage: null)` 支持显式把可空字段重置为 `null`。
@freezed
abstract class VisitorState with _$VisitorState {
  /// 构造访客模块状态快照；所有集合和布尔开关字段均通过 `@Default` 提供安全的空初值。
  const factory VisitorState({
    // 【注解】@Default(<VisitorMessageDto>[])（来自 `package:freezed_annotation`）：
    //   1. 实际效果：未传参时默认初始化为空的只读留言列表；
    //   2. 等效写法：普通构造器参数 `List<VisitorMessageDto> messages = const []`；
    //   3. 选择原因：`freezed` 工厂构造器通过 `@Default` 声明默认值；
    // 字段含义与来源：公开留言墙按时间倒序排列的留言列表，初始来自 `loadInitial()`，新提交由 `submitMessage()` 置顶插入。
    @Default(<VisitorMessageDto>[]) List<VisitorMessageDto> messages,
    // 【注解】@Default(<String, ProjectLikeStatsDto>{})（来自 `package:freezed_annotation`）：
    //   1. 实际效果：未传参时默认初始化为空 Map；
    //   2. 等效写法：普通构造器参数 `Map<String, ProjectLikeStatsDto> projectStats = const {}`；
    //   3. 选择原因：`freezed` 工厂构造器统一用 `@Default` 指定默认空集合；
    // 字段含义与来源：以项目路由标识 `slug` 为键的点赞与浏览统计映射表，来自 `loadInitial()` 与 `likeProject()`。
    @Default(<String, ProjectLikeStatsDto>{})
    Map<String, ProjectLikeStatsDto> projectStats,
    // 【注解】@Default(<String>{})（来自 `package:freezed_annotation`）：
    //   1. 实际效果：未传参时默认初始化为空 Set；
    //   2. 等效写法：普通构造器参数 `Set<String> likedSlugs = const {}`；
    //   3. 选择原因：`freezed` 工厂构造器默认集合声明规范；
    // 字段含义与来源：当前浏览器会话中已点过赞的项目 `slug` 集合，用于保持点赞图标高亮并拦截重复点赞。
    @Default(<String>{}) Set<String> likedSlugs,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：
    //   1. 实际效果：未传参时默认非加载状态 `false`；
    //   2. 等效写法：普通构造器默认参数 `bool isLoading = false`；
    //   3. 选择原因：符合 `freezed` 工厂默认值声明语法；
    // 字段含义与来源：首屏并发拉取留言与点赞统计时的加载中开关，由 `loadInitial()` 控制起止。
    @Default(false) bool isLoading,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：
    //   1. 实际效果：未传参时默认非提交状态 `false`；
    //   2. 等效写法：普通构造器默认参数 `bool isSubmitting = false`；
    //   3. 选择原因：符合 `freezed` 工厂默认值声明语法；
    // 字段含义与来源：表单提交中的禁用/转圈开关，由 `submitMessage()` 控制起止并透传给 `PortfolioShellView`。
    @Default(false) bool isSubmitting,
    // 一次性中文反馈提示文案（如校验错误或提交成功回执）；无提示或已被弹窗消费后为 `null`。
    String? feedbackMessage,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：
    //   1. 实际效果：未传参时默认非离线模式 `false`；
    //   2. 等效写法：普通构造器默认参数 `bool usingDemoFallback = false`；
    //   3. 选择原因：符合 `freezed` 工厂默认值声明语法；
    // 字段含义与来源：标识当前访客数据或最近一次提交是否走了本地离线降级快照。
    @Default(false) bool usingDemoFallback,
  }) = _VisitorState;
}

// 【分区】访客模块方法驱动状态管理器实现

/// 访客留言墙与项目点赞的方法驱动状态管理器，对外暴露 `loadInitial`、`submitMessage`、`likeProject`、`clearFeedback`。
// 【注解】@injectable（来自 `package:injectable`）：
//   1. 实际效果：注册为工厂依赖，每次调用 `getIt<VisitorCubit>()` 创建全新实例，并自动注入仓储与两个用例；
//   2. 等效写法：`@Injectable()` 或手写 `getIt.registerFactory(() => VisitorCubit(getIt(), getIt(), getIt()))`；
//   3. 选择原因：Cubit 的状态流生命周期由 `MultiBlocProvider` 托管（销毁时调用 `close()`），必须使用工厂而非单例。
@injectable
class VisitorCubit extends Cubit<VisitorState> {
  /// 通过构造器注入访客仓储与两个领域用例，以默认空快照 `const VisitorState()` 启动。
  VisitorCubit(
    // 访客数据仓储；运行期由 `getIt` 注入单例，测试期由测试代码传入模拟仓储。
    this._visitorRepository,
    // 访客留言清洗、校验与提交用例；运行期由 `getIt` 自动注入，测试期由测试代码包装模拟仓储传入。
    this._submitVisitorInquiryUseCase,
    // 项目两阶段乐观点赞与后端同步用例；运行期由 `getIt` 自动注入，测试期由测试代码包装模拟仓储传入。
    this._toggleProjectLikeUseCase,
  ) : super(const VisitorState());

  /// 访客数据仓储实例，负责首屏并发拉取公开留言墙与项目点赞统计表。
  final VisitorRepository _visitorRepository;

  /// 访客留言提交用例，负责清理空白、校验称呼/正文必填、归一化类型并提交仓储。
  final SubmitVisitorInquiryUseCase _submitVisitorInquiryUseCase;

  /// 项目乐观点赞用例，负责本地加一乐观计算以及向后端同步最终权威点赞数。
  final ToggleProjectLikeUseCase _toggleProjectLikeUseCase;

  /// 并发拉取公开访客留言列表与项目点赞统计表，初始化访客模块的首屏状态。
  Future<void> loadInitial() async {
    // 开启首屏加载中标志，保留其余既有字段不变。
    emit(state.copyWith(isLoading: true));
    // 并行请求后端公开留言列表和全量项目点赞统计（后端离线时由仓储返回本地演示数据）。
    final result = await _visitorRepository.loadInitialData();
    // 写入拉取结果并关闭加载中标志，同步记录是否处于离线演示模式。
    emit(
      state.copyWith(
        messages: result.messages,
        projectStats: result.projectStats,
        isLoading: false,
        usingDemoFallback: result.isDemoMode,
      ),
    );
  }

  /// 校验并提交一条访客留言或面试邀约；校验失败时仅发出中文提醒，校验通过则把新留言置顶插入列表。
  ///
  /// 【避坑提醒】开始提交前必须先把旧的 `feedbackMessage` 重置为 `null`：
  /// 如果用户连续两次提交都触发相同的校验提示文案，没有先置空就会导致前后状态字符串相同，
  /// 使 `PortfolioShellPage` 中 `BlocConsumer.listenWhen` 判定未变化从而漏弹 `SnackBar`。
  Future<void> submitMessage(
    // 用户在联系/留言表单中填写的原始请求数据，由 `PortfolioShellPage` 回调传入。
    SubmitVisitorMessageRequest request,
  ) async {
    // 第一阶段：进入提交中状态禁用重复提交，同时清空旧反馈文案确保本次新反馈必定能触发弹窗监听。
    emit(state.copyWith(isSubmitting: true, feedbackMessage: null));
    // 委托用例完成空白清理、必填校验与（通过后的）仓储提交。
    final outcome = await _submitVisitorInquiryUseCase(request);
    // 若本地前置校验未通过（或未产生提交结果），仅关闭提交态并展示错误反馈，不改动现有留言列表。
    if (!outcome.isValid || outcome.submission == null) {
      emit(
        state.copyWith(
          isSubmitting: false,
          feedbackMessage: outcome.feedbackMessage,
        ),
      );
      return;
    }

    // 提取已确认非空的仓储提交结果，读取新建留言实体与离线降级标志。
    final submission = outcome.submission!;
    // 第二阶段：用新不可变列表把新留言插在现有留言墙最前面，关闭提交态并写入确认提示文案。
    emit(
      state.copyWith(
        messages: <VisitorMessageDto>[submission.message, ...state.messages],
        isSubmitting: false,
        usingDemoFallback: submission.isDemoMode,
        feedbackMessage: outcome.feedbackMessage,
      ),
    );
  }

  /// 对指定项目执行两阶段乐观点赞：先在本地立刻加一并点亮点赞图标，再异步请求后端对齐真实计数。
  Future<void> likeProject(
    // 目标项目的唯一路由标识（如 `'flsp-monorepo'`），由作品卡片或项目详情页点赞按钮回调传入。
    String slug,
  ) async {
    // 若当前浏览器会话已经给该项目点过赞，直接返回以防止重复连点刷赞。
    if (state.likedSlugs.contains(slug)) return;

    // 委托用例基于当前内存统计表计算点赞数加一后的本地乐观快照。
    final optimisticStats = _toggleProjectLikeUseCase.buildOptimisticStats(
      slug: slug,
      currentStats: state.projectStats,
    );

    // 第一阶段：立即用新的不可变 Map 和 Set 更新界面，让点赞数和按钮高亮零延迟反馈。
    emit(
      state.copyWith(
        projectStats: <String, ProjectLikeStatsDto>{
          ...state.projectStats,
          slug: optimisticStats,
        },
        likedSlugs: <String>{...state.likedSlugs, slug},
      ),
    );

    // 第二阶段：向后端异步发送点赞请求并取得服务端最新计数（后端离线时仓储原样返还 `optimisticStats`）。
    final reconciledStats = await _toggleProjectLikeUseCase.syncWithServer(
      slug: slug,
      optimisticStats: optimisticStats,
    );
    // 用后端对齐后的最终统计结果覆盖该项目的条目（保留其他项目可能同时产生的并发更新）。
    emit(
      state.copyWith(
        projectStats: <String, ProjectLikeStatsDto>{
          ...state.projectStats,
          slug: reconciledStats,
        },
      ),
    );
  }

  /// 在界面弹出底部 `SnackBar` 后把 `feedbackMessage` 清回 `null`，防止组件重建时重复弹出旧提示。
  void clearFeedback() {
    // 发出仅将 `feedbackMessage` 置空的新状态快照。
    emit(state.copyWith(feedbackMessage: null));
  }
}
