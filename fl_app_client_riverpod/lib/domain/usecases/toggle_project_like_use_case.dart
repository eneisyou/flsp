// =============================================================================
// 【文件定位】项目两阶段乐观点赞业务用例（fl_app_client_riverpod/lib/domain/usecases/toggle_project_like_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），纯 Dart 实现，不依赖界面库。
// - 【作用与原理】
//   把“点击点赞按钮后界面立刻数字加一”与“随后异步请求后端对齐真实数字”拆成两个清晰步骤：
//   1. `buildOptimisticStats(...)`：根据当前内存里的统计表立即算出加一后的本地乐观计数（如果某个新项目
//      此前还没统计记录，则从 0 起步加到 1）；
//   2. `syncWithServer(...)`：把点赞请求交给 `VisitorRepository.likeProject(...)` 发往后端；
//      如果后端连不上，仓储会原样返回上面算好的 `optimisticStats`，避免界面刚涨上去的数字突然弹回原值。
// - 【依赖来源】
//   * 构造器参数 `_visitorRepository`（类型 `VisitorRepository` 定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`）：
//     在 `fl_app_client_riverpod/lib/providers/data_providers.dart` 中，由 `@Riverpod(keepAlive: true)` 函数
//     `toggleProjectLikeUseCase(Ref ref)` 通过 `ref.watch(visitorRepositoryProvider)` 取出常驻仓储单例并注入，
//     对外暴露为 `toggleProjectLikeUseCaseProvider`。
// - 【调用链路】
//   * 上游调用方：`lib/features/visitor/provider/visitor_provider.dart` 中的 `VisitorNotifier.likeProject(slug)`，
//     通过 `ref.read(toggleProjectLikeUseCaseProvider)` 依次调用本类的两个方法；
//   * 下游依赖方：`VisitorRepository.likeProject(slug, fallback: optimisticStats)`；
//   * 结果去向：先写入乐观统计刷新界面爱心与数字，再在异步返回后用后端真实计数更新 `VisitorState.projectStats`。
// - 【数据流向】
//   用户点击项目卡片或详情页点赞按钮
//   ──▶ `buildOptimisticStats` 同步算出 `likeCount + 1` 并立刻反映到界面
//   ──▶ `syncWithServer` 发起后端点赞同步（离线时保留本地加一结果）
//   ──▶ 返回最终统计对象更新 `VisitorState`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';

// 【分区】项目两阶段乐观点赞用例实现

/// 负责计算本地乐观点赞计数并同步后端真实统计的纯 Dart 业务用例。
class ToggleProjectLikeUseCase {
  /// 通过构造器接收 `VisitorRepository`，方便由 Riverpod 依赖图常驻提供并在单元测试里替换为模拟对象。
  const ToggleProjectLikeUseCase(this._visitorRepository);

  /// 访客互动数据仓储，负责调用后端点赞接口并在断网时保留本地乐观结果。
  final VisitorRepository _visitorRepository;

  /// 第一阶段同步计算：取出项目 `slug` 当前统计（不存在则默认 0 赞 0 浏览），返回点赞数加一的新快照。
  ProjectLikeStatsDto buildOptimisticStats({
    required String slug,
    required Map<String, ProjectLikeStatsDto> currentStats,
  }) {
    final baseStats =
        currentStats[slug] ?? ProjectLikeStatsDto(projectSlug: slug);
    return baseStats.copyWith(likeCount: baseStats.likeCount + 1);
  }

  /// 第二阶段异步同步：向后端提交项目点赞请求，若网络不可达则原样返回 `optimisticStats` 避免计数回退。
  Future<ProjectLikeStatsDto> syncWithServer({
    required String slug,
    required ProjectLikeStatsDto optimisticStats,
  }) => _visitorRepository.likeProject(slug, fallback: optimisticStats);
}
