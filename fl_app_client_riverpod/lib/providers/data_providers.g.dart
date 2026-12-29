// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'data_providers.dart';

// **************************************************************************
// RiverpodGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// ignore_for_file: type=lint, type=warning
/// 提供模块化单体统一后端地址（生成 `apiBaseUrlProvider`）：优先使用 `--dart-define=API_BASE_URL`，未传时按 `flspEnv` 在本地 8080 与线上域名间切换。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：让 `riverpod_generator` 自动生成全局常驻单例 `apiBaseUrlProvider`，在整个 `ProviderScope` 存活期内不会因暂时无人监听而被自动回收；
// - 等效写法：不使用代码生成时，完全等效于手写 `final apiBaseUrlProvider = Provider<String>((ref) => ...);`；
//   与简写 `@riverpod`（其本质是 `const Riverpod(keepAlive: false)`，等价于 `Provider.autoDispose`）的区别在于本注解显式关闭自动释放；
// - 选用理由：基础配置与底层连接池类单例应当常驻缓存，避免路由切换导致重复构造。

@ProviderFor(apiBaseUrl)
final apiBaseUrlProvider = ApiBaseUrlProvider._();

/// 提供模块化单体统一后端地址（生成 `apiBaseUrlProvider`）：优先使用 `--dart-define=API_BASE_URL`，未传时按 `flspEnv` 在本地 8080 与线上域名间切换。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：让 `riverpod_generator` 自动生成全局常驻单例 `apiBaseUrlProvider`，在整个 `ProviderScope` 存活期内不会因暂时无人监听而被自动回收；
// - 等效写法：不使用代码生成时，完全等效于手写 `final apiBaseUrlProvider = Provider<String>((ref) => ...);`；
//   与简写 `@riverpod`（其本质是 `const Riverpod(keepAlive: false)`，等价于 `Provider.autoDispose`）的区别在于本注解显式关闭自动释放；
// - 选用理由：基础配置与底层连接池类单例应当常驻缓存，避免路由切换导致重复构造。

final class ApiBaseUrlProvider
    extends $FunctionalProvider<String, String, String>
    with $Provider<String> {
  /// 提供模块化单体统一后端地址（生成 `apiBaseUrlProvider`）：优先使用 `--dart-define=API_BASE_URL`，未传时按 `flspEnv` 在本地 8080 与线上域名间切换。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
  // - 实际效果：让 `riverpod_generator` 自动生成全局常驻单例 `apiBaseUrlProvider`，在整个 `ProviderScope` 存活期内不会因暂时无人监听而被自动回收；
  // - 等效写法：不使用代码生成时，完全等效于手写 `final apiBaseUrlProvider = Provider<String>((ref) => ...);`；
  //   与简写 `@riverpod`（其本质是 `const Riverpod(keepAlive: false)`，等价于 `Provider.autoDispose`）的区别在于本注解显式关闭自动释放；
  // - 选用理由：基础配置与底层连接池类单例应当常驻缓存，避免路由切换导致重复构造。
  ApiBaseUrlProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'apiBaseUrlProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$apiBaseUrlHash();

  @$internal
  @override
  $ProviderElement<String> $createElement($ProviderPointer pointer) =>
      $ProviderElement(pointer);

  @override
  String create(Ref ref) {
    return apiBaseUrl(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(String value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<String>(value),
    );
  }
}

String _$apiBaseUrlHash() => r'83d33091fffbc4924f1ede6898489739a882f007';

/// 提供简历接口根地址（生成 `resumeBaseUrlProvider`）：优先读取独立覆写 `RESUME_API_BASE_URL`，否则自动订阅并复用 `apiBaseUrlProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `resumeBaseUrlProvider`，等效于手写非 autoDispose 的 `Provider<String>`。

@ProviderFor(resumeBaseUrl)
final resumeBaseUrlProvider = ResumeBaseUrlProvider._();

/// 提供简历接口根地址（生成 `resumeBaseUrlProvider`）：优先读取独立覆写 `RESUME_API_BASE_URL`，否则自动订阅并复用 `apiBaseUrlProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `resumeBaseUrlProvider`，等效于手写非 autoDispose 的 `Provider<String>`。

final class ResumeBaseUrlProvider
    extends $FunctionalProvider<String, String, String>
    with $Provider<String> {
  /// 提供简历接口根地址（生成 `resumeBaseUrlProvider`）：优先读取独立覆写 `RESUME_API_BASE_URL`，否则自动订阅并复用 `apiBaseUrlProvider`。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `resumeBaseUrlProvider`，等效于手写非 autoDispose 的 `Provider<String>`。
  ResumeBaseUrlProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'resumeBaseUrlProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$resumeBaseUrlHash();

  @$internal
  @override
  $ProviderElement<String> $createElement($ProviderPointer pointer) =>
      $ProviderElement(pointer);

  @override
  String create(Ref ref) {
    return resumeBaseUrl(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(String value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<String>(value),
    );
  }
}

String _$resumeBaseUrlHash() => r'49696c682c5d1a430b544a0d1790be31a1bb06d7';

/// 提供访客互动接口根地址（生成 `visitorBaseUrlProvider`）：优先读取独立覆写 `VISITOR_API_BASE_URL`，否则自动订阅并复用 `apiBaseUrlProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `visitorBaseUrlProvider`，等效于手写 `Provider<String>`。

@ProviderFor(visitorBaseUrl)
final visitorBaseUrlProvider = VisitorBaseUrlProvider._();

/// 提供访客互动接口根地址（生成 `visitorBaseUrlProvider`）：优先读取独立覆写 `VISITOR_API_BASE_URL`，否则自动订阅并复用 `apiBaseUrlProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `visitorBaseUrlProvider`，等效于手写 `Provider<String>`。

final class VisitorBaseUrlProvider
    extends $FunctionalProvider<String, String, String>
    with $Provider<String> {
  /// 提供访客互动接口根地址（生成 `visitorBaseUrlProvider`）：优先读取独立覆写 `VISITOR_API_BASE_URL`，否则自动订阅并复用 `apiBaseUrlProvider`。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `visitorBaseUrlProvider`，等效于手写 `Provider<String>`。
  VisitorBaseUrlProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'visitorBaseUrlProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$visitorBaseUrlHash();

  @$internal
  @override
  $ProviderElement<String> $createElement($ProviderPointer pointer) =>
      $ProviderElement(pointer);

  @override
  String create(Ref ref) {
    return visitorBaseUrl(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(String value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<String>(value),
    );
  }
}

String _$visitorBaseUrlHash() => r'eb676b8bcb926b4a13738a7f96f3439e1d23a526';

/// 提供 AI 数字分身接口根地址（生成 `twinBaseUrlProvider`）：优先读取独立覆写 `TWIN_API_BASE_URL`，否则自动订阅并复用 `apiBaseUrlProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `twinBaseUrlProvider`，等效于手写 `Provider<String>`。

@ProviderFor(twinBaseUrl)
final twinBaseUrlProvider = TwinBaseUrlProvider._();

/// 提供 AI 数字分身接口根地址（生成 `twinBaseUrlProvider`）：优先读取独立覆写 `TWIN_API_BASE_URL`，否则自动订阅并复用 `apiBaseUrlProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `twinBaseUrlProvider`，等效于手写 `Provider<String>`。

final class TwinBaseUrlProvider
    extends $FunctionalProvider<String, String, String>
    with $Provider<String> {
  /// 提供 AI 数字分身接口根地址（生成 `twinBaseUrlProvider`）：优先读取独立覆写 `TWIN_API_BASE_URL`，否则自动订阅并复用 `apiBaseUrlProvider`。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `twinBaseUrlProvider`，等效于手写 `Provider<String>`。
  TwinBaseUrlProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'twinBaseUrlProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$twinBaseUrlHash();

  @$internal
  @override
  $ProviderElement<String> $createElement($ProviderPointer pointer) =>
      $ProviderElement(pointer);

  @override
  String create(Ref ref) {
    return twinBaseUrl(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(String value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<String>(value),
    );
  }
}

String _$twinBaseUrlHash() => r'14d293ca9ce0a2bf5ecdc5f256e9e75c3eee7668';

/// 提供全应用唯一共享的远程 HTTP 客户端 `FlspApiClient`（定义于 `da_pkg_common/lib/src/client/flsp_api_client.dart`，生成 `flspApiClientProvider`）。
///
/// 【依赖来源】通过 `ref.watch` 同时订阅本文件的 `resumeBaseUrlProvider`、`visitorBaseUrlProvider` 与 `twinBaseUrlProvider`，
/// 任意地址在测试中被覆写时，依赖图会自动重建一份匹配新地址的 `FlspApiClient`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻单例 `flspApiClientProvider`（等效于手写 `Provider<FlspApiClient>`），
// 防止路由切换时反复释放和重建底层 Dio 连接池。

@ProviderFor(flspApiClient)
final flspApiClientProvider = FlspApiClientProvider._();

/// 提供全应用唯一共享的远程 HTTP 客户端 `FlspApiClient`（定义于 `da_pkg_common/lib/src/client/flsp_api_client.dart`，生成 `flspApiClientProvider`）。
///
/// 【依赖来源】通过 `ref.watch` 同时订阅本文件的 `resumeBaseUrlProvider`、`visitorBaseUrlProvider` 与 `twinBaseUrlProvider`，
/// 任意地址在测试中被覆写时，依赖图会自动重建一份匹配新地址的 `FlspApiClient`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻单例 `flspApiClientProvider`（等效于手写 `Provider<FlspApiClient>`），
// 防止路由切换时反复释放和重建底层 Dio 连接池。

final class FlspApiClientProvider
    extends $FunctionalProvider<FlspApiClient, FlspApiClient, FlspApiClient>
    with $Provider<FlspApiClient> {
  /// 提供全应用唯一共享的远程 HTTP 客户端 `FlspApiClient`（定义于 `da_pkg_common/lib/src/client/flsp_api_client.dart`，生成 `flspApiClientProvider`）。
  ///
  /// 【依赖来源】通过 `ref.watch` 同时订阅本文件的 `resumeBaseUrlProvider`、`visitorBaseUrlProvider` 与 `twinBaseUrlProvider`，
  /// 任意地址在测试中被覆写时，依赖图会自动重建一份匹配新地址的 `FlspApiClient`。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻单例 `flspApiClientProvider`（等效于手写 `Provider<FlspApiClient>`），
  // 防止路由切换时反复释放和重建底层 Dio 连接池。
  FlspApiClientProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'flspApiClientProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$flspApiClientHash();

  @$internal
  @override
  $ProviderElement<FlspApiClient> $createElement($ProviderPointer pointer) =>
      $ProviderElement(pointer);

  @override
  FlspApiClient create(Ref ref) {
    return flspApiClient(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(FlspApiClient value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<FlspApiClient>(value),
    );
  }
}

String _$flspApiClientHash() => r'7446b97cb2161000c8909f3c76c8f9d0c80e8f7c';

/// 提供简历与统计报表数据仓储 `ResumeRepository`（定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`，生成 `resumeRepositoryProvider`）。
///
/// 【调用链路】向上订阅 `flspApiClientProvider`；向下供 `loadResumeOverviewUseCaseProvider` 注入，
/// 并在 `test/riverpod_suite_test.dart` 与 `test/widget_test.dart` 中通过 `overrideWithValue` 替换为 Mock 仓储。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `resumeRepositoryProvider`，等效于手写 `Provider<ResumeRepository>`。

@ProviderFor(resumeRepository)
final resumeRepositoryProvider = ResumeRepositoryProvider._();

/// 提供简历与统计报表数据仓储 `ResumeRepository`（定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`，生成 `resumeRepositoryProvider`）。
///
/// 【调用链路】向上订阅 `flspApiClientProvider`；向下供 `loadResumeOverviewUseCaseProvider` 注入，
/// 并在 `test/riverpod_suite_test.dart` 与 `test/widget_test.dart` 中通过 `overrideWithValue` 替换为 Mock 仓储。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `resumeRepositoryProvider`，等效于手写 `Provider<ResumeRepository>`。

final class ResumeRepositoryProvider
    extends
        $FunctionalProvider<
          ResumeRepository,
          ResumeRepository,
          ResumeRepository
        >
    with $Provider<ResumeRepository> {
  /// 提供简历与统计报表数据仓储 `ResumeRepository`（定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`，生成 `resumeRepositoryProvider`）。
  ///
  /// 【调用链路】向上订阅 `flspApiClientProvider`；向下供 `loadResumeOverviewUseCaseProvider` 注入，
  /// 并在 `test/riverpod_suite_test.dart` 与 `test/widget_test.dart` 中通过 `overrideWithValue` 替换为 Mock 仓储。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `resumeRepositoryProvider`，等效于手写 `Provider<ResumeRepository>`。
  ResumeRepositoryProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'resumeRepositoryProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$resumeRepositoryHash();

  @$internal
  @override
  $ProviderElement<ResumeRepository> $createElement($ProviderPointer pointer) =>
      $ProviderElement(pointer);

  @override
  ResumeRepository create(Ref ref) {
    return resumeRepository(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(ResumeRepository value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<ResumeRepository>(value),
    );
  }
}

String _$resumeRepositoryHash() => r'ee00070e67877538d27cc08c0cf8540f5890a115';

/// 提供访客留言墙与项目点赞数据仓储 `VisitorRepository`（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`，生成 `visitorRepositoryProvider`）。
///
/// 【调用链路】向上订阅 `flspApiClientProvider`；向下供 `VisitorNotifier.loadInitial` 与两个访客用例 Provider 消费。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `visitorRepositoryProvider`，等效于手写 `Provider<VisitorRepository>`。

@ProviderFor(visitorRepository)
final visitorRepositoryProvider = VisitorRepositoryProvider._();

/// 提供访客留言墙与项目点赞数据仓储 `VisitorRepository`（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`，生成 `visitorRepositoryProvider`）。
///
/// 【调用链路】向上订阅 `flspApiClientProvider`；向下供 `VisitorNotifier.loadInitial` 与两个访客用例 Provider 消费。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `visitorRepositoryProvider`，等效于手写 `Provider<VisitorRepository>`。

final class VisitorRepositoryProvider
    extends
        $FunctionalProvider<
          VisitorRepository,
          VisitorRepository,
          VisitorRepository
        >
    with $Provider<VisitorRepository> {
  /// 提供访客留言墙与项目点赞数据仓储 `VisitorRepository`（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`，生成 `visitorRepositoryProvider`）。
  ///
  /// 【调用链路】向上订阅 `flspApiClientProvider`；向下供 `VisitorNotifier.loadInitial` 与两个访客用例 Provider 消费。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `visitorRepositoryProvider`，等效于手写 `Provider<VisitorRepository>`。
  VisitorRepositoryProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'visitorRepositoryProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$visitorRepositoryHash();

  @$internal
  @override
  $ProviderElement<VisitorRepository> $createElement(
    $ProviderPointer pointer,
  ) => $ProviderElement(pointer);

  @override
  VisitorRepository create(Ref ref) {
    return visitorRepository(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(VisitorRepository value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<VisitorRepository>(value),
    );
  }
}

String _$visitorRepositoryHash() => r'e1f87d3ccc2603504a16d97ed51f8883382d8d4c';

/// 提供 AI 数字分身问答数据仓储 `TwinRepository`（定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`，生成 `twinRepositoryProvider`）。
///
/// 【调用链路】向上订阅 `flspApiClientProvider`；向下供 `askDigitalTwinUseCaseProvider` 消费。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `twinRepositoryProvider`，等效于手写 `Provider<TwinRepository>`。

@ProviderFor(twinRepository)
final twinRepositoryProvider = TwinRepositoryProvider._();

/// 提供 AI 数字分身问答数据仓储 `TwinRepository`（定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`，生成 `twinRepositoryProvider`）。
///
/// 【调用链路】向上订阅 `flspApiClientProvider`；向下供 `askDigitalTwinUseCaseProvider` 消费。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `twinRepositoryProvider`，等效于手写 `Provider<TwinRepository>`。

final class TwinRepositoryProvider
    extends $FunctionalProvider<TwinRepository, TwinRepository, TwinRepository>
    with $Provider<TwinRepository> {
  /// 提供 AI 数字分身问答数据仓储 `TwinRepository`（定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`，生成 `twinRepositoryProvider`）。
  ///
  /// 【调用链路】向上订阅 `flspApiClientProvider`；向下供 `askDigitalTwinUseCaseProvider` 消费。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `twinRepositoryProvider`，等效于手写 `Provider<TwinRepository>`。
  TwinRepositoryProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'twinRepositoryProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$twinRepositoryHash();

  @$internal
  @override
  $ProviderElement<TwinRepository> $createElement($ProviderPointer pointer) =>
      $ProviderElement(pointer);

  @override
  TwinRepository create(Ref ref) {
    return twinRepository(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(TwinRepository value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<TwinRepository>(value),
    );
  }
}

String _$twinRepositoryHash() => r'766c16b2f8ef942e1d617b1f2c59b7ebdad4078b';

/// 提供首屏简历总览加载用例 `LoadResumeOverviewUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/load_resume_overview_use_case.dart`，生成 `loadResumeOverviewUseCaseProvider`）。
///
/// 【依赖来源】通过 `ref.watch(resumeRepositoryProvider)` 订阅常驻简历仓储；当测试覆写 `resumeRepositoryProvider` 时，
/// Riverpod 会自动将模拟仓储注入新生成的本用例实例。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `loadResumeOverviewUseCaseProvider`，等效于手写 `Provider<LoadResumeOverviewUseCase>`。

@ProviderFor(loadResumeOverviewUseCase)
final loadResumeOverviewUseCaseProvider = LoadResumeOverviewUseCaseProvider._();

/// 提供首屏简历总览加载用例 `LoadResumeOverviewUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/load_resume_overview_use_case.dart`，生成 `loadResumeOverviewUseCaseProvider`）。
///
/// 【依赖来源】通过 `ref.watch(resumeRepositoryProvider)` 订阅常驻简历仓储；当测试覆写 `resumeRepositoryProvider` 时，
/// Riverpod 会自动将模拟仓储注入新生成的本用例实例。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `loadResumeOverviewUseCaseProvider`，等效于手写 `Provider<LoadResumeOverviewUseCase>`。

final class LoadResumeOverviewUseCaseProvider
    extends
        $FunctionalProvider<
          LoadResumeOverviewUseCase,
          LoadResumeOverviewUseCase,
          LoadResumeOverviewUseCase
        >
    with $Provider<LoadResumeOverviewUseCase> {
  /// 提供首屏简历总览加载用例 `LoadResumeOverviewUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/load_resume_overview_use_case.dart`，生成 `loadResumeOverviewUseCaseProvider`）。
  ///
  /// 【依赖来源】通过 `ref.watch(resumeRepositoryProvider)` 订阅常驻简历仓储；当测试覆写 `resumeRepositoryProvider` 时，
  /// Riverpod 会自动将模拟仓储注入新生成的本用例实例。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `loadResumeOverviewUseCaseProvider`，等效于手写 `Provider<LoadResumeOverviewUseCase>`。
  LoadResumeOverviewUseCaseProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'loadResumeOverviewUseCaseProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$loadResumeOverviewUseCaseHash();

  @$internal
  @override
  $ProviderElement<LoadResumeOverviewUseCase> $createElement(
    $ProviderPointer pointer,
  ) => $ProviderElement(pointer);

  @override
  LoadResumeOverviewUseCase create(Ref ref) {
    return loadResumeOverviewUseCase(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(LoadResumeOverviewUseCase value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<LoadResumeOverviewUseCase>(value),
    );
  }
}

String _$loadResumeOverviewUseCaseHash() =>
    r'c872c024e4cb74ad86e5d6cb4d1b2a178c9c33b1';

/// 提供技能按分类筛选与排序用例 `FilterSkillsByCategoryUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/filter_skills_by_category_use_case.dart`，生成 `filterSkillsByCategoryUseCaseProvider`）。
///
/// 【依赖来源】本用例为无状态纯计算规则类，不依赖外部仓储，直接返回编译期常量实例，供 `resume_providers.dart` 的 `filteredSkills` 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `filterSkillsByCategoryUseCaseProvider`，等效于手写 `Provider<FilterSkillsByCategoryUseCase>`。

@ProviderFor(filterSkillsByCategoryUseCase)
final filterSkillsByCategoryUseCaseProvider =
    FilterSkillsByCategoryUseCaseProvider._();

/// 提供技能按分类筛选与排序用例 `FilterSkillsByCategoryUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/filter_skills_by_category_use_case.dart`，生成 `filterSkillsByCategoryUseCaseProvider`）。
///
/// 【依赖来源】本用例为无状态纯计算规则类，不依赖外部仓储，直接返回编译期常量实例，供 `resume_providers.dart` 的 `filteredSkills` 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `filterSkillsByCategoryUseCaseProvider`，等效于手写 `Provider<FilterSkillsByCategoryUseCase>`。

final class FilterSkillsByCategoryUseCaseProvider
    extends
        $FunctionalProvider<
          FilterSkillsByCategoryUseCase,
          FilterSkillsByCategoryUseCase,
          FilterSkillsByCategoryUseCase
        >
    with $Provider<FilterSkillsByCategoryUseCase> {
  /// 提供技能按分类筛选与排序用例 `FilterSkillsByCategoryUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/filter_skills_by_category_use_case.dart`，生成 `filterSkillsByCategoryUseCaseProvider`）。
  ///
  /// 【依赖来源】本用例为无状态纯计算规则类，不依赖外部仓储，直接返回编译期常量实例，供 `resume_providers.dart` 的 `filteredSkills` 订阅。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `filterSkillsByCategoryUseCaseProvider`，等效于手写 `Provider<FilterSkillsByCategoryUseCase>`。
  FilterSkillsByCategoryUseCaseProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'filterSkillsByCategoryUseCaseProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$filterSkillsByCategoryUseCaseHash();

  @$internal
  @override
  $ProviderElement<FilterSkillsByCategoryUseCase> $createElement(
    $ProviderPointer pointer,
  ) => $ProviderElement(pointer);

  @override
  FilterSkillsByCategoryUseCase create(Ref ref) {
    return filterSkillsByCategoryUseCase(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(FilterSkillsByCategoryUseCase value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<FilterSkillsByCategoryUseCase>(
        value,
      ),
    );
  }
}

String _$filterSkillsByCategoryUseCaseHash() =>
    r'c336e58c269fc2e7cfbf53cfb9917f7c1ce06a70';

/// 提供访客留言校验与提交用例 `SubmitVisitorInquiryUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/submit_visitor_inquiry_use_case.dart`，生成 `submitVisitorInquiryUseCaseProvider`）。
///
/// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 订阅常驻访客仓储；向下供 `VisitorNotifier.submitMessage` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `submitVisitorInquiryUseCaseProvider`，等效于手写 `Provider<SubmitVisitorInquiryUseCase>`。

@ProviderFor(submitVisitorInquiryUseCase)
final submitVisitorInquiryUseCaseProvider =
    SubmitVisitorInquiryUseCaseProvider._();

/// 提供访客留言校验与提交用例 `SubmitVisitorInquiryUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/submit_visitor_inquiry_use_case.dart`，生成 `submitVisitorInquiryUseCaseProvider`）。
///
/// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 订阅常驻访客仓储；向下供 `VisitorNotifier.submitMessage` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `submitVisitorInquiryUseCaseProvider`，等效于手写 `Provider<SubmitVisitorInquiryUseCase>`。

final class SubmitVisitorInquiryUseCaseProvider
    extends
        $FunctionalProvider<
          SubmitVisitorInquiryUseCase,
          SubmitVisitorInquiryUseCase,
          SubmitVisitorInquiryUseCase
        >
    with $Provider<SubmitVisitorInquiryUseCase> {
  /// 提供访客留言校验与提交用例 `SubmitVisitorInquiryUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/submit_visitor_inquiry_use_case.dart`，生成 `submitVisitorInquiryUseCaseProvider`）。
  ///
  /// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 订阅常驻访客仓储；向下供 `VisitorNotifier.submitMessage` 调用。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `submitVisitorInquiryUseCaseProvider`，等效于手写 `Provider<SubmitVisitorInquiryUseCase>`。
  SubmitVisitorInquiryUseCaseProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'submitVisitorInquiryUseCaseProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$submitVisitorInquiryUseCaseHash();

  @$internal
  @override
  $ProviderElement<SubmitVisitorInquiryUseCase> $createElement(
    $ProviderPointer pointer,
  ) => $ProviderElement(pointer);

  @override
  SubmitVisitorInquiryUseCase create(Ref ref) {
    return submitVisitorInquiryUseCase(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(SubmitVisitorInquiryUseCase value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<SubmitVisitorInquiryUseCase>(value),
    );
  }
}

String _$submitVisitorInquiryUseCaseHash() =>
    r'1f2b1afc8e9cf9d3635abfb040cd02f9e383c35b';

/// 提供项目两阶段乐观点赞用例 `ToggleProjectLikeUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/toggle_project_like_use_case.dart`，生成 `toggleProjectLikeUseCaseProvider`）。
///
/// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 订阅常驻访客仓储；向下供 `VisitorNotifier.likeProject` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `toggleProjectLikeUseCaseProvider`，等效于手写 `Provider<ToggleProjectLikeUseCase>`。

@ProviderFor(toggleProjectLikeUseCase)
final toggleProjectLikeUseCaseProvider = ToggleProjectLikeUseCaseProvider._();

/// 提供项目两阶段乐观点赞用例 `ToggleProjectLikeUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/toggle_project_like_use_case.dart`，生成 `toggleProjectLikeUseCaseProvider`）。
///
/// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 订阅常驻访客仓储；向下供 `VisitorNotifier.likeProject` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `toggleProjectLikeUseCaseProvider`，等效于手写 `Provider<ToggleProjectLikeUseCase>`。

final class ToggleProjectLikeUseCaseProvider
    extends
        $FunctionalProvider<
          ToggleProjectLikeUseCase,
          ToggleProjectLikeUseCase,
          ToggleProjectLikeUseCase
        >
    with $Provider<ToggleProjectLikeUseCase> {
  /// 提供项目两阶段乐观点赞用例 `ToggleProjectLikeUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/toggle_project_like_use_case.dart`，生成 `toggleProjectLikeUseCaseProvider`）。
  ///
  /// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 订阅常驻访客仓储；向下供 `VisitorNotifier.likeProject` 调用。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `toggleProjectLikeUseCaseProvider`，等效于手写 `Provider<ToggleProjectLikeUseCase>`。
  ToggleProjectLikeUseCaseProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'toggleProjectLikeUseCaseProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$toggleProjectLikeUseCaseHash();

  @$internal
  @override
  $ProviderElement<ToggleProjectLikeUseCase> $createElement(
    $ProviderPointer pointer,
  ) => $ProviderElement(pointer);

  @override
  ToggleProjectLikeUseCase create(Ref ref) {
    return toggleProjectLikeUseCase(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(ToggleProjectLikeUseCase value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<ToggleProjectLikeUseCase>(value),
    );
  }
}

String _$toggleProjectLikeUseCaseHash() =>
    r'a865ef6922c85fb1086d48befeb8d01bf47f15d5';

/// 提供 AI 数字分身提问与回复组装用例 `AskDigitalTwinUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/ask_digital_twin_use_case.dart`，生成 `askDigitalTwinUseCaseProvider`）。
///
/// 【依赖来源】通过 `ref.watch(twinRepositoryProvider)` 订阅常驻数字分身仓储；向下供 `TwinChatNotifier.askQuestion` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `askDigitalTwinUseCaseProvider`，等效于手写 `Provider<AskDigitalTwinUseCase>`。

@ProviderFor(askDigitalTwinUseCase)
final askDigitalTwinUseCaseProvider = AskDigitalTwinUseCaseProvider._();

/// 提供 AI 数字分身提问与回复组装用例 `AskDigitalTwinUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/ask_digital_twin_use_case.dart`，生成 `askDigitalTwinUseCaseProvider`）。
///
/// 【依赖来源】通过 `ref.watch(twinRepositoryProvider)` 订阅常驻数字分身仓储；向下供 `TwinChatNotifier.askQuestion` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `askDigitalTwinUseCaseProvider`，等效于手写 `Provider<AskDigitalTwinUseCase>`。

final class AskDigitalTwinUseCaseProvider
    extends
        $FunctionalProvider<
          AskDigitalTwinUseCase,
          AskDigitalTwinUseCase,
          AskDigitalTwinUseCase
        >
    with $Provider<AskDigitalTwinUseCase> {
  /// 提供 AI 数字分身提问与回复组装用例 `AskDigitalTwinUseCase`（定义于 `fl_app_client_riverpod/lib/domain/usecases/ask_digital_twin_use_case.dart`，生成 `askDigitalTwinUseCaseProvider`）。
  ///
  /// 【依赖来源】通过 `ref.watch(twinRepositoryProvider)` 订阅常驻数字分身仓储；向下供 `TwinChatNotifier.askQuestion` 调用。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `askDigitalTwinUseCaseProvider`，等效于手写 `Provider<AskDigitalTwinUseCase>`。
  AskDigitalTwinUseCaseProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'askDigitalTwinUseCaseProvider',
        isAutoDispose: false,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$askDigitalTwinUseCaseHash();

  @$internal
  @override
  $ProviderElement<AskDigitalTwinUseCase> $createElement(
    $ProviderPointer pointer,
  ) => $ProviderElement(pointer);

  @override
  AskDigitalTwinUseCase create(Ref ref) {
    return askDigitalTwinUseCase(ref);
  }

  /// {@macro riverpod.override_with_value}
  Override overrideWithValue(AskDigitalTwinUseCase value) {
    return $ProviderOverride(
      origin: this,
      providerOverride: $SyncValueProvider<AskDigitalTwinUseCase>(value),
    );
  }
}

String _$askDigitalTwinUseCaseHash() =>
    r'df70fa8cd4d6daeb690873e7fc747a9cdaaf4708';
