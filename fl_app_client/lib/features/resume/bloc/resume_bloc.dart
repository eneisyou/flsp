// =============================================================================
// 【L1 文件定位】简历主数据状态机（fl_app_client/lib/features/resume/bloc/resume_bloc.dart）
// -----------------------------------------------------------------------------
// - 职责：实现**状态管理双对照·方案 A（事件驱动 `Bloc<Event, State>`）**，负责加载全站简历
//   聚合数据（个人档案 + 工作履历 + 技能矩阵 + 精选项目），并管理「02 技术栈」分类筛选状态；
//   后端不可达时自动平滑降级为本地 `DemoResumeData.bundle`，确保纯静态部署也能完整展示。
// - 状态管理双对照（与 `VisitorCubit` 并排阅读）：
//   * 方案 A（本类 `ResumeBloc` 与 `TwinChatBloc`）：事件驱动 `Bloc` —— UI 不直接调用业务方法，
//     而是派发不可变 `Event`（`bloc.add(const ResumeEvent.started())`），便于统一审计、防抖节流与回放；
//   * 方案 B（`VisitorCubit`）：方法驱动 `Cubit` —— 省去 Event 类样板，直接调用语义方法 `emit` 新状态。
// - 上下游引用：
//   * 上游装配：由 `@injectable` 注册进 `lib/di/injection.dart`，在 `lib/main.dart` 的 `MultiBlocProvider` 挂载；
//   * 下游消费：`PortfolioShellPage`（`BlocListener` 监听降级提示 + `BlocBuilder` 渲染主骨架）、
//     `ScopedProjectDetailView`（`BlocBuilder` 按 slug 检索项目详情）及 `test/resume_bloc_test.dart`；
//   * 对应后端服务：调用 `FlspApiClient.fetchResumeBundle()` -> `sp_svc_resume`（8081，
//     `GET /api/v1/resume/bundle`，聚合 JPA 档案/项目与 MyBatis 履历/技能）。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 【L4 代码生成边界】`resume_bloc.freezed.dart` 由 `freezed` 编译器插件自动生成，
// 为下方 sealed Event/State 产出不可变子类、`copyWith`、`==`/`hashCode` 与 `toString` 实现。
part 'resume_bloc.freezed.dart';

/// 简历状态机事件联合类型（Dart 3 `sealed class` + Freezed 3 Union Type）。
///
/// 原理：`sealed` 限定本事件族的所有实现类必须定义在当前库内，使 Dart 编译器能够在 `switch` 中执行
/// **穷尽性检查（Exhaustiveness Checking）**——漏处理任意事件分支即在编译期报错。
///
/// 【注解】`@freezed`：触发 Freezed 3 编译期代码生成（对标 Java `record` / Lombok `@Value + @Builder`
/// 叠加密封联合类型），自动生成不可变数据类、深度值相等（`==`/`hashCode`）与空安全 `copyWith`，
/// 确保 `flutter_bloc` 能精准比对前后状态/事件是否变化并杜绝运行期状态被意外就地修改。[规范]
@freezed
sealed class ResumeEvent with _$ResumeEvent {
  /// 首屏挂载时触发，拉取完整简历聚合包（个人档案 + 履历 + 技能 + 项目）。
  const factory ResumeEvent.started() = ResumeStarted;

  /// 用户在「02 技术栈」点击分类筛选芯片时派发（传 `null` 表示选中“全部”）。
  const factory ResumeEvent.skillFilterChanged(String? category) =
      ResumeSkillFilterChanged;
}

/// 简历加载生命周期与筛选状态联合类型（初始 -> 加载中 -> 已就绪 / 失败）。
///
/// 【注解】`@freezed`：为 4 个互斥状态分支生成不可变值对象与 `copyWith`（保证 `BlocBuilder` 值相等去重）。
@freezed
sealed class ResumeState with _$ResumeState {
  /// 初始空白态（Bloc 构造完成但尚未派发 `started` 事件前）。
  const factory ResumeState.initial() = ResumeInitial;

  /// 正在请求后端 `sp_svc_resume` 聚合接口时的加载态。
  const factory ResumeState.loading() = ResumeLoading;

  /// 数据就绪态，携带完整简历包、当前选中的技能分类及离线降级标志。
  const factory ResumeState.loaded({
    required ResumeBundleDto bundle,
    String? selectedCategory,
    // 【注解】`@Default(false)`：Freezed 编译期默认值注解（对标 Java `@Builder.Default`），
    // 使调用方构造 `ResumeState.loaded(bundle: ...)` 时可省略该参数并默认非降级模式；
    // 当后端离线切入本地演示数据时置为 `true`，供 `PortfolioShellPage` 的 `BlocListener` 捕获提示。
    @Default(false) bool usingDemoFallback,
  }) = ResumeLoaded;

  /// 保留的显式错误态分支（便于未来针对强依赖场景展示错误页）。
  const factory ResumeState.failure(String message) = ResumeFailure;
}

/// 简历主数据事件驱动 `Bloc`。
///
/// 【注解】`@injectable`：注册为 `get_it` 工厂/原型实例（对标 Spring `@Scope("prototype")`），
/// 每次调用 `getIt<ResumeBloc>()` 都创建全新状态机并自动注入单例 `FlspApiClient`；
/// [强制] Bloc/Cubit 持有可关闭的 `StreamController` 且生命周期绑定 Widget 树，绝不能标注 `@lazySingleton`，
/// 否则 `BlocProvider` 销毁调用 `close()` 后会导致全局复用的旧实例永久处于已关闭状态！
@injectable
class ResumeBloc extends Bloc<ResumeEvent, ResumeState> {
  ResumeBloc(this._apiClient) : super(const ResumeState.initial()) {
    // 【强制】[Bloc 8/9 规范] 在构造器中通过 `on<EventType>(handler)` 为每种事件注册处理函数
    on<ResumeStarted>(_onStarted);
    on<ResumeSkillFilterChanged>(_onSkillFilterChanged);
  }

  final FlspApiClient _apiClient;

  /// 处理首屏启动事件：优先请求后端真实聚合接口，异常时优雅降级至本地演示数据包。
  Future<void> _onStarted(
    ResumeStarted event,
    Emitter<ResumeState> emit,
  ) async {
    emit(const ResumeState.loading());
    try {
      final bundle = await _apiClient.fetchResumeBundle();
      emit(ResumeState.loaded(bundle: bundle));
    } catch (_) {
      // 【高可用降级设计】即使只部署纯静态 Flutter Web 而未启动后端，依然完整呈现 3D 叙事与简历内容
      emit(
        const ResumeState.loaded(
          bundle: DemoResumeData.bundle,
          usingDemoFallback: true,
        ),
      );
    }
  }

  /// 处理「02 技术栈」分类筛选切换事件，仅在已就绪态下通过不可变 `copyWith` 更新筛选条件。
  void _onSkillFilterChanged(
    ResumeSkillFilterChanged event,
    Emitter<ResumeState> emit,
  ) {
    final current = state;
    if (current is ResumeLoaded) {
      // 【不可变原则】绝不就地修改状态字段，始终经由 Freezed 生成的 copyWith 产出新状态对象以触发 UI 刷新
      emit(current.copyWith(selectedCategory: event.category));
    }
  }
}
