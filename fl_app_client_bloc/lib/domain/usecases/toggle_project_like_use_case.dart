// =============================================================================
// 【文件定位】项目点赞业务用例（fl_app_client_bloc/lib/domain/usecases/toggle_project_like_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（`domain/usecases/`），纯 Dart 实现，负责项目点赞的本地先加一与后端计数校准。
// - 【作用与原理】
//   将点赞交互明确拆成两个阶段：
//   1. `buildOptimisticStats(...)`：同步读取当前内存统计表把点赞数加一（尚无条目时从 0 加到 1），立刻交给 `VisitorBloc` 刷新界面；
//   2. `syncWithServer(...)`：异步把请求发往 `VisitorRepository.likeProject(...)` 与后端对齐真实总数；
//      若后端离线不可达，仓储原样返还本地 `optimisticStats`，避免刚刚增加的数字回退闪烁。
// - 【依赖来源与调用链路】
//   * 构造器依赖：`VisitorRepository`（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`），
//     由 `fl_app_client_bloc/lib/di/injection.dart` 注册为 `@lazySingleton` 并经 `injection.config.dart` 自动注入本类；
//   * 上游调用方：`fl_app_client_bloc/lib/features/visitor/bloc/visitor_bloc.dart` 中的 `VisitorBloc._onProjectLiked`；
//   * 单测覆盖：`fl_app_client_bloc/test/usecases_test.dart` 与 `fl_app_client_bloc/test/bloc_suite_test.dart`。
// - 【数据流向】
//   `VisitorBloc` 收到 `VisitorEvent.projectLiked(slug)` ──▶ `buildOptimisticStats` 立刻更新本地计数
//   ──▶ `syncWithServer` 同步后端真实计数 ──▶ 更新 `VisitorState.projectStats[slug]`。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `VisitorRepository` 与不可变统计模型 `ProjectLikeStatsDto`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入依赖注入注解库，使用 `@injectable` 注册用例工厂。
import 'package:injectable/injectable.dart';

// 【分区】项目点赞用例实现类

/// 处理项目点赞「本地立刻加一 + 后端异步校准」两阶段流程的纯 Dart 业务用例。
// 【注解】@injectable（来自 `package:injectable`）：在 `lib/di/injection.config.dart` 注册为工厂依赖（等效于 `@Injectable()`），
// 供 `VisitorBloc` 自动构造注入。
@injectable
class ToggleProjectLikeUseCase {
  /// 创建项目点赞用例实例，通过构造器接收 `VisitorRepository`。
  const ToggleProjectLikeUseCase(
    // 访客与项目统计数据仓储实例，生产环境由 `get_it` 注入，测试环境由 Mock 传入。
    this._visitorRepository,
  );

  /// 访客与项目统计数据仓储，负责调用后端点赞接口并在断网时原样返回本地备用统计。
  final VisitorRepository _visitorRepository;

  /// 第一阶段同步计算：根据当前统计表计算指定项目点赞加一后的本地乐观快照；若尚无记录则从 0 起步加到 1。
  ProjectLikeStatsDto buildOptimisticStats({
    // 被点赞项目的 URL 唯一标识（如 `'flsp-monorepo'`），来自 `VisitorProjectLiked.slug`。
    required String slug,
    // 当前内存中的全部项目统计映射表，来自 `VisitorBloc.state.projectStats`。
    required Map<String, ProjectLikeStatsDto> currentStats,
  }) {
    final current =
        currentStats[slug] ?? ProjectLikeStatsDto(projectSlug: slug);
    return current.copyWith(likeCount: current.likeCount + 1);
  }

  /// 第二阶段异步校准：将本次点赞请求同步到后端，断网时把 `optimisticStats` 作为兜底返回值保留下来。
  Future<ProjectLikeStatsDto> syncWithServer({
    // 被点赞项目的 URL 唯一标识，来自 `VisitorProjectLiked.slug`。
    required String slug,
    // 第一阶段算出的本地加一统计快照，后端不可达时由仓储原样返回避免计数回跳。
    required ProjectLikeStatsDto optimisticStats,
  }) {
    return _visitorRepository.likeProject(slug, fallback: optimisticStats);
  }
}
