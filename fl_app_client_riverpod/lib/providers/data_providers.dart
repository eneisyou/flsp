// =============================================================================
// 【文件定位】Riverpod 全局依赖与业务用例装配文件（fl_app_client_riverpod/lib/providers/data_providers.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 DI / Provider 装配层（`providers/`），统一提供后端地址、HTTP 客户端、三大数据仓储与五大业务用例。
// - 【作用与原理】
//   本应用完全不引入 `get_it` 与 `injectable`，而是直接利用 Riverpod 代码生成注解 `@Riverpod(keepAlive: true)`
//   组成一张编译期类型安全的依赖注入图：
//   1. 环境地址层：优先读取编译期 `--dart-define=API_BASE_URL` 统一单体入口（以及可选的三个分域覆写变量），
//      未显式传入时再按 `--dart-define=FLSP_ENV`（默认 `'dev'`）自动切换本地单体 `http://localhost:8080` 或线上域名 `https://api.eneisyou.me`；
//   2. 网络客户端层：`flspApiClientProvider` 订阅三个地址 Provider，构造全应用共用的一份 `FlspApiClient`（含 Dio 连接池）；
//   3. 数据仓储层：三个仓储 Provider 订阅 `flspApiClientProvider`，分别创建并常驻缓存 `ResumeRepository`、`VisitorRepository`、`TwinRepository`；
//   4. 业务用例层：五个纯 Dart 业务用例 Provider 订阅各自依赖的仓储 Provider，对外提供无状态或只读引用的用例实例。
// - 【对比学习】
//   * 在 `fl_app_client_bloc/lib/di/injection.dart` 与 `fl_app_client_cubit/lib/di/injection.dart` 中，
//     必须借助 `get_it` + `injectable` 注册单例并在 `main()` 显式调用 `configureDependencies()`；
//   * 在本应用中，所有依赖通过 `ref.watch(...)` 声明，缺失依赖或类型不匹配在编译阶段就会报错，
//     单元测试也只需在 `ProviderContainer(overrides: [...])` 或 `ProviderScope(overrides: [...])` 里替换最底层仓储，
//     不需要重置全局静态容器。
// - 【调用链路】
//   * 上游配置来源：构建命令行注入的 `--dart-define=API_BASE_URL`（见 `.github/workflows/sit.yaml` 与 `.github/workflows/uat.yaml`）、
//     `FLSP_ENV` 及可选分域覆写变量；
//   * 下游消费方：
//     - `fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart`；
//     - `fl_app_client_riverpod/lib/features/visitor/provider/visitor_provider.dart`；
//     - `fl_app_client_riverpod/lib/features/twin/provider/twin_chat_provider.dart`；
//     - `fl_app_client_riverpod/test/riverpod_suite_test.dart` 与 `fl_app_client_riverpod/test/widget_test.dart`（测试覆写点）。
// - 【数据流向】
//   `API_BASE_URL` / `FLSP_ENV` ──▶ `apiBaseUrlProvider` ──▶ 三个分域 `BaseUrlProvider`
//   ──▶ `flspApiClientProvider` ──▶ 三个 `RepositoryProvider` ──▶ 五个 `UseCaseProvider` ──▶ 各业务 `Notifier` / 派生 Provider。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `FlspApiClient`、`ResumeRepository`、`VisitorRepository` 与 `TwinRepository`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Riverpod 代码生成注解库，获取 `@Riverpod` 注解与依赖图句柄类型 `Ref`。
import 'package:riverpod_annotation/riverpod_annotation.dart';

// 引入本应用 Domain 层的 5 个纯 Dart 业务用例，由下方第 3 分区统一装配为常驻 Provider。
import '../domain/usecases/ask_digital_twin_use_case.dart';
import '../domain/usecases/filter_skills_by_category_use_case.dart';
import '../domain/usecases/load_resume_overview_use_case.dart';
import '../domain/usecases/submit_visitor_inquiry_use_case.dart';
import '../domain/usecases/toggle_project_like_use_case.dart';

// 【规则级别】《框架强制》 引入 `dart run build_runner build` 由 `riverpod_generator` 自动生成的 Provider 定义文件，严禁手动编辑 `.g.dart`。
part 'data_providers.g.dart';

// 【分区】一、编译期环境配置与后端服务地址

/// 编译期环境标识常量：本地开发默认为 `'dev'`，线上发布打包时通过 `--dart-define=FLSP_ENV=prod` 切换为 `'prod'`。
const String flspEnv = String.fromEnvironment('FLSP_ENV', defaultValue: 'dev');

/// 编译期模块化单体统一 API 根地址（`--dart-define=API_BASE_URL=...`）：
/// 后端收口为双静态模块化单体容器（GCP `sp-app-flsp-mybatis` / 阿里云 `sp-app-flsp-jpa`）后，
/// 本地默认连 `http://localhost:8080`，线上未覆写时默认连 `https://api.eneisyou.me`，
/// `.github/workflows/sit.yaml` 与 `.github/workflows/uat.yaml` 均通过注入此变量切换目标后端入口。
const String apiBaseUrlOverride = String.fromEnvironment('API_BASE_URL');

/// 可选分域覆写简历接口根地址（`--dart-define=RESUME_API_BASE_URL=...`）；未传时自动复用 `apiBaseUrlProvider`。
const String resumeApiBaseUrlOverride = String.fromEnvironment(
  'RESUME_API_BASE_URL',
);

/// 可选分域覆写访客接口根地址（`--dart-define=VISITOR_API_BASE_URL=...`）；未传时自动复用 `apiBaseUrlProvider`。
const String visitorApiBaseUrlOverride = String.fromEnvironment(
  'VISITOR_API_BASE_URL',
);

/// 可选分域覆写 AI 数字分身接口根地址（`--dart-define=TWIN_API_BASE_URL=...`）；未传时自动复用 `apiBaseUrlProvider`。
const String twinApiBaseUrlOverride = String.fromEnvironment(
  'TWIN_API_BASE_URL',
);

/// 提供模块化单体统一后端地址（生成 `apiBaseUrlProvider`）：优先使用 `--dart-define=API_BASE_URL`，未传时按 `flspEnv` 在本地 8080 与线上域名间切换。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：让 `riverpod_generator` 自动生成全局常驻单例 `apiBaseUrlProvider`，在整个 `ProviderScope` 存活期内不会因暂时无人监听而被自动回收；
// - 等效写法：不使用代码生成时，完全等效于手写 `final apiBaseUrlProvider = Provider<String>((ref) => ...);`；
//   与简写 `@riverpod`（其本质是 `const Riverpod(keepAlive: false)`，等价于 `Provider.autoDispose`）的区别在于本注解显式关闭自动释放；
// - 选用理由：基础配置与底层连接池类单例应当常驻缓存，避免路由切换导致重复构造。
@Riverpod(keepAlive: true)
String apiBaseUrl(
  // Riverpod 依赖图句柄，由框架在首次读取 `apiBaseUrlProvider` 时自动传入（本函数读取编译期常量，暂未消费 `ref`）。
  Ref ref,
) => apiBaseUrlOverride.isNotEmpty
    ? apiBaseUrlOverride
    : (flspEnv == 'prod' ? 'https://api.eneisyou.me' : 'http://localhost:8080');

/// 提供简历接口根地址（生成 `resumeBaseUrlProvider`）：优先读取独立覆写 `RESUME_API_BASE_URL`，否则自动订阅并复用 `apiBaseUrlProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `resumeBaseUrlProvider`，等效于手写非 autoDispose 的 `Provider<String>`。
@Riverpod(keepAlive: true)
String resumeBaseUrl(
  // Riverpod 依赖图句柄，用于通过 `ref.watch(apiBaseUrlProvider)` 订阅统一单体后端地址。
  Ref ref,
) => resumeApiBaseUrlOverride.isNotEmpty
    ? resumeApiBaseUrlOverride
    : ref.watch(apiBaseUrlProvider);

/// 提供访客互动接口根地址（生成 `visitorBaseUrlProvider`）：优先读取独立覆写 `VISITOR_API_BASE_URL`，否则自动订阅并复用 `apiBaseUrlProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `visitorBaseUrlProvider`，等效于手写 `Provider<String>`。
@Riverpod(keepAlive: true)
String visitorBaseUrl(
  // Riverpod 依赖图句柄，用于通过 `ref.watch(apiBaseUrlProvider)` 订阅统一单体后端地址。
  Ref ref,
) => visitorApiBaseUrlOverride.isNotEmpty
    ? visitorApiBaseUrlOverride
    : ref.watch(apiBaseUrlProvider);

/// 提供 AI 数字分身接口根地址（生成 `twinBaseUrlProvider`）：优先读取独立覆写 `TWIN_API_BASE_URL`，否则自动订阅并复用 `apiBaseUrlProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `twinBaseUrlProvider`，等效于手写 `Provider<String>`。
@Riverpod(keepAlive: true)
String twinBaseUrl(
  // Riverpod 依赖图句柄，用于通过 `ref.watch(apiBaseUrlProvider)` 订阅统一单体后端地址。
  Ref ref,
) => twinApiBaseUrlOverride.isNotEmpty
    ? twinApiBaseUrlOverride
    : ref.watch(apiBaseUrlProvider);

// 【分区】二、全局共享 HTTP 客户端与三大数据仓储

/// 提供全应用唯一共享的远程 HTTP 客户端 `FlspApiClient`（定义于 `da_pkg_common/lib/src/client/flsp_api_client.dart`，生成 `flspApiClientProvider`）。
///
/// 【依赖来源】通过 `ref.watch` 同时订阅本文件的 `resumeBaseUrlProvider`、`visitorBaseUrlProvider` 与 `twinBaseUrlProvider`，
/// 任意地址在测试中被覆写时，依赖图会自动重建一份匹配新地址的 `FlspApiClient`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻单例 `flspApiClientProvider`（等效于手写 `Provider<FlspApiClient>`），
// 防止路由切换时反复释放和重建底层 Dio 连接池。
@Riverpod(keepAlive: true)
FlspApiClient flspApiClient(
  // Riverpod 依赖图句柄，用于订阅上方三个后端地址 Provider。
  Ref ref,
) => FlspApiClient(
  resumeBaseUrl: ref.watch(resumeBaseUrlProvider),
  visitorBaseUrl: ref.watch(visitorBaseUrlProvider),
  twinBaseUrl: ref.watch(twinBaseUrlProvider),
);

/// 提供简历与统计报表数据仓储 `ResumeRepository`（定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`，生成 `resumeRepositoryProvider`）。
///
/// 【调用链路】向上订阅 `flspApiClientProvider`；向下供 `loadResumeOverviewUseCaseProvider` 注入，
/// 并在 `test/riverpod_suite_test.dart` 与 `test/widget_test.dart` 中通过 `overrideWithValue` 替换为 Mock 仓储。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `resumeRepositoryProvider`，等效于手写 `Provider<ResumeRepository>`。
@Riverpod(keepAlive: true)
ResumeRepository resumeRepository(
  // Riverpod 依赖图句柄，用于取出本文件缓存的 `FlspApiClient` 单例。
  Ref ref,
) => ResumeRepository(ref.watch(flspApiClientProvider));

/// 提供访客留言墙与项目点赞数据仓储 `VisitorRepository`（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`，生成 `visitorRepositoryProvider`）。
///
/// 【调用链路】向上订阅 `flspApiClientProvider`；向下供 `VisitorNotifier.loadInitial` 与两个访客用例 Provider 消费。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `visitorRepositoryProvider`，等效于手写 `Provider<VisitorRepository>`。
@Riverpod(keepAlive: true)
VisitorRepository visitorRepository(
  // Riverpod 依赖图句柄，用于取出本文件缓存的 `FlspApiClient` 单例。
  Ref ref,
) => VisitorRepository(ref.watch(flspApiClientProvider));

/// 提供 AI 数字分身问答数据仓储 `TwinRepository`（定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`，生成 `twinRepositoryProvider`）。
///
/// 【调用链路】向上订阅 `flspApiClientProvider`；向下供 `askDigitalTwinUseCaseProvider` 消费。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `twinRepositoryProvider`，等效于手写 `Provider<TwinRepository>`。
@Riverpod(keepAlive: true)
TwinRepository twinRepository(
  // Riverpod 依赖图句柄，用于取出本文件缓存的 `FlspApiClient` 单例。
  Ref ref,
) => TwinRepository(ref.watch(flspApiClientProvider));

// 【分区】三、五大纯 Dart 业务用例（UseCase）Provider

/// 提供首屏简历总览加载用例 `LoadResumeOverviewUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/load_resume_overview_use_case.dart`，生成 `loadResumeOverviewUseCaseProvider`）。
///
/// 【依赖来源】通过 `ref.watch(resumeRepositoryProvider)` 订阅常驻简历仓储；当测试覆写 `resumeRepositoryProvider` 时，
/// Riverpod 会自动将模拟仓储注入新生成的本用例实例。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `loadResumeOverviewUseCaseProvider`，等效于手写 `Provider<LoadResumeOverviewUseCase>`。
@Riverpod(keepAlive: true)
LoadResumeOverviewUseCase loadResumeOverviewUseCase(
  // Riverpod 依赖图句柄，用于订阅 `resumeRepositoryProvider`。
  Ref ref,
) => LoadResumeOverviewUseCase(ref.watch(resumeRepositoryProvider));

/// 提供技能按分类筛选与排序用例 `FilterSkillsByCategoryUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/filter_skills_by_category_use_case.dart`，生成 `filterSkillsByCategoryUseCaseProvider`）。
///
/// 【依赖来源】本用例为无状态纯计算规则类，不依赖外部仓储，直接返回编译期常量实例，供 `resume_providers.dart` 的 `filteredSkills` 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `filterSkillsByCategoryUseCaseProvider`，等效于手写 `Provider<FilterSkillsByCategoryUseCase>`。
@Riverpod(keepAlive: true)
FilterSkillsByCategoryUseCase filterSkillsByCategoryUseCase(
  // Riverpod 依赖图句柄（本用例无外部依赖，无需调用 `ref`）。
  Ref ref,
) => const FilterSkillsByCategoryUseCase();

/// 提供访客留言校验与提交用例 `SubmitVisitorInquiryUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/submit_visitor_inquiry_use_case.dart`，生成 `submitVisitorInquiryUseCaseProvider`）。
///
/// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 订阅常驻访客仓储；向下供 `VisitorNotifier.submitMessage` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `submitVisitorInquiryUseCaseProvider`，等效于手写 `Provider<SubmitVisitorInquiryUseCase>`。
@Riverpod(keepAlive: true)
SubmitVisitorInquiryUseCase submitVisitorInquiryUseCase(
  // Riverpod 依赖图句柄，用于订阅 `visitorRepositoryProvider`。
  Ref ref,
) => SubmitVisitorInquiryUseCase(ref.watch(visitorRepositoryProvider));

/// 提供项目两阶段乐观点赞用例 `ToggleProjectLikeUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/toggle_project_like_use_case.dart`，生成 `toggleProjectLikeUseCaseProvider`）。
///
/// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 订阅常驻访客仓储；向下供 `VisitorNotifier.likeProject` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `toggleProjectLikeUseCaseProvider`，等效于手写 `Provider<ToggleProjectLikeUseCase>`。
@Riverpod(keepAlive: true)
ToggleProjectLikeUseCase toggleProjectLikeUseCase(
  // Riverpod 依赖图句柄，用于订阅 `visitorRepositoryProvider`。
  Ref ref,
) => ToggleProjectLikeUseCase(ref.watch(visitorRepositoryProvider));

/// 提供 AI 数字分身提问与回复组装用例 `AskDigitalTwinUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/ask_digital_twin_use_case.dart`，生成 `askDigitalTwinUseCaseProvider`）。
///
/// 【依赖来源】通过 `ref.watch(twinRepositoryProvider)` 订阅常驻数字分身仓储；向下供 `TwinChatNotifier.askQuestion` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `askDigitalTwinUseCaseProvider`，等效于手写 `Provider<AskDigitalTwinUseCase>`。
@Riverpod(keepAlive: true)
AskDigitalTwinUseCase askDigitalTwinUseCase(
  // Riverpod 依赖图句柄，用于订阅 `twinRepositoryProvider`。
  Ref ref,
) => AskDigitalTwinUseCase(ref.watch(twinRepositoryProvider));
