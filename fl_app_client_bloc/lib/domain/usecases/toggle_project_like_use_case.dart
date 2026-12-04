// =============================================================================
// 【文件定位】项目点赞业务用例（fl_app_client_bloc/lib/domain/usecases/toggle_project_like_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），负责项目点赞的本地先加一计算与
//   后端最终计数同步。
// - 【作用与原理】
//   为了让用户点击作品卡片或详情页上的爱心按钮后立刻看到数字加一，而不用傻等网络往返，
//   点赞拆成两个明确步骤并由本用例统一维护：
//   1. `buildOptimisticStats(...)`：先基于当前统计表把对应项目的点赞数加一，立即返回给状态机刷新界面；
//   2. `syncWithServer(...)`：再带着这份本地算好的数值去请求 `VisitorRepository.likeProject(...)`，
//      后端在线时采用后端返回的准确总数，后端断开时原样保留本次本地加一结果。
// - 【依赖来源】
//   * 构造器参数 `_visitorRepository`（类型 `VisitorRepository` 定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`）：
//     - 在正式运行应用时，由 `lib/di/injection.dart` 中的 `DataDependencyModule.visitorRepository(FlspApiClient apiClient)`
//       创建并注册为 `get_it` 懒加载单例；
//     - 因为本类标注了 `@injectable`，运行 `dart run build_runner build` 后，`lib/di/injection.config.dart`
//       会自动从容器取出 `VisitorRepository` 构造本类并注入 `VisitorBloc`。
// - 【调用链路】
//   * 上游调用方：`lib/features/visitor/bloc/visitor_bloc.dart` 中的 `VisitorBloc._onProjectLiked`；
//   * 下游依赖方：`da_pkg_common` 中的 `VisitorRepository.likeProject(...)`。
// - 【数据流向】
//   `VisitorBloc` 收到 `VisitorEvent.projectLiked(slug)`
//   ──▶ 调用 `buildOptimisticStats(...)` 算出加一后的 `optimisticStats` 并立刻刷新界面
//   ──▶ 调用 `syncWithServer(...)` 向 `VisitorRepository` 同步后端点赞数
//   ──▶ 用最终结果再次更新 `VisitorState.projectStats[slug]`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:injectable/injectable.dart';

// 【分区】项目点赞用例实现类

/// 处理项目点赞“本地立刻加一 + 后端异步校准”两阶段流程的业务用例。
// 【注解】@injectable（来自 `package:injectable`）：让代码生成器自动把本类注册进 `get_it`，
//   在 `VisitorBloc` 构造时由容器自动注入。
@injectable
class ToggleProjectLikeUseCase {
  /// 创建项目点赞用例实例，通过构造器接收 `VisitorRepository`。
  const ToggleProjectLikeUseCase(this._visitorRepository);

  /// 访客与项目统计数据仓储，负责调用后端点赞接口并在断网时原样返回本地备用统计。
  final VisitorRepository _visitorRepository;

  /// 根据当前统计表计算指定项目点赞加一后的本地乐观快照；如果该项目此前没有统计记录，则从 0 开始加一。
  ProjectLikeStatsDto buildOptimisticStats({
    required String slug,
    required Map<String, ProjectLikeStatsDto> currentStats,
  }) {
    final current =
        currentStats[slug] ?? ProjectLikeStatsDto(projectSlug: slug);
    return current.copyWith(likeCount: current.likeCount + 1);
  }

  /// 将本次点赞请求同步到后端，并在网络断开时把刚才算好的 `optimisticStats` 当作安全备用值保留下来。
  Future<ProjectLikeStatsDto> syncWithServer({
    required String slug,
    required ProjectLikeStatsDto optimisticStats,
  }) {
    return _visitorRepository.likeProject(slug, fallback: optimisticStats);
  }
}
