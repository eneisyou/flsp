// =============================================================================
// 【文件定位】Cubit 客户端官方跨端全栈端到端测试（fl_app_client_cubit/integration_test/app_e2e_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端系统集成测试层（SIT / E2E），在真实 Chrome 浏览器中端到端驱动编译后的
//   `fl_app_client_cubit` 与运行中的真实 Spring Boot 4 模块化单体容器联调验收。
// - 【作用与原理】
//   1. 通过 `configureDependencies(env: envName)` 读取编译期 `--dart-define=FLSP_ENV` 与
//      `--dart-define=API_BASE_URL` 装配真实的 `get_it` 容器、HTTP 客户端、三大仓储、五个领域用例
//      与三个 Cubit（不使用任何模拟仓储）；
//   2. 依次模拟真实访客完成三条核心全栈业务链路：
//      - 打开「01 项目」-> 进入 `flsp-monorepo` 详情 -> 执行项目点赞 -> 返回主长卷；
//      - 跳转「联系/留言」表单 -> 填写带时间戳标记的留言并提交 -> 断言返回 `remoteSubmitFeedback`
//        且明确断言不存在 `demoSubmitFeedback`（彻底杜绝后端挂掉走离线降级却测试假绿）；
//      - 点击顶部「AI 分身」入口 -> 发送关于双云模块化单体架构的问题 -> 断言回答气泡附带真实后端
//        工具调用标签 `@Tool resume_module_api.get_bundle`（验证 `sp_svc_twin_r4j` / `sp_svc_twin_vt`
//        通过 Java 接口直调 `ResumeModuleApi` 并返回真实回答）。
// - 【调用链路】
//   * 触发方式：由 `.github/workflows/sit.yaml` 在 Runner 2 中与 `sp-app-flsp-jpa` 容器配对执行
//     `flutter drive --driver=test_driver/integration_test.dart --target=integration_test/app_e2e_test.dart -d chrome`；
//   * 协作驱动：`fl_app_client_cubit/test_driver/integration_test.dart`；
//   * 被测入口：`fl_app_client_cubit/lib/main.dart`（`FlspApp`）与 `fl_app_client_cubit/lib/di/injection.dart`。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），用于校验 `FlspApiClient` 注册状态
// 以及断言 `VisitorRepository.remoteSubmitFeedback` 与 `VisitorRepository.demoSubmitFeedback` 文案常量。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入本应用的 `get_it` 依赖容器与初始化入口（`fl_app_client_cubit/lib/di/injection.dart`）。
import 'package:fl_app_client_cubit/di/injection.dart';
// 引入本应用根入口组件 `FlspApp`（`fl_app_client_cubit/lib/main.dart`）。
import 'package:fl_app_client_cubit/main.dart';
// 引入共享展示组件包（`fl_pkg_widget/lib/fl_pkg_widget.dart`），提供跨三端统一的 `FlspTestKeys` 定位键。
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
// 引入 Flutter 测试框架，提供 `testWidgets`、`WidgetTester`、`Finder`、`find`、`expect`。
import 'package:flutter_test/flutter_test.dart';
// 引入 `injectable` 包，读取内置默认环境名常量 `Environment.dev`。
import 'package:injectable/injectable.dart';
// 引入 Flutter 官方跨端集成测试框架，提供真机/真浏览器绑定 `IntegrationTestWidgetsFlutterBinding`。
import 'package:integration_test/integration_test.dart';

// 【分区】真浏览器异步轮询等待辅助函数

/// 按固定步长循环推进渲染帧，直到目标组件出现在组件树中或超过超时阈值后抛出失败断言。
///
/// 【避坑提醒】不能使用 `tester.pumpAndSettle()`：因为 3D 舞台背景带有无限循环呼吸动画，
/// 且 `NarrativeScrollController.stepFrame` 会把单帧间隔封顶在 `0.05s`（50ms），
/// 因此此处统一采用 `50ms` 步长推进，确保每一帧都能完整推进 3D 飞行与真实网络等待。
Future<void> _pumpUntilFound(
  // Flutter 集成测试驱动器，来自下方 `testWidgets` 回调参数。
  WidgetTester tester,
  // 目标界面组件的查找器（如按 `FlspTestKeys` 或提示文案定位），由各测试步骤传入。
  Finder finder, {
  // 最长等待时间，默认 20 秒以兼容真实网络与 AI 问答响应耗时。
  Duration timeout = const Duration(seconds: 20),
  // 每次循环推进渲染的步长间隔，默认 50 毫秒（匹配 `NarrativeScrollController.stepFrame` 上限）。
  Duration step = const Duration(milliseconds: 50),
}) async {
  // 计算本次轮询的绝对截止时间点。
  final deadline = DateTime.now().add(timeout);
  // 在未超时前持续以固定步长推进帧渲染并检查目标元素是否已经挂载可见。
  while (DateTime.now().isBefore(deadline)) {
    await tester.pump(step);
    if (finder.evaluate().isNotEmpty) {
      return;
    }
  }
  // 超过截止时间仍未找到时，执行标准断言输出详细的缺失组件诊断信息并令用例失败。
  expect(finder, findsOneWidget);
}

/// 持续按 `50ms` 帧步长推进渲染，直到目标组件进入可视视口、可命中点击且中心坐标连续 3 帧保持静止。
///
/// 【作用与原理】`PortfolioShellView` 桌面端通过 `OverflowBox + Transform.translate` 同时挂载四个专栏，
/// 仅检查 `finder.evaluate().isNotEmpty` 会在 3D 滚轮飞行尚未到位时提前命中视口外控件；
/// 结合 `finder.hitTestable()` 与中心坐标稳定性校验可确保每次点击和输入都精准落在已就位的面板上。
Future<void> _pumpUntilSettledHitTestable(
  // Flutter 集成测试驱动器。
  WidgetTester tester,
  // 目标可交互控件的查找器。
  Finder finder, {
  // 最长等待超时时间（默认 20 秒）。
  Duration timeout = const Duration(seconds: 20),
  // 单次帧推进步长（默认 50 毫秒）。
  Duration step = const Duration(milliseconds: 50),
}) async {
  final hitFinder = finder.hitTestable();
  final deadline = DateTime.now().add(timeout);
  Offset? previousCenter;
  var stableFrames = 0;

  while (DateTime.now().isBefore(deadline)) {
    await tester.pump(step);
    if (hitFinder.evaluate().isEmpty) {
      previousCenter = null;
      stableFrames = 0;
      continue;
    }
    final center = tester.getCenter(hitFinder.first);
    if (previousCenter != null && (center - previousCenter).distance < 0.5) {
      stableFrames++;
      if (stableFrames >= 3) {
        return;
      }
    } else {
      stableFrames = 0;
    }
    previousCenter = center;
  }
  expect(hitFinder, findsOneWidget);
}

/// 持续按 `50ms` 步长推进渲染，直到目标组件（如退场中的右侧项目详情覆盖层）彻底从组件树卸载。
Future<void> _pumpUntilGone(
  // Flutter 集成测试驱动器。
  WidgetTester tester,
  // 待等待退场销毁的控件查找器。
  Finder finder, {
  // 最长等待超时时间（默认 10 秒）。
  Duration timeout = const Duration(seconds: 10),
  // 单次帧推进步长（默认 50 毫秒）。
  Duration step = const Duration(milliseconds: 50),
}) async {
  final deadline = DateTime.now().add(timeout);
  while (DateTime.now().isBefore(deadline)) {
    await tester.pump(step);
    if (finder.evaluate().isEmpty) {
      return;
    }
  }
  expect(finder, findsNothing);
}

/// 等待目标组件进入可视区域、可命中点击且转场动画位置稳定后再执行点击。
Future<void> _tapWhenReady(
  // Flutter 集成测试驱动器。
  WidgetTester tester,
  // 目标可点击控件的查找器。
  Finder finder,
) async {
  await _pumpUntilSettledHitTestable(tester, finder);
  await tester.tap(finder.hitTestable().first);
  await tester.pump(const Duration(milliseconds: 50));
}

/// 等待目标输入框进入可视区域、可命中聚焦且转场动画位置稳定后再键入文本。
Future<void> _enterTextWhenReady(
  // Flutter 集成测试驱动器。
  WidgetTester tester,
  // 目标输入框控件的查找器。
  Finder finder,
  // 要键入输入框的文本内容。
  String text,
) async {
  await _pumpUntilSettledHitTestable(tester, finder);
  await tester.enterText(finder.hitTestable().first, text);
  await tester.pump(const Duration(milliseconds: 50));
}

// 【分区】全栈在线 E2E 验收测试主入口

/// 启动 Cubit 客户端真实浏览器全栈端到端验收测试。
void main() {
  // 初始化 `integration_test` 绑定，接管浏览器事件分发并向外部 `flutter drive` 进程回传测试结果。
  IntegrationTestWidgetsFlutterBinding.ensureInitialized();

  testWidgets(
    'Cubit client completes full-stack online journey (projects, real visitor submit, online AI twin)',
    (
      // Flutter 集成测试驱动器，用于在真实 Chrome 页面中模拟点击、输入和等待接口返回。
      WidgetTester tester,
    ) async {
      // 读取编译期环境名（默认 `'dev'`）；后端根地址由 `injection.dart` 中的 `API_BASE_URL` 统一覆盖指向待测容器。
      const envName = String.fromEnvironment(
        'FLSP_ENV',
        defaultValue: Environment.dev,
      );
      // 首次运行时装配真实 `get_it` 容器；若容器已注册则跳过防止重复注册异常。
      if (!getIt.isRegistered<FlspApiClient>()) {
        configureDependencies(env: envName);
      }

      // 不传模拟仓储直接挂载生产态 `FlspApp`，让全部请求走真实 HTTP 连向后端单体容器。
      await tester.pumpWidget(const FlspApp());
      // 等待首屏渲染完成、顶部「AI 分身」CTA 按钮可点击。
      await _pumpUntilSettledHitTestable(
        tester,
        find.byKey(FlspTestKeys.navTwinCta),
      );

      // 第一段验收：点击导航「01 项目」滚至作品集 -> 打开 `flsp-monorepo` 详情 -> 点赞 -> 返回首页。
      await _tapWhenReady(
        tester,
        find.byKey(FlspTestKeys.navChapter('projects')),
      );
      await _tapWhenReady(
        tester,
        find.byKey(FlspTestKeys.projectRow('flsp-monorepo')),
      );
      await _tapWhenReady(
        tester,
        find.byKey(FlspTestKeys.projectDetailLikeButton),
      );
      // 分 6 步推进 300ms 让两阶段乐观点赞的后端同步请求完成。
      for (var i = 0; i < 6; i++) {
        await tester.pump(const Duration(milliseconds: 50));
      }

      // 点击返回按钮关闭右侧项目详情覆盖层，等待退场完成恢复四专栏视图。
      await _tapWhenReady(
        tester,
        find.byKey(FlspTestKeys.projectDetailBackButton),
      );
      await _pumpUntilGone(
        tester,
        find.byKey(FlspTestKeys.projectDetailBackButton),
      );

      // 第二段验收：跳转联系/留言区 -> 等待专栏滑入到位后输入带唯一时间戳的真实留言并提交 -> 强制校验走了远端真实落库。
      await _tapWhenReady(
        tester,
        find.byKey(FlspTestKeys.navChapter('contact')),
      );
      // 生成带毫秒时间戳的唯一验收标记，方便排查后端数据库中的本次测试写入记录。
      final marker = 'E2E-Cubit-${DateTime.now().millisecondsSinceEpoch}';
      await _enterTextWhenReady(
        tester,
        find.byKey(FlspTestKeys.visitorNameField),
        'Cubit E2E 验收官',
      );
      await _enterTextWhenReady(
        tester,
        find.byKey(FlspTestKeys.visitorCompanyField),
        'Tokyo Cloud E2E',
      );
      await _enterTextWhenReady(
        tester,
        find.byKey(FlspTestKeys.visitorContentField),
        '来自 Cubit 官方 integration_test 的全栈真实提交验证：$marker',
      );
      await _tapWhenReady(tester, find.byKey(FlspTestKeys.visitorSubmitButton));
      // 等待底部悬浮提示条展示远端提交成功回执文案。
      await _pumpUntilFound(
        tester,
        find.text(VisitorRepository.remoteSubmitFeedback),
      );
      // 明确拒绝离线演示回执文案，确保本次提交真正打通了后端访客接口与 PostgreSQL 落库。
      expect(find.text(VisitorRepository.demoSubmitFeedback), findsNothing);

      // 第三段验收：点击顶部「AI 分身」入口 -> 等待专栏滑入到位后发送架构提问 -> 断言界面出现真实后端工具调用徽标。
      await _tapWhenReady(tester, find.byKey(FlspTestKeys.navTwinCta));
      await _enterTextWhenReady(
        tester,
        find.byKey(FlspTestKeys.twinInputField),
        '请介绍一下 flsp 的双云模块化单体架构',
      );
      await _tapWhenReady(tester, find.byKey(FlspTestKeys.twinSendButton));
      // 断言收到真实后端数字分身模块（`sp_svc_twin_r4j` / `sp_svc_twin_vt`）返回的 `@Tool` 调用标识。
      await _pumpUntilFound(
        tester,
        find.text('@Tool resume_module_api.get_bundle'),
      );
    },
  );
}
