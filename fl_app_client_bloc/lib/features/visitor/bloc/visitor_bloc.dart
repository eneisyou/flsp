// =============================================================================
// 【文件定位】访客留言与项目点赞纯 Bloc 状态机（fl_app_client_bloc/lib/features/visitor/bloc/visitor_bloc.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（`features/visitor/bloc/`）。
// - 【作用与原理】
//   以纯事件驱动方式管理公开访客留言墙、面试邀约表单提交、项目点赞实时统计和一次性底部提示语：
//   1. `VisitorStarted`：通过 `VisitorRepository.loadInitialData()` 并发拉取公开留言与合并后的项目统计表；
//   2. `VisitorMessageSubmitted`：委托 `SubmitVisitorInquiryUseCase` 执行清理与校验，校验失败仅写提示语，通过则插到列表首位；
//   3. `VisitorProjectLiked`：委托 `ToggleProjectLikeUseCase` 第一阶段立刻本地加一点亮爱心，第二阶段异步校准后端计数；
//   4. `VisitorFeedbackCleared`：在页面 `BlocConsumer.listener` 弹出一次 `SnackBar` 后清零提示文案防止重复弹窗。
// - 【依赖来源与调用链路】
//   * 构造器依赖：`VisitorRepository`（`@lazySingleton`）、`SubmitVisitorInquiryUseCase`（`@injectable`）、
//     `ToggleProjectLikeUseCase`（`@injectable`），由 `fl_app_client_bloc/lib/di/injection.config.dart` 自动装配；
//   * 上游挂载与订阅：`fl_app_client_bloc/lib/main.dart` 与 `fl_app_client_bloc/lib/pages/portfolio_shell_page.dart`；
//   * 单测覆盖：`fl_app_client_bloc/test/bloc_suite_test.dart`。
// - 【数据流向】
//   用户交互 ──▶ 页面派发 `VisitorEvent` ──▶ `VisitorBloc` 调用领域用例与仓储 ──▶ 发射不可变 `VisitorState`
//   ──▶ `BlocConsumer<VisitorBloc, VisitorState>` 刷新界面并在产生新 `feedbackMessage` 时弹出提示条。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `VisitorRepository`、`VisitorMessageDto`、`ProjectLikeStatsDto` 与 `SubmitVisitorMessageRequest`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Bloc 9 核心库，获取 `Bloc<Event, State>` 与 `Emitter`。
import 'package:flutter_bloc/flutter_bloc.dart';
// 引入 Freezed 3 注解库，获取 `@freezed` 与 `@Default(...)`。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入依赖注入注解库，使用 `@injectable` 将状态机注册为工厂依赖。
import 'package:injectable/injectable.dart';

// 引入访客提交与项目点赞两个领域用例。
import '../../../domain/usecases/submit_visitor_inquiry_use_case.dart';
import '../../../domain/usecases/toggle_project_like_use_case.dart';

// 【规则级别】《框架强制》 引入 `freezed` 自动生成文件，严禁手工编辑 `visitor_bloc.freezed.dart`。
part 'visitor_bloc.freezed.dart';

// 【分区】一、输入事件密封联合类

/// 访客互动模块全部输入事件的密封联合类型，将首屏加载、提交留言、点赞项目和清除提示建模为显式事件对象。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为四个事件子类生成不可变构造器与按值比较的 `==`/`hashCode`；
// 搭配 Dart 3 `sealed class` 在编译期保证穷尽性检查，等效于手写 4 个 `Equatable` 子类。
@freezed
sealed class VisitorEvent with _$VisitorEvent {
  /// 首屏挂载时派发的初始化事件，触发并发加载公开留言墙与全部项目的点赞统计。
  const factory VisitorEvent.started() = VisitorStarted;

  /// 用户提交访客留言或面试邀约表单时派发的事件。
  const factory VisitorEvent.messageSubmitted(
    // 表单收集到的原始访客留言请求对象，来自 `VisitorSectionView.onSubmitMessage` 回调。
    SubmitVisitorMessageRequest request,
  ) = VisitorMessageSubmitted;

  /// 用户在作品列表或项目详情页点击爱心点赞按钮时派发的事件。
  const factory VisitorEvent.projectLiked(
    // 被点赞项目的 URL 唯一标识（如 `'flsp-monorepo'`），来自列表行或详情页点击回调。
    String slug,
  ) = VisitorProjectLiked;

  /// 页面 `BlocConsumer.listener` 弹出一次 `SnackBar` 后立即派发的清理事件，用于把 `feedbackMessage` 置回 `null`。
  const factory VisitorEvent.feedbackCleared() = VisitorFeedbackCleared;
}

// 【分区】二、不可变状态数据类

/// 访客留言墙、项目点赞统计表和表单提交流程的不可变状态快照。
// 【注解】@freezed（来自 `package:freezed_annotation`）：生成不可变实现类 `_VisitorState`、`==`/`hashCode` 与支持显式置空的 `copyWith(...)`；
// 遵循 Freezed 3 规范写作 `abstract class VisitorState with _$VisitorState`。
@freezed
abstract class VisitorState with _$VisitorState {
  /// 构造访客模块状态快照，所有集合和布尔标志均设置明确默认值。
  const factory VisitorState({
    // 【注解】@Default(<VisitorMessageDto>[])（来自 `package:freezed_annotation`）：默认空留言列表（等效手写默认常量 `[]`）。
    @Default(<VisitorMessageDto>[]) List<VisitorMessageDto> messages,
    // 【注解】@Default(<String, ProjectLikeStatsDto>{})（来自 `package:freezed_annotation`）：按项目 `slug` 索引的实时点赞/浏览统计表，默认空表。
    @Default(<String, ProjectLikeStatsDto>{})
    Map<String, ProjectLikeStatsDto> projectStats,
    // 【注解】@Default(<String>{})（来自 `package:freezed_annotation`）：当前会话已点赞项目 `slug` 集合，默认空集合，既高亮爱心又防重复刷赞。
    @Default(<String>{}) Set<String> likedSlugs,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记首屏访客数据是否正在加载中，默认 `false`。
    @Default(false) bool isLoading,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记留言表单是否正在提交中，用于禁用提交按钮并显示加载圈。
    @Default(false) bool isSubmitting,
    // 存放一次性中文提示文案（表单校验提醒或提交回执），被页面弹窗消费后由 `VisitorFeedbackCleared` 重置为 `null`。
    String? feedbackMessage,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记当前访客数据是否处于本地离线演示模式。
    @Default(false) bool usingDemoFallback,
  }) = _VisitorState;
}

// 【分区】三、访客互动事件驱动状态机

/// 访客留言墙与项目点赞纯事件驱动状态机。
// 【注解】@injectable（来自 `package:injectable`）：注册为每次取用新建实例的工厂依赖（等效于 `@Injectable()`）；
// 因 Bloc 内部持有随 `MultiBlocProvider` 关闭的流控制器，严禁改为单例。
@injectable
class VisitorBloc extends Bloc<VisitorEvent, VisitorState> {
  /// 创建访客状态机并注册四类事件处理器，初始状态为全默认值的 `const VisitorState()`。
  VisitorBloc(
    // 访客互动数据仓储，专用于首屏一次性拉取公开留言墙与合并后的项目统计表。
    this._visitorRepository,
    // 访客留言清理、校验与提交用例，生产环境由 `get_it` 自动注入。
    this._submitVisitorInquiryUseCase,
    // 项目两阶段乐观点赞用例，生产环境由 `get_it` 自动注入。
    this._toggleProjectLikeUseCase,
  ) : super(const VisitorState()) {
    on<VisitorStarted>(_onStarted);
    on<VisitorMessageSubmitted>(_onMessageSubmitted);
    on<VisitorProjectLiked>(_onProjectLiked);
    on<VisitorFeedbackCleared>(_onFeedbackCleared);
  }

  /// 访客互动数据仓储，用于首屏一次性拉取公开留言墙与合并后的项目统计表。
  final VisitorRepository _visitorRepository;

  /// 访客留言与面试邀约提交用例，负责空白清理、必填项校验、类型规范化与提交执行。
  final SubmitVisitorInquiryUseCase _submitVisitorInquiryUseCase;

  /// 项目点赞用例，负责计算本地先加一快照并与后端同步最终计数。
  final ToggleProjectLikeUseCase _toggleProjectLikeUseCase;

  /// 处理首屏初始化事件：通过仓储一次性拉取公开留言列表和项目统计表。
  Future<void> _onStarted(
    // 启动事件实例（来自 `main.dart` 的 `..add(const VisitorEvent.started())`）。
    VisitorStarted event,
    // Bloc 9 状态发射器。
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

  /// 处理留言表单提交事件：先交由用例做校验与提交；校验失败仅写提示语不改列表，通过则将新留言插到顶部。
  Future<void> _onMessageSubmitted(
    // 留言提交事件实例，携带 `event.request`（来自 `PortfolioShellPage` 转发的表单回调）。
    VisitorMessageSubmitted event,
    // Bloc 9 状态发射器。
    Emitter<VisitorState> emit,
  ) async {
    // 先置提交态并清空旧提示语，保证即使连续两次校验失败文案相同也能再次触发 `listenWhen`。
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

  /// 处理项目点赞事件：第一阶段立即发出本地加一结果点亮爱心，第二阶段再异步与后端对齐真实计数。
  Future<void> _onProjectLiked(
    // 项目点赞事件实例，携带被点赞项目的 `event.slug`。
    VisitorProjectLiked event,
    // Bloc 9 状态发射器。
    Emitter<VisitorState> emit,
  ) async {
    final slug = event.slug;
    // 同一次浏览器会话内已经点过赞的项目直接返回，防止重复刷赞。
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

    // 第二阶段：静默把点赞发给后端同步；若后端离线，仓储原样返还 `optimisticStats`，避免数字回跳。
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

  /// 处理提示语清理事件：把已经被 `SnackBar` 消费过的一次性 `feedbackMessage` 恢复为 `null`。
  void _onFeedbackCleared(
    // 清理提示事件实例（来自 `PortfolioShellPage` 的 `BlocConsumer.listener`）。
    VisitorFeedbackCleared event,
    // Bloc 9 状态发射器。
    Emitter<VisitorState> emit,
  ) {
    emit(state.copyWith(feedbackMessage: null));
  }
}
