// =============================================================================
// 【文件定位】项目乐观点赞与后端同步用例（fl_app_client_cubit/lib/domain/usecases/toggle_project_like_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），负责拆解“本地先加一”与“请求后端对齐”两步点赞规则。
// - 【作用与原理】
//   为了消除用户点击项目爱心后的网络等待卡顿感，本用例把一次点赞拆成两个配合使用的方法：
//   1. `buildOptimisticStats(...)`：根据当前内存中的统计表立刻算出一份点赞数加一的新快照，让界面马上亮起；
//   2. `syncWithServer(...)`：异步把点赞请求发往后端访客模块（`/api/v1/visitor/**`）；如果后端在线就返回后端的最新真实数字，
//      如果后端离线则由仓储原样返回刚才算出的本地快照，避免数字先涨一又突然跌回去。
// - 【依赖来源】
//   * 构造器参数 `_visitorRepository`（类型 `VisitorRepository` 定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`）：
//     - 具体实例由 `lib/di/injection.dart` 中的 `DataDependencyModule.visitorRepository(FlspApiClient)` 创建并注册为 `@lazySingleton`；
//     - 运行 `dart run build_runner build` 后，由 `lib/di/injection.config.dart` 自动注入本类构造器。
// - 【调用链路】
//   * 上游调用方：`lib/features/visitor/cubit/visitor_cubit.dart` 中的 `VisitorCubit.likeProject(...)`；
//   * 下游依赖方：`da_pkg_common` 中的 `VisitorRepository.likeProject(...)`；
//   * 界面呈现：结果写入 `VisitorState.projectStats`，驱动作品列表卡片与项目详情页同步刷新点赞数字。
// - 【数据流向】
//   点击点赞按钮 ──▶ `VisitorCubit.likeProject(slug)`
//   ──▶ 第一步：`buildOptimisticStats` 算出本地 `likeCount + 1` ──▶ 立刻更新页面
//   ──▶ 第二步：`syncWithServer` 请求 `VisitorRepository.likeProject(slug, fallback: optimisticStats)`
//   ──▶ 用最终结果再次更新 `VisitorState.projectStats`。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/domain/usecases/toggle_project_like_use_case.dart` 实现完全一致，
//   体现两阶段乐观更新的业务算法与具体状态管理框架无关。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:injectable/injectable.dart';

// 【分区】项目乐观点赞用例实现

/// 计算项目本地乐观点赞计数并与后端访客服务同步最终点赞数的业务用例。
// 【注解】@injectable（来自 `package:injectable`）：标记本类由代码生成器注册进 `get_it` 容器，
//   并自动注入 `VisitorRepository` 单例，随后再被注入到 `VisitorCubit`。
@injectable
class ToggleProjectLikeUseCase {
  /// 通过构造器注入访客数据仓储，方便在依赖容器中自动装配以及在单元测试中替换为模拟对象。
  const ToggleProjectLikeUseCase(this._visitorRepository);

  /// 访客留言与点赞数据仓储，由 `get_it` 容器自动注入。
  final VisitorRepository _visitorRepository;

  /// 根据当前缓存的项目统计表，计算指定项目点赞数加一后的本地乐观快照。
  ///
  /// 【作用与原理】如果当前统计表里还没有该 `slug` 的条目（例如刚新增的作品尚未拉回统计），
  /// 就先用 `ProjectLikeStatsDto(projectSlug: slug)` 构造一份 0 点赞记录再加一，保证绝不会出现空指针。
  ProjectLikeStatsDto buildOptimisticStats({
    required String slug,
    required Map<String, ProjectLikeStatsDto> currentStats,
  }) {
    final existing =
        currentStats[slug] ?? ProjectLikeStatsDto(projectSlug: slug);
    return existing.copyWith(likeCount: existing.likeCount + 1);
  }

  /// 将本次点赞异步同步给后端访客服务；若后端不可达则保留并返还本地算出的 `optimisticStats`。
  Future<ProjectLikeStatsDto> syncWithServer({
    required String slug,
    required ProjectLikeStatsDto optimisticStats,
  }) {
    return _visitorRepository.likeProject(slug, fallback: optimisticStats);
  }
}
