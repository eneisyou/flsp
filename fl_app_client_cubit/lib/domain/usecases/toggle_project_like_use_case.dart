// =============================================================================
// 【文件定位】项目乐观点赞与后端同步用例（fl_app_client_cubit/lib/domain/usecases/toggle_project_like_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（lib/domain/usecases/），位于 `VisitorCubit` 与
//   `VisitorRepository` 之间，封装两阶段乐观点赞的本地计算与远端对齐规则。
// - 【作用与原理】
//   为了在用户点击项目点赞按钮时立即看到数字加一和按钮高亮，无需等待网络往返，本用例把一次
//   点赞拆成前后衔接的两步：
//   1. `buildOptimisticStats(...)`：基于当前内存中的 `projectStats` 映射表，把目标项目的
//      `likeCount` 立刻加一并产出本地乐观快照（若该项目尚无统计条目，则从 `0` 开始加一）；
//   2. `syncWithServer(...)`：异步调用 `VisitorRepository.likeProject(...)` 请求后端
//      `POST /api/v1/visitor/projects/{slug}/like`；若后端在线则返回服务端最新权威计数，
//      若后端离线则由仓储原样返回刚才算出的 `optimisticStats`，保证本地点赞数不回退。
// - 【依赖来源】
//   * 构造器参数 `_visitorRepository`（类型 `VisitorRepository` 定义于
//     `da_pkg_common/lib/src/repository/visitor_repository.dart`）：
//     - 运行期由 `fl_app_client_cubit/lib/di/injection.dart` 的 `DataDependencyModule.visitorRepository`
//       注册为 `@lazySingleton`，由 `fl_app_client_cubit/lib/di/injection.config.dart` 自动注入；
//     - 单元测试直接传入 `mocktail` 模拟仓储验证同步调用与兜底参数透传。
// - 【调用链路】
//   * 上游调用方：`fl_app_client_cubit/lib/features/visitor/cubit/visitor_cubit.dart` 中的
//     `VisitorCubit.likeProject(slug)`；
//   * 下游依赖方：`da_pkg_common/lib/src/repository/visitor_repository.dart` 中的
//     `VisitorRepository.likeProject(slug, fallback: optimisticStats)`；
//   * 界面呈现：两阶段结果先后写入 `VisitorState.projectStats`，驱动作品卡片与项目详情页刷新数字。
// - 【数据流向】
//   用户点击点赞 ──▶ `VisitorCubit.likeProject(slug)`
//   ──▶ 第一阶段：`buildOptimisticStats` 计算本地 `likeCount + 1` ──▶ Cubit 立刻 `emit` 刷新界面
//   ──▶ 第二阶段：`syncWithServer` 调用仓储同步后端 ──▶ Cubit 再次 `emit` 用最终结果对齐状态。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/domain/usecases/toggle_project_like_use_case.dart` 逻辑完全一致，
//   体现两阶段乐观更新算法独立于具体状态管理框架。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），提供 `VisitorRepository` 与 `ProjectLikeStatsDto`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 `injectable` 包，使用 `@injectable` 注解把本用例纳入编译期依赖容器。
import 'package:injectable/injectable.dart';

// 【分区】项目乐观点赞用例实现

/// 计算项目本地乐观点赞快照并与后端访客服务同步权威点赞数的业务用例。
// 【注解】@injectable（来自 `package:injectable`）：
//   1. 实际效果：由 `injectable_generator` 自动注册到 `fl_app_client_cubit/lib/di/injection.config.dart`，
//      创建时自动从容器取出 `VisitorRepository` 单例注入，再供给 `VisitorCubit` 使用；
//   2. 等效写法：`@Injectable()` 或手写 `getIt.registerFactory(() => ToggleProjectLikeUseCase(getIt()))`；
//   3. 选择原因：自动维护依赖装配关系，与另外四个领域用例风格保持一致。
@injectable
class ToggleProjectLikeUseCase {
  /// 通过构造器注入访客数据仓储，便于 `get_it` 自动装配以及单元测试替换模拟对象。
  const ToggleProjectLikeUseCase(
    // 访客留言与点赞数据仓储；运行期由 `getIt` 注入单例，测试期由测试代码传入模拟对象。
    this._visitorRepository,
  );

  /// 访客留言与点赞数据仓储实例（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`）。
  final VisitorRepository _visitorRepository;

  /// 根据当前缓存的项目统计表，计算指定项目点赞数加一后的本地乐观快照。
  ///
  /// 【作用与原理】如果当前统计表里还没有该 `slug` 的统计条目（例如新上架作品或尚未初始化完成），
  /// 先构造一份默认 `likeCount = 0, viewCount = 0` 的 `ProjectLikeStatsDto` 再加一，避免空指针异常。
  ProjectLikeStatsDto buildOptimisticStats({
    // 被点赞项目的唯一路由标识（如 `'flsp-monorepo'`），来自 `VisitorCubit.likeProject(slug)`。
    required String slug,
    // 当前内存缓存的全部项目统计映射表，来自 `VisitorCubit` 当前状态 `state.projectStats`。
    required Map<String, ProjectLikeStatsDto> currentStats,
  }) {
    // 查出目标项目现有的统计快照；若表中不存在则创建一份默认零计数记录作为基线。
    final existing =
        currentStats[slug] ?? ProjectLikeStatsDto(projectSlug: slug);
    // 通过不可变 `copyWith` 返回一份仅将 `likeCount` 加一的新快照，保留原有 `viewCount` 不变。
    return existing.copyWith(likeCount: existing.likeCount + 1);
  }

  /// 将本次点赞异步同步给后端访客服务；若后端不可达则由仓储保留并返回本地算出的 `optimisticStats`。
  Future<ProjectLikeStatsDto> syncWithServer({
    // 被点赞项目的唯一路由标识，透传给后端接口 `POST /api/v1/visitor/projects/{slug}/like`。
    required String slug,
    // 第一阶段由 `buildOptimisticStats(...)` 算出的本地乐观统计快照，作为离线降级兜底返回值传给仓储。
    required ProjectLikeStatsDto optimisticStats,
  }) {
    // 委托仓储发送点赞请求；后端在线时返回服务端权威数值，后端失败时直接返回 `fallback` 快照。
    return _visitorRepository.likeProject(slug, fallback: optimisticStats);
  }
}
