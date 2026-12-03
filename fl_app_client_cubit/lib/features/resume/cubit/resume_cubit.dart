// =============================================================================
// 【L1 文件定位】简历与技能统计方法驱动 Cubit（fl_app_client_cubit/lib/features/resume/cubit/resume_cubit.dart）
// -----------------------------------------------------------------------------
// - 职责：在纯 Cubit 对照应用中管理首屏简历聚合包、MyBatis 技能统计报表以及「02 技术栈」
//   当前选中的分类过滤条件；与 `fl_app_client_bloc` 的 `ResumeBloc` 相比，彻底省去了
//   `ResumeEvent` 密封类和 `on<Event>` 处理器注册，外部直接调用 `load()` 与 `selectCategory(...)`。
// - 教学对照要点：
//   当业务动作简单直观、不需要针对事件流做防抖（debounce）或竞态丢弃（restartable）时，
//   `Cubit` 可以大幅削减样板代码，同时依然完整保留不可变状态快照和 `bloc_test` 测试体验。
// - 上下游联动：
//   * 上游依赖：通过构造函数接收 `get_it` 注入的 `ResumeRepository` 单例；
//   * 下游消费：`lib/pages/portfolio_shell_page.dart` 使用 `BlocListener` 和 `BlocBuilder`
//     监听与渲染，并通过 `context.read<ResumeCubit>().selectCategory(...)` 切换筛选分类。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 引入由 Freezed 编译器自动生成的不可变简历状态联合类实现文件。
part 'resume_cubit.freezed.dart';

/// 简历加载生命周期与筛选状态的不可变联合类型，与 Bloc 版本保持字段完全对称以控制变量。
///
/// 【注解】`@freezed`（来自 `package:freezed_annotation`）：自动生成不可变状态子类、按值比较的
/// 相等运算符与空安全 `copyWith`，配合 `sealed` 让界面层用 `switch` 匹配状态时绝不漏分支。
@freezed
sealed class ResumeState with _$ResumeState {
  /// 状态管理器刚刚创建、尚未调用 `load()` 时的初始状态。
  const factory ResumeState.initial() = ResumeInitial;

  /// 正在等待 `ResumeRepository` 并发拉取简历聚合包与分析报表时的加载状态。
  const factory ResumeState.loading() = ResumeLoading;

  /// 简历数据准备完成状态，承载完整简历包、聚合报表、当前筛选分类与离线模式提示信息。
  const factory ResumeState.loaded({
    required ResumeBundleDto bundle,
    required ResumeAnalyticsDto analytics,
    String? selectedCategory,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：默认非离线降级模式，
    // 只有仓储层回退到本地演示数据时才会将该字段置为 `true`。
    @Default(false) bool usingDemoFallback,
    String? notice,
  }) = ResumeLoaded;

  /// 保留的显式失败状态分支，供未来强依赖远程数据的错误页面场景使用。
  const factory ResumeState.failure(String message) = ResumeFailure;
}

/// 简历与技能统计方法驱动状态管理器，界面层直接调用公开方法即可触发状态更新。
///
/// 【注解】`@injectable`（来自 `package:injectable`）：注册为每次请求都创建独立实例的工厂依赖，
/// 确保生命周期跟随根部 `MultiBlocProvider` 并在应用卸载时自动关闭内部状态流。
@injectable
class ResumeCubit extends Cubit<ResumeState> {
  /// 构造简历 Cubit，初始状态设为 `ResumeState.initial()`。
  ResumeCubit(this._resumeRepository) : super(const ResumeState.initial());

  /// 纯 Dart 简历数据仓储，封装并发拉取双接口与断网离线兜底策略。
  final ResumeRepository _resumeRepository;

  /// 触发首屏简历与技能聚合报表加载，在线成功或离线降级都统一收敛为 `ResumeState.loaded`。
  Future<void> load() async {
    emit(const ResumeState.loading());
    final result = await _resumeRepository.loadResumeSnapshot();
    emit(
      ResumeState.loaded(
        bundle: result.bundle,
        analytics: result.analytics,
        usingDemoFallback: result.isDemoMode,
        notice: result.notice,
      ),
    );
  }

  /// 更新「02 技术栈与架构」当前选中的技能分类；传入 `null` 表示展示全量技能。
  void selectCategory(String? category) {
    final current = state;
    if (current is ResumeLoaded) {
      emit(current.copyWith(selectedCategory: category));
    }
  }
}
