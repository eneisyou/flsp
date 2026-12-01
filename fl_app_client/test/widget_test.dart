// =============================================================================
// 【L1 文件定位】端到端 Widget 冒烟测试（fl_app_client/test/widget_test.dart）
// -----------------------------------------------------------------------------
// - 职责：位于前端测试金字塔顶层，以桌面端 `1440×900` 视口挂载整棵 `FlspApp` 根应用树
//   （包含 `MultiBlocProvider`、`GoRouter`、`PortfolioShellPage`、`InteractiveStylizedAvatarStage`
//   与 `FloatingCapsuleNavbar`），通过构造注入 Mock `FlspApiClient` 毫秒级验证首屏渲染、
//   悬浮顶栏章节文案与零布局/Canvas 崩溃。
// - 上下游引用：
//   * 被测根入口：`lib/main.dart`（`FlspApp(apiClient: mockClient)` 可测试性构造参数）；
//   * Mock 契约：`da_pkg_common` 中的 `FlspApiClient` 与离线演示数据 `DemoResumeData`；
//   * 对应后端对照：对标 Spring Boot 侧的 `@WebMvcTest` / MockMvc 端到端控制器冒烟测试。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client/main.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

/// 端到端冒烟测试专用 API 替身类：屏蔽真实网络与本地端口依赖，确保 CI/本地离线稳定通过。
class _MockFlspApiClient extends Mock implements FlspApiClient {}

void main() {
  testWidgets(
    'FlspApp renders 3D portfolio shell, floating capsule navbar, and intro title',
    (WidgetTester tester) async {
      // 【Web 响应式测试关键】显式设定桌面端 `1440x900` 逻辑视口（Flutter 测试默认仅 800x600），
      // 确保完整展开桌面端顶部悬浮胶囊导航栏的全部章节按钮，并在 teardown 自动复位防污染后续用例！
      tester.view.physicalSize = const Size(1440, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      // 针对首屏自动触发的 3 个微服务请求完成打桩（ResumeBloc.started + VisitorCubit.loadInitial）
      final mockClient = _MockFlspApiClient();
      when(
        () => mockClient.fetchResumeBundle(),
      ).thenAnswer((_) async => DemoResumeData.bundle);
      when(
        () => mockClient.fetchVisitorMessages(),
      ).thenAnswer((_) async => DemoResumeData.visitorMessages);
      when(() => mockClient.fetchProjectStats()).thenAnswer(
        (_) async => DemoResumeData.initialProjectStats.values.toList(),
      );

      // 【Widget】FlspApp（自定义根应用组件）：通过 `apiClient` 注入测试替身，完整挂载 Bloc + GoRouter + 3D 舞台
      await tester.pumpWidget(FlspApp(apiClient: mockClient));
      // 【强制避坑】显式推进固定时长帧，严禁使用 `pumpAndSettle()`——
      // 因为 3D 舞台背景呼吸动画 `_ambientController` 是无限循环 `repeat()` 的，`pumpAndSettle` 会永不结束并超时失败！
      await tester.pump(const Duration(milliseconds: 100));

      // 断言顶部悬浮胶囊导航栏品牌名、Stage 1 大标题及桌面端章节入口均正常渲染
      expect(find.text('eneisyou'), findsOneWidget);
      expect(find.text('About Eneisyou'), findsOneWidget);
      expect(find.text('01 项目'), findsOneWidget);
      expect(find.text('AI 分身'), findsOneWidget);
    },
  );
}
