// =============================================================================
// 【文件定位】项目两阶段乐观点赞业务用例（fl_app_client_riverpod/lib/domain/usecases/toggle_project_like_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（`domain/usecases/`），纯 Dart 实现，零界面组件依赖。
// - 【作用与原理】
//   将「点击点赞按钮后界面立即计数加一」与「后台异步同步后端真实数字」拆成两个清晰方法：
//   1. `buildOptimisticStats(...)`：同步读取当前内存中的统计表并算出点赞数加一的本地乐观快照
//      （如果某个新项目尚无统计条目，则从 `likeCount = 0` 起步加到 `1`）；
//   2. `syncWithServer(...)`：将点赞请求委托给 `VisitorRepository.likeProject(...)` 发往后端；
//      若后端不可达，仓储会原样返回 `optimisticStats`，保证刚刚涨上去的界面数字不会回退闪烁。
// - 【依赖来源与调用链路】
//   * 构造器依赖：`VisitorRepository`（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`），
//     在 `fl_app_client_riverpod/lib/providers/data_providers.dart` 中由 `toggleProjectLikeUseCase(Ref ref)` 注入并缓存；
//   * 上游调用方：`fl_app_client_riverpod/lib/features/visitor/provider/visitor_provider.dart` 中的 `VisitorNotifier.likeProject(slug)`；
//   * 单测覆盖：`fl_app_client_riverpod/test/usecases_test.dart` 与 `fl_app_client_riverpod/test/riverpod_suite_test.dart`。
// - 【数据流向】
//   用户点击项目列表行或详情页点赞按钮
//   ──▶ `buildOptimisticStats` 同步算出 `likeCount + 1` 立刻更新 `VisitorState`
//   ──▶ `syncWithServer` 异步请求后端点赞接口并对齐真实统计（断网时保留本地加一结果）。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `VisitorRepository` 与项目统计模型 `ProjectLikeStatsDto`。
import 'package:da_pkg_common/da_pkg_common.dart';

// 【分区】项目两阶段乐观点赞用例实现

/// 负责计算本地乐观点赞计数并同步后端真实统计的纯 Dart 业务用例。
class ToggleProjectLikeUseCase {
  /// 通过构造器接收 `VisitorRepository`，由 `data_providers.dart` 常驻提供或在单元测试里替换为 Mock。
  const ToggleProjectLikeUseCase(
    // 访客互动数据仓储实例，来自 `data_providers.dart` 的 `ref.watch(visitorRepositoryProvider)` 或单测 Mock。
    this._visitorRepository,
  );

  /// 访客互动数据仓储，负责调用后端点赞接口并在断网时保留本地乐观结果。
  final VisitorRepository _visitorRepository;

  /// 第一阶段同步计算：取出项目 `slug` 当前统计（不存在则默认 0 赞 0 浏览），返回点赞数加一的新快照。
  ProjectLikeStatsDto buildOptimisticStats({
    // 目标项目的 URL 唯一标识（例如 `'flsp-monorepo'`），来自 `ProjectDto.slug`。
    required String slug,
    // 当前状态层维护的全部项目统计映射表，来自 `VisitorState.projectStats`。
    required Map<String, ProjectLikeStatsDto> currentStats,
  }) {
    // 已有统计则沿用原浏览量与点赞数，尚无记录时构造 0 赞 0 浏览的初始统计快照。
    final baseStats =
        currentStats[slug] ?? ProjectLikeStatsDto(projectSlug: slug);
    // 仅把点赞数加一返回不可变新快照，不修改原映射表。
    return baseStats.copyWith(likeCount: baseStats.likeCount + 1);
  }

  /// 第二阶段异步同步：向后端提交项目点赞请求，若网络不可达则由仓储原样返回 `optimisticStats` 避免计数回退。
  Future<ProjectLikeStatsDto> syncWithServer({
    // 目标项目的 URL 唯一标识，来自 `VisitorNotifier.likeProject(slug)`。
    required String slug,
    // 第一阶段算出的本地乐观统计快照，同时作为后端不可达时的兜底返回值传给 `VisitorRepository.likeProject`。
    required ProjectLikeStatsDto optimisticStats,
  }) => _visitorRepository.likeProject(slug, fallback: optimisticStats);
}
