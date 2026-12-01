// =============================================================================
// 【L1 文件定位】状态管理双对照单元测试套件（fl_app_client/test/resume_bloc_test.dart）
// -----------------------------------------------------------------------------
// - 职责：在同文件内并排验证**事件驱动 `Bloc`（`ResumeBloc`）**与**轻量方法驱动 `Cubit`（`VisitorCubit`）**
//   的核心状态流转，包括后端直连成功、异常离线兜底降级、不可变筛选切换与乐观点赞回填校准。
// - 教学亮点与选型说明：
//   * 对比测试写法：`Bloc` 在 `act` 中通过 `bloc.add(Event)` 派发不可变事件；
//     `Cubit` 在 `act` 中直接调用语义方法 `cubit.likeProject(...)`，直观体现两者 API 差异；
//   * 为何选 `mocktail` 而非传统 `mockito`？
//     [取舍] `mocktail` 零代码生成（无需 `@GenerateMocks` 与 `.mocks.dart`），天然空安全且测试启动极快。
// - 上下游引用：
//   * 被测模块：`lib/features/resume/bloc/resume_bloc.dart` 与 `lib/features/visitor/cubit/visitor_cubit.dart`；
//   * Mock 契约：`da_pkg_common` 中的 `FlspApiClient` 与离线基准数据 `DemoResumeData`；
//   * 对应后端对照：对标 Spring Boot 侧的 JUnit 5 + Mockito 服务层单元测试（无需启动容器即可毫秒级回归）。
// =============================================================================

import 'package:bloc_test/bloc_test.dart';
import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client/features/resume/bloc/resume_bloc.dart';
import 'package:fl_app_client/features/visitor/cubit/visitor_cubit.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mocktail/mocktail.dart';

/// 零代码生成的 HTTP 契约替身类（`mocktail`），用于隔离真实网络并按用例精确打桩返回值或异常。
class MockFlspApiClient extends Mock implements FlspApiClient {}

void main() {
  late MockFlspApiClient apiClient;

  // 每条测试用例执行前创建全新 Mock 实例，保证打桩（stubbing）与调用记录完全隔离
  setUp(() {
    apiClient = MockFlspApiClient();
  });

  // ---------------------------------------------------------------------------
  // 方案 A：事件驱动 Bloc 单元测试（ResumeBloc）
  // ---------------------------------------------------------------------------
  group('ResumeBloc (Event-driven Bloc)', () {
    // 场景 1：后端 `sp_svc_resume` 正常返回数据时，严格依序产出 `[loading, loaded(usingDemoFallback: false)]`
    blocTest<ResumeBloc, ResumeState>(
      'emits [loading, loaded] with live backend data when fetchResumeBundle succeeds',
      build: () {
        when(() => apiClient.fetchResumeBundle()).thenAnswer(
          (_) async => DemoResumeData.bundle,
        );
        return ResumeBloc(apiClient);
      },
      act: (bloc) => bloc.add(const ResumeEvent.started()),
      expect: () => <dynamic>[
        const ResumeState.loading(),
        isA<ResumeLoaded>()
            .having((s) => s.bundle.profile.fullName, 'fullName', 'Eneisyou')
            .having((s) => s.usingDemoFallback, 'usingDemoFallback', isFalse),
      ],
    );

    // 场景 2：后端不可达抛出 `ApiException` 时，验证高可用兜底切换至本地 `DemoResumeData.bundle` 且置位降级标志
    blocTest<ResumeBloc, ResumeState>(
      'gracefully falls back to DemoResumeData.bundle when backend is unreachable',
      build: () {
        when(() => apiClient.fetchResumeBundle()).thenThrow(
          ApiException.mockServerError(),
        );
        return ResumeBloc(apiClient);
      },
      act: (bloc) => bloc.add(const ResumeEvent.started()),
      expect: () => <dynamic>[
        const ResumeState.loading(),
        isA<ResumeLoaded>()
            .having((s) => s.usingDemoFallback, 'usingDemoFallback', isTrue)
            .having((s) => s.bundle.projects.length, 'projects.length', 3),
      ],
    );

    // 场景 3：数据就绪后派发 `skillFilterChanged` 事件，验证不可变 `copyWith` 精准更新 `selectedCategory`
    blocTest<ResumeBloc, ResumeState>(
      'updates selectedCategory when skillFilterChanged is dispatched',
      build: () {
        when(() => apiClient.fetchResumeBundle()).thenAnswer(
          (_) async => DemoResumeData.bundle,
        );
        return ResumeBloc(apiClient);
      },
      act: (bloc) async {
        bloc.add(const ResumeEvent.started());
        // 让出微任务队列，确保 `started` 完成并进入 `ResumeLoaded` 后再派发筛选事件
        await Future<void>.delayed(Duration.zero);
        bloc.add(const ResumeEvent.skillFilterChanged('Java / Spring'));
      },
      expect: () => <dynamic>[
        const ResumeState.loading(),
        isA<ResumeLoaded>()
            .having((s) => s.selectedCategory, 'selectedCategory', isNull),
        isA<ResumeLoaded>().having(
          (s) => s.selectedCategory,
          'selectedCategory',
          'Java / Spring',
        ),
      ],
    );
  });

  // ---------------------------------------------------------------------------
  // 方案 B：方法驱动 Cubit 单元测试（VisitorCubit）
  // ---------------------------------------------------------------------------
  group('VisitorCubit (Method-driven Cubit)', () {
    // 场景 4：验证项目点赞的“两阶段乐观更新（Optimistic UI）”：先瞬间 +1，再以服务端权威计数 10 校准
    blocTest<VisitorCubit, VisitorState>(
      'optimistically increments project like count and reconciles remote response',
      build: () {
        when(() => apiClient.likeProject('flsp-monorepo')).thenAnswer(
          (_) async => const ProjectLikeStatsDto(
            projectSlug: 'flsp-monorepo',
            likeCount: 10,
            viewCount: 100,
          ),
        );
        return VisitorCubit(apiClient);
      },
      // 【Cubit 测试对照】直接调用业务方法，无需像 Bloc 那样构造并 `add(Event)`
      act: (cubit) => cubit.likeProject('flsp-monorepo'),
      expect: () => <dynamic>[
        // 第 1 次 emit：瞬间乐观 +1（零网络延迟反馈，同步加入 `likedSlugs` 防连点）
        isA<VisitorState>()
            .having((s) => s.likedSlugs, 'likedSlugs', contains('flsp-monorepo'))
            .having(
              (s) => s.projectStats['flsp-monorepo']?.likeCount,
              'optimistic likeCount',
              1,
            ),
        // 第 2 次 emit：后端权威值返回后自动覆盖校准为 10
        isA<VisitorState>().having(
          (s) => s.projectStats['flsp-monorepo']?.likeCount,
          'remote likeCount',
          10,
        ),
      ],
    );
  });
}
