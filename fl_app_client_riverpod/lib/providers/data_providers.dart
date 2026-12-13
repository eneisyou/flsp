// =============================================================================
// 【文件定位】Riverpod 全局依赖与业务用例装配文件（fl_app_client_riverpod/lib/providers/data_providers.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 DI / Provider 装配层（providers/），同时负责提供配置地址、网络客户端、三大数据仓储与五大业务用例。
// - 【作用与原理】
//   本应用完全不引入 `get_it` 和 `injectable`，而是直接用 Riverpod 提供的 `@Riverpod(keepAlive: true)` 函数
//   组成一张编译期检查的依赖关系图：
//   1. 环境地址 Provider 优先读取编译期 `--dart-define=API_BASE_URL` 统一单体地址（以及可选的分域覆写
//      `RESUME_API_BASE_URL` / `VISITOR_API_BASE_URL` / `TWIN_API_BASE_URL`），未显式传入时再依据
//      `--dart-define=FLSP_ENV=prod`（默认 `'dev'`）决定连本地单体 `http://localhost:8080` 还是线上统一域名 `https://api.eneisyou.me`；
//   2. `flspApiClientProvider` 监听三个地址 Provider，创建全应用共用的一份 `FlspApiClient`；
//   3. 三个仓储 Provider 监听 `flspApiClientProvider`，分别创建并常驻缓存 `ResumeRepository`、`VisitorRepository`、`TwinRepository`；
//   4. 五个业务用例 Provider 监听各自需要的仓储 Provider，创建并常驻缓存五个纯 Dart 业务用例，供页面状态控制器直接调用。
// - 【对比学习】
//   * 在 `fl_app_client_bloc` 与 `fl_app_client_cubit` 中，需要在 `lib/di/injection.dart` 里用 `get_it` + `injectable`
//     注册单例，并在 `main()` 里显式调用 `configureDependencies()`；
//   * 在本应用中，所有依赖都通过 `ref.watch(...)` 声明，编译期就能检查类型和缺失依赖，而且单元测试只需用
//     `ProviderContainer(overrides: [...])` 就能替换任意一层（仓储或用例），不需要动任何全局单例。
// - 【调用链路】
//   * 上游配置来源：Dart 编译期环境变量 `FLSP_ENV`；
//   * 下游消费方：`resume_providers.dart`、`visitor_provider.dart`、`twin_chat_provider.dart` 以及全部测试文件。
// - 【数据流向】
//   `FLSP_ENV` ──▶ 三个 `BaseUrlProvider` ──▶ `flspApiClientProvider`
//   ──▶ 三个 `RepositoryProvider` ──▶ 五个 `UseCaseProvider` ──▶ 各个业务 `Notifier` / 派生 Provider。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../domain/usecases/ask_digital_twin_use_case.dart';
import '../domain/usecases/filter_skills_by_category_use_case.dart';
import '../domain/usecases/load_resume_overview_use_case.dart';
import '../domain/usecases/submit_visitor_inquiry_use_case.dart';
import '../domain/usecases/toggle_project_like_use_case.dart';

// 【规则级别】《框架强制》 引入由 `riverpod_generator` 自动生成的 Provider 定义文件，严禁手动修改 `.g.dart`。
part 'data_providers.g.dart';

// 【分区】一、编译期环境配置与后端服务地址

/// 编译期环境标识常量：本地开发默认为 `'dev'`，线上打包时通过 `--dart-define=FLSP_ENV=prod` 切换为 `'prod'`。
const String flspEnv = String.fromEnvironment('FLSP_ENV', defaultValue: 'dev');

/// 编译期模块化单体统一 API 根地址（`--dart-define=API_BASE_URL=...`）：
/// 后端收口为双静态模块化单体容器（GCP `sp-app-flsp-mybatis` / 阿里云 `sp-app-flsp-jpa`）后，本地默认 `http://localhost:8080`，线上默认 `https://api.eneisyou.me`，
/// 双云构建只需注入各自 Cloud Run / FC 3.0 域名这一项变量即可。
const String apiBaseUrlOverride = String.fromEnvironment('API_BASE_URL');

/// 可选分域覆写（向下兼容独立调试）：未传时统一回退至 `apiBaseUrlProvider`。
const String resumeApiBaseUrlOverride = String.fromEnvironment(
  'RESUME_API_BASE_URL',
);

/// 可选分域覆写访客接口地址（未传时统一回退至 `apiBaseUrlProvider`）。
const String visitorApiBaseUrlOverride = String.fromEnvironment(
  'VISITOR_API_BASE_URL',
);

/// 可选分域覆写 AI 数字分身接口地址（未传时统一回退至 `apiBaseUrlProvider`）。
const String twinApiBaseUrlOverride = String.fromEnvironment(
  'TWIN_API_BASE_URL',
);

/// 提供模块化单体统一后端地址：优先读取 `--dart-define=API_BASE_URL`，未传时按 `flspEnv` 切换本地 `8080` 或线上域名。
@Riverpod(keepAlive: true)
String apiBaseUrl(Ref ref) => apiBaseUrlOverride.isNotEmpty
    ? apiBaseUrlOverride
    : (flspEnv == 'prod' ? 'https://api.eneisyou.me' : 'http://localhost:8080');

/// 提供简历接口根地址：优先读取独立覆写 `RESUME_API_BASE_URL`，否则自动复用 `apiBaseUrlProvider`。
@Riverpod(keepAlive: true)
String resumeBaseUrl(Ref ref) => resumeApiBaseUrlOverride.isNotEmpty
    ? resumeApiBaseUrlOverride
    : ref.watch(apiBaseUrlProvider);

/// 提供访客互动接口根地址：优先读取独立覆写 `VISITOR_API_BASE_URL`，否则自动复用 `apiBaseUrlProvider`。
@Riverpod(keepAlive: true)
String visitorBaseUrl(Ref ref) => visitorApiBaseUrlOverride.isNotEmpty
    ? visitorApiBaseUrlOverride
    : ref.watch(apiBaseUrlProvider);

/// 提供 AI 数字分身接口根地址：优先读取独立覆写 `TWIN_API_BASE_URL`，否则自动复用 `apiBaseUrlProvider`。
@Riverpod(keepAlive: true)
String twinBaseUrl(Ref ref) => twinApiBaseUrlOverride.isNotEmpty
    ? twinApiBaseUrlOverride
    : ref.watch(apiBaseUrlProvider);

// 【分区】二、全局共享 HTTP 客户端与三大数据仓储

/// 提供全应用唯一共享的远程 HTTP 客户端 `FlspApiClient`（定义于 `da_pkg_common/lib/src/client/flsp_api_client.dart`）。
///
/// 【依赖来源】
/// - `ref.watch(resumeBaseUrlProvider)`：来自本文件 `resumeBaseUrl(Ref ref)` 创建并缓存的简历服务地址；
/// - `ref.watch(visitorBaseUrlProvider)`：来自本文件 `visitorBaseUrl(Ref ref)` 创建并缓存的访客服务地址；
/// - `ref.watch(twinBaseUrlProvider)`：来自本文件 `twinBaseUrl(Ref ref)` 创建并缓存的数字分身服务地址；
/// Riverpod 依赖图会自动追踪这三项地址，任意地址被测试覆写或刷新时都会重建一份匹配的客户端。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻单例 `flspApiClientProvider`，
//   避免切换页面时反复销毁和重建底层 Dio 连接池。
@Riverpod(keepAlive: true)
FlspApiClient flspApiClient(Ref ref) => FlspApiClient(
  resumeBaseUrl: ref.watch(resumeBaseUrlProvider),
  visitorBaseUrl: ref.watch(visitorBaseUrlProvider),
  twinBaseUrl: ref.watch(twinBaseUrlProvider),
);

/// 提供简历与统计报表数据仓储 `ResumeRepository`（定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`）。
///
/// 【依赖来源】通过 `ref.watch(flspApiClientProvider)` 从本文件 `flspApiClient(Ref ref)` 取出全局唯一 HTTP 客户端；
/// 生成的 `resumeRepositoryProvider` 供 `loadResumeOverviewUseCaseProvider` 订阅，并在测试中通过 `overrideWithValue` 替换为模拟对象。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：将 `resumeRepositoryProvider` 设为常驻缓存。
@Riverpod(keepAlive: true)
ResumeRepository resumeRepository(Ref ref) =>
    ResumeRepository(ref.watch(flspApiClientProvider));

/// 提供访客留言墙与项目点赞数据仓储 `VisitorRepository`（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`）。
///
/// 【依赖来源】通过 `ref.watch(flspApiClientProvider)` 从本文件 `flspApiClient(Ref ref)` 取出共享 HTTP 客户端；
/// 生成的 `visitorRepositoryProvider` 供 `VisitorNotifier` 与两个访客用例 Provider 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：将 `visitorRepositoryProvider` 设为常驻缓存。
@Riverpod(keepAlive: true)
VisitorRepository visitorRepository(Ref ref) =>
    VisitorRepository(ref.watch(flspApiClientProvider));

/// 提供 AI 数字分身问答数据仓储 `TwinRepository`（定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`）。
///
/// 【依赖来源】通过 `ref.watch(flspApiClientProvider)` 从本文件 `flspApiClient(Ref ref)` 取出共享 HTTP 客户端；
/// 生成的 `twinRepositoryProvider` 供 `askDigitalTwinUseCaseProvider` 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：将 `twinRepositoryProvider` 设为常驻缓存。
@Riverpod(keepAlive: true)
TwinRepository twinRepository(Ref ref) =>
    TwinRepository(ref.watch(flspApiClientProvider));

// 【分区】三、五大纯 Dart 业务用例（UseCase）Provider

/// 提供首屏简历总览加载用例 `LoadResumeOverviewUseCase`（定义于 `lib/domain/usecases/load_resume_overview_use_case.dart`）。
///
/// 【依赖来源】通过 `ref.watch(resumeRepositoryProvider)` 从本文件 `resumeRepository(Ref ref)` 获取常驻仓储实例；
/// Riverpod 会在测试覆写 `resumeRepositoryProvider` 时自动把模拟仓储传进这个新创建的用例里。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `loadResumeOverviewUseCaseProvider`。
@Riverpod(keepAlive: true)
LoadResumeOverviewUseCase loadResumeOverviewUseCase(Ref ref) =>
    LoadResumeOverviewUseCase(ref.watch(resumeRepositoryProvider));

/// 提供技能按分类筛选与排序用例 `FilterSkillsByCategoryUseCase`（定义于 `lib/domain/usecases/filter_skills_by_category_use_case.dart`）。
///
/// 【依赖来源】本用例属于无状态纯计算规则类，不依赖外部仓储；由本函数直接返回编译期常量实例，
/// 生成的 `filterSkillsByCategoryUseCaseProvider` 供 `resume_providers.dart` 中的 `filteredSkills` 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `filterSkillsByCategoryUseCaseProvider`。
@Riverpod(keepAlive: true)
FilterSkillsByCategoryUseCase filterSkillsByCategoryUseCase(Ref ref) =>
    const FilterSkillsByCategoryUseCase();

/// 提供访客留言校验与提交用例 `SubmitVisitorInquiryUseCase`（定义于 `lib/domain/usecases/submit_visitor_inquiry_use_case.dart`）。
///
/// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 从本文件 `visitorRepository(Ref ref)` 获取常驻访客仓储；
/// 生成的 `submitVisitorInquiryUseCaseProvider` 供 `VisitorNotifier.submitMessage` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `submitVisitorInquiryUseCaseProvider`。
@Riverpod(keepAlive: true)
SubmitVisitorInquiryUseCase submitVisitorInquiryUseCase(Ref ref) =>
    SubmitVisitorInquiryUseCase(ref.watch(visitorRepositoryProvider));

/// 提供项目两阶段乐观点赞用例 `ToggleProjectLikeUseCase`（定义于 `lib/domain/usecases/toggle_project_like_use_case.dart`）。
///
/// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 从本文件 `visitorRepository(Ref ref)` 获取常驻访客仓储；
/// 生成的 `toggleProjectLikeUseCaseProvider` 供 `VisitorNotifier.likeProject` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `toggleProjectLikeUseCaseProvider`。
@Riverpod(keepAlive: true)
ToggleProjectLikeUseCase toggleProjectLikeUseCase(Ref ref) =>
    ToggleProjectLikeUseCase(ref.watch(visitorRepositoryProvider));

/// 提供 AI 数字分身提问与回复组装用例 `AskDigitalTwinUseCase`（定义于 `lib/domain/usecases/ask_digital_twin_use_case.dart`）。
///
/// 【依赖来源】通过 `ref.watch(twinRepositoryProvider)` 从本文件 `twinRepository(Ref ref)` 获取常驻数字分身仓储；
/// 生成的 `askDigitalTwinUseCaseProvider` 供 `TwinChatNotifier.askQuestion` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `askDigitalTwinUseCaseProvider`。
@Riverpod(keepAlive: true)
AskDigitalTwinUseCase askDigitalTwinUseCase(Ref ref) =>
    AskDigitalTwinUseCase(ref.watch(twinRepositoryProvider));
