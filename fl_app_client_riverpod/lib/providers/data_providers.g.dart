// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'data_providers.dart';

// **************************************************************************
// RiverpodGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// ignore_for_file: type=lint, type=warning
/// 提供简历微服务（`sp_svc_resume`）的基础访问地址：优先使用 `--dart-define=RESUME_API_BASE_URL`，
/// 未显式传入时再根据 `flspEnv` 在本地 `8081` 端口与线上网关之间切换。
///
/// 【依赖来源】直接读取当前文件编译期常量 `resumeApiBaseUrlOverride` 与 `flspEnv`；生成的 `resumeBaseUrlProvider` 由
/// `flspApiClientProvider` 通过 `ref.watch(resumeBaseUrlProvider)` 读取。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：让代码生成器产出一个常驻内存的
//   `resumeBaseUrlProvider`，在整个应用运行期间保持缓存而不会因为短暂没有监听者就被释放。

@ProviderFor(resumeBaseUrl)
final resumeBaseUrlProvider = ResumeBaseUrlProvider._();

/// 提供简历微服务（`sp_svc_resume`）的基础访问地址：优先使用 `--dart-define=RESUME_API_BASE_URL`，
/// 未显式传入时再根据 `flspEnv` 在本地 `8081` 端口与线上网关之间切换。
///
/// 【依赖来源】直接读取当前文件编译期常量 `resumeApiBaseUrlOverride` 与 `flspEnv`；生成的 `resumeBaseUrlProvider` 由
/// `flspApiClientProvider` 通过 `ref.watch(resumeBaseUrlProvider)` 读取。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：让代码生成器产出一个常驻内存的
//   `resumeBaseUrlProvider`，在整个应用运行期间保持缓存而不会因为短暂没有监听者就被释放。

final class ResumeBaseUrlProvider
    extends $FunctionalProvider<String, String, String>
    with $Provider<String> {
  /// 提供简历微服务（`sp_svc_resume`）的基础访问地址：优先使用 `--dart-define=RESUME_API_BASE_URL`，
  /// 未显式传入时再根据 `flspEnv` 在本地 `8081` 端口与线上网关之间切换。
  ///
  /// 【依赖来源】直接读取当前文件编译期常量 `resumeApiBaseUrlOverride` 与 `flspEnv`；生成的 `resumeBaseUrlProvider` 由
  /// `flspApiClientProvider` 通过 `ref.watch(resumeBaseUrlProvider)` 读取。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：让代码生成器产出一个常驻内存的
  //   `resumeBaseUrlProvider`，在整个应用运行期间保持缓存而不会因为短暂没有监听者就被释放。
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

String _$resumeBaseUrlHash() => r'88f1d0c99536b90ecf7e516d22e6cfb296d585e7';

/// 提供访客互动微服务（`sp_svc_visitor`）的基础访问地址：优先使用 `--dart-define=VISITOR_API_BASE_URL`，
/// 未显式传入时再根据 `flspEnv` 在本地 `8082` 端口与线上网关之间切换。
///
/// 【依赖来源】直接读取当前文件编译期常量 `visitorApiBaseUrlOverride` 与 `flspEnv`；生成的 `visitorBaseUrlProvider` 由 `flspApiClientProvider` 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻内存的 `visitorBaseUrlProvider`。

@ProviderFor(visitorBaseUrl)
final visitorBaseUrlProvider = VisitorBaseUrlProvider._();

/// 提供访客互动微服务（`sp_svc_visitor`）的基础访问地址：优先使用 `--dart-define=VISITOR_API_BASE_URL`，
/// 未显式传入时再根据 `flspEnv` 在本地 `8082` 端口与线上网关之间切换。
///
/// 【依赖来源】直接读取当前文件编译期常量 `visitorApiBaseUrlOverride` 与 `flspEnv`；生成的 `visitorBaseUrlProvider` 由 `flspApiClientProvider` 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻内存的 `visitorBaseUrlProvider`。

final class VisitorBaseUrlProvider
    extends $FunctionalProvider<String, String, String>
    with $Provider<String> {
  /// 提供访客互动微服务（`sp_svc_visitor`）的基础访问地址：优先使用 `--dart-define=VISITOR_API_BASE_URL`，
  /// 未显式传入时再根据 `flspEnv` 在本地 `8082` 端口与线上网关之间切换。
  ///
  /// 【依赖来源】直接读取当前文件编译期常量 `visitorApiBaseUrlOverride` 与 `flspEnv`；生成的 `visitorBaseUrlProvider` 由 `flspApiClientProvider` 订阅。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻内存的 `visitorBaseUrlProvider`。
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

String _$visitorBaseUrlHash() => r'a9468480a36f64699c1f4116f91c9e58731cff38';

/// 提供 AI 数字分身微服务（`sp_svc_twin`）的基础访问地址：优先使用 `--dart-define=TWIN_API_BASE_URL`，
/// 未显式传入时再根据 `flspEnv` 在本地 `8083` 端口与线上网关之间切换。
///
/// 【依赖来源】直接读取当前文件编译期常量 `twinApiBaseUrlOverride` 与 `flspEnv`；生成的 `twinBaseUrlProvider` 由 `flspApiClientProvider` 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻内存的 `twinBaseUrlProvider`。

@ProviderFor(twinBaseUrl)
final twinBaseUrlProvider = TwinBaseUrlProvider._();

/// 提供 AI 数字分身微服务（`sp_svc_twin`）的基础访问地址：优先使用 `--dart-define=TWIN_API_BASE_URL`，
/// 未显式传入时再根据 `flspEnv` 在本地 `8083` 端口与线上网关之间切换。
///
/// 【依赖来源】直接读取当前文件编译期常量 `twinApiBaseUrlOverride` 与 `flspEnv`；生成的 `twinBaseUrlProvider` 由 `flspApiClientProvider` 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻内存的 `twinBaseUrlProvider`。

final class TwinBaseUrlProvider
    extends $FunctionalProvider<String, String, String>
    with $Provider<String> {
  /// 提供 AI 数字分身微服务（`sp_svc_twin`）的基础访问地址：优先使用 `--dart-define=TWIN_API_BASE_URL`，
  /// 未显式传入时再根据 `flspEnv` 在本地 `8083` 端口与线上网关之间切换。
  ///
  /// 【依赖来源】直接读取当前文件编译期常量 `twinApiBaseUrlOverride` 与 `flspEnv`；生成的 `twinBaseUrlProvider` 由 `flspApiClientProvider` 订阅。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻内存的 `twinBaseUrlProvider`。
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

String _$twinBaseUrlHash() => r'f326b8b870f326d94b1e86a06454a5cd83bd4d04';

/// 提供全应用唯一共享的远程 HTTP 客户端 `FlspApiClient`（定义于 `da_pkg_common/lib/src/client/flsp_api_client.dart`）。
///
/// 【依赖来源】
/// - `ref.watch(resumeBaseUrlProvider)`：来自本文件 `resumeBaseUrl(Ref ref)` 创建并缓存的简历服务地址；
/// - `ref.watch(visitorBaseUrlProvider)`：来自本文件 `visitorBaseUrl(Ref ref)` 创建并缓存的访客服务地址；
/// - `ref.watch(twinBaseUrlProvider)`：来自本文件 `twinBaseUrl(Ref ref)` 创建并缓存的数字分身服务地址；
/// Riverpod 依赖图会自动追踪这三项地址，任意地址被测试覆写或刷新时都会重建一份匹配的客户端。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻单例 `flspApiClientProvider`，
//   避免切换页面时反复销毁和重建底层 Dio 连接池。

@ProviderFor(flspApiClient)
final flspApiClientProvider = FlspApiClientProvider._();

/// 提供全应用唯一共享的远程 HTTP 客户端 `FlspApiClient`（定义于 `da_pkg_common/lib/src/client/flsp_api_client.dart`）。
///
/// 【依赖来源】
/// - `ref.watch(resumeBaseUrlProvider)`：来自本文件 `resumeBaseUrl(Ref ref)` 创建并缓存的简历服务地址；
/// - `ref.watch(visitorBaseUrlProvider)`：来自本文件 `visitorBaseUrl(Ref ref)` 创建并缓存的访客服务地址；
/// - `ref.watch(twinBaseUrlProvider)`：来自本文件 `twinBaseUrl(Ref ref)` 创建并缓存的数字分身服务地址；
/// Riverpod 依赖图会自动追踪这三项地址，任意地址被测试覆写或刷新时都会重建一份匹配的客户端。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻单例 `flspApiClientProvider`，
//   避免切换页面时反复销毁和重建底层 Dio 连接池。

final class FlspApiClientProvider
    extends $FunctionalProvider<FlspApiClient, FlspApiClient, FlspApiClient>
    with $Provider<FlspApiClient> {
  /// 提供全应用唯一共享的远程 HTTP 客户端 `FlspApiClient`（定义于 `da_pkg_common/lib/src/client/flsp_api_client.dart`）。
  ///
  /// 【依赖来源】
  /// - `ref.watch(resumeBaseUrlProvider)`：来自本文件 `resumeBaseUrl(Ref ref)` 创建并缓存的简历服务地址；
  /// - `ref.watch(visitorBaseUrlProvider)`：来自本文件 `visitorBaseUrl(Ref ref)` 创建并缓存的访客服务地址；
  /// - `ref.watch(twinBaseUrlProvider)`：来自本文件 `twinBaseUrl(Ref ref)` 创建并缓存的数字分身服务地址；
  /// Riverpod 依赖图会自动追踪这三项地址，任意地址被测试覆写或刷新时都会重建一份匹配的客户端。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻单例 `flspApiClientProvider`，
  //   避免切换页面时反复销毁和重建底层 Dio 连接池。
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

/// 提供简历与统计报表数据仓储 `ResumeRepository`（定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`）。
///
/// 【依赖来源】通过 `ref.watch(flspApiClientProvider)` 从本文件 `flspApiClient(Ref ref)` 取出全局唯一 HTTP 客户端；
/// 生成的 `resumeRepositoryProvider` 供 `loadResumeOverviewUseCaseProvider` 订阅，并在测试中通过 `overrideWithValue` 替换为模拟对象。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：将 `resumeRepositoryProvider` 设为常驻缓存。

@ProviderFor(resumeRepository)
final resumeRepositoryProvider = ResumeRepositoryProvider._();

/// 提供简历与统计报表数据仓储 `ResumeRepository`（定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`）。
///
/// 【依赖来源】通过 `ref.watch(flspApiClientProvider)` 从本文件 `flspApiClient(Ref ref)` 取出全局唯一 HTTP 客户端；
/// 生成的 `resumeRepositoryProvider` 供 `loadResumeOverviewUseCaseProvider` 订阅，并在测试中通过 `overrideWithValue` 替换为模拟对象。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：将 `resumeRepositoryProvider` 设为常驻缓存。

final class ResumeRepositoryProvider
    extends
        $FunctionalProvider<
          ResumeRepository,
          ResumeRepository,
          ResumeRepository
        >
    with $Provider<ResumeRepository> {
  /// 提供简历与统计报表数据仓储 `ResumeRepository`（定义于 `da_pkg_common/lib/src/repository/resume_repository.dart`）。
  ///
  /// 【依赖来源】通过 `ref.watch(flspApiClientProvider)` 从本文件 `flspApiClient(Ref ref)` 取出全局唯一 HTTP 客户端；
  /// 生成的 `resumeRepositoryProvider` 供 `loadResumeOverviewUseCaseProvider` 订阅，并在测试中通过 `overrideWithValue` 替换为模拟对象。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：将 `resumeRepositoryProvider` 设为常驻缓存。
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

/// 提供访客留言墙与项目点赞数据仓储 `VisitorRepository`（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`）。
///
/// 【依赖来源】通过 `ref.watch(flspApiClientProvider)` 从本文件 `flspApiClient(Ref ref)` 取出共享 HTTP 客户端；
/// 生成的 `visitorRepositoryProvider` 供 `VisitorNotifier` 与两个访客用例 Provider 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：将 `visitorRepositoryProvider` 设为常驻缓存。

@ProviderFor(visitorRepository)
final visitorRepositoryProvider = VisitorRepositoryProvider._();

/// 提供访客留言墙与项目点赞数据仓储 `VisitorRepository`（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`）。
///
/// 【依赖来源】通过 `ref.watch(flspApiClientProvider)` 从本文件 `flspApiClient(Ref ref)` 取出共享 HTTP 客户端；
/// 生成的 `visitorRepositoryProvider` 供 `VisitorNotifier` 与两个访客用例 Provider 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：将 `visitorRepositoryProvider` 设为常驻缓存。

final class VisitorRepositoryProvider
    extends
        $FunctionalProvider<
          VisitorRepository,
          VisitorRepository,
          VisitorRepository
        >
    with $Provider<VisitorRepository> {
  /// 提供访客留言墙与项目点赞数据仓储 `VisitorRepository`（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`）。
  ///
  /// 【依赖来源】通过 `ref.watch(flspApiClientProvider)` 从本文件 `flspApiClient(Ref ref)` 取出共享 HTTP 客户端；
  /// 生成的 `visitorRepositoryProvider` 供 `VisitorNotifier` 与两个访客用例 Provider 订阅。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：将 `visitorRepositoryProvider` 设为常驻缓存。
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

/// 提供 AI 数字分身问答数据仓储 `TwinRepository`（定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`）。
///
/// 【依赖来源】通过 `ref.watch(flspApiClientProvider)` 从本文件 `flspApiClient(Ref ref)` 取出共享 HTTP 客户端；
/// 生成的 `twinRepositoryProvider` 供 `askDigitalTwinUseCaseProvider` 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：将 `twinRepositoryProvider` 设为常驻缓存。

@ProviderFor(twinRepository)
final twinRepositoryProvider = TwinRepositoryProvider._();

/// 提供 AI 数字分身问答数据仓储 `TwinRepository`（定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`）。
///
/// 【依赖来源】通过 `ref.watch(flspApiClientProvider)` 从本文件 `flspApiClient(Ref ref)` 取出共享 HTTP 客户端；
/// 生成的 `twinRepositoryProvider` 供 `askDigitalTwinUseCaseProvider` 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：将 `twinRepositoryProvider` 设为常驻缓存。

final class TwinRepositoryProvider
    extends $FunctionalProvider<TwinRepository, TwinRepository, TwinRepository>
    with $Provider<TwinRepository> {
  /// 提供 AI 数字分身问答数据仓储 `TwinRepository`（定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`）。
  ///
  /// 【依赖来源】通过 `ref.watch(flspApiClientProvider)` 从本文件 `flspApiClient(Ref ref)` 取出共享 HTTP 客户端；
  /// 生成的 `twinRepositoryProvider` 供 `askDigitalTwinUseCaseProvider` 订阅。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：将 `twinRepositoryProvider` 设为常驻缓存。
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

/// 提供首屏简历总览加载用例 `LoadResumeOverviewUseCase`（定义于 `lib/domain/usecases/load_resume_overview_use_case.dart`）。
///
/// 【依赖来源】通过 `ref.watch(resumeRepositoryProvider)` 从本文件 `resumeRepository(Ref ref)` 获取常驻仓储实例；
/// Riverpod 会在测试覆写 `resumeRepositoryProvider` 时自动把模拟仓储传进这个新创建的用例里。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `loadResumeOverviewUseCaseProvider`。

@ProviderFor(loadResumeOverviewUseCase)
final loadResumeOverviewUseCaseProvider = LoadResumeOverviewUseCaseProvider._();

/// 提供首屏简历总览加载用例 `LoadResumeOverviewUseCase`（定义于 `lib/domain/usecases/load_resume_overview_use_case.dart`）。
///
/// 【依赖来源】通过 `ref.watch(resumeRepositoryProvider)` 从本文件 `resumeRepository(Ref ref)` 获取常驻仓储实例；
/// Riverpod 会在测试覆写 `resumeRepositoryProvider` 时自动把模拟仓储传进这个新创建的用例里。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `loadResumeOverviewUseCaseProvider`。

final class LoadResumeOverviewUseCaseProvider
    extends
        $FunctionalProvider<
          LoadResumeOverviewUseCase,
          LoadResumeOverviewUseCase,
          LoadResumeOverviewUseCase
        >
    with $Provider<LoadResumeOverviewUseCase> {
  /// 提供首屏简历总览加载用例 `LoadResumeOverviewUseCase`（定义于 `lib/domain/usecases/load_resume_overview_use_case.dart`）。
  ///
  /// 【依赖来源】通过 `ref.watch(resumeRepositoryProvider)` 从本文件 `resumeRepository(Ref ref)` 获取常驻仓储实例；
  /// Riverpod 会在测试覆写 `resumeRepositoryProvider` 时自动把模拟仓储传进这个新创建的用例里。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `loadResumeOverviewUseCaseProvider`。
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

/// 提供技能按分类筛选与排序用例 `FilterSkillsByCategoryUseCase`（定义于 `lib/domain/usecases/filter_skills_by_category_use_case.dart`）。
///
/// 【依赖来源】本用例属于无状态纯计算规则类，不依赖外部仓储；由本函数直接返回编译期常量实例，
/// 生成的 `filterSkillsByCategoryUseCaseProvider` 供 `resume_providers.dart` 中的 `filteredSkills` 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `filterSkillsByCategoryUseCaseProvider`。

@ProviderFor(filterSkillsByCategoryUseCase)
final filterSkillsByCategoryUseCaseProvider =
    FilterSkillsByCategoryUseCaseProvider._();

/// 提供技能按分类筛选与排序用例 `FilterSkillsByCategoryUseCase`（定义于 `lib/domain/usecases/filter_skills_by_category_use_case.dart`）。
///
/// 【依赖来源】本用例属于无状态纯计算规则类，不依赖外部仓储；由本函数直接返回编译期常量实例，
/// 生成的 `filterSkillsByCategoryUseCaseProvider` 供 `resume_providers.dart` 中的 `filteredSkills` 订阅。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `filterSkillsByCategoryUseCaseProvider`。

final class FilterSkillsByCategoryUseCaseProvider
    extends
        $FunctionalProvider<
          FilterSkillsByCategoryUseCase,
          FilterSkillsByCategoryUseCase,
          FilterSkillsByCategoryUseCase
        >
    with $Provider<FilterSkillsByCategoryUseCase> {
  /// 提供技能按分类筛选与排序用例 `FilterSkillsByCategoryUseCase`（定义于 `lib/domain/usecases/filter_skills_by_category_use_case.dart`）。
  ///
  /// 【依赖来源】本用例属于无状态纯计算规则类，不依赖外部仓储；由本函数直接返回编译期常量实例，
  /// 生成的 `filterSkillsByCategoryUseCaseProvider` 供 `resume_providers.dart` 中的 `filteredSkills` 订阅。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `filterSkillsByCategoryUseCaseProvider`。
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

/// 提供访客留言校验与提交用例 `SubmitVisitorInquiryUseCase`（定义于 `lib/domain/usecases/submit_visitor_inquiry_use_case.dart`）。
///
/// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 从本文件 `visitorRepository(Ref ref)` 获取常驻访客仓储；
/// 生成的 `submitVisitorInquiryUseCaseProvider` 供 `VisitorNotifier.submitMessage` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `submitVisitorInquiryUseCaseProvider`。

@ProviderFor(submitVisitorInquiryUseCase)
final submitVisitorInquiryUseCaseProvider =
    SubmitVisitorInquiryUseCaseProvider._();

/// 提供访客留言校验与提交用例 `SubmitVisitorInquiryUseCase`（定义于 `lib/domain/usecases/submit_visitor_inquiry_use_case.dart`）。
///
/// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 从本文件 `visitorRepository(Ref ref)` 获取常驻访客仓储；
/// 生成的 `submitVisitorInquiryUseCaseProvider` 供 `VisitorNotifier.submitMessage` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `submitVisitorInquiryUseCaseProvider`。

final class SubmitVisitorInquiryUseCaseProvider
    extends
        $FunctionalProvider<
          SubmitVisitorInquiryUseCase,
          SubmitVisitorInquiryUseCase,
          SubmitVisitorInquiryUseCase
        >
    with $Provider<SubmitVisitorInquiryUseCase> {
  /// 提供访客留言校验与提交用例 `SubmitVisitorInquiryUseCase`（定义于 `lib/domain/usecases/submit_visitor_inquiry_use_case.dart`）。
  ///
  /// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 从本文件 `visitorRepository(Ref ref)` 获取常驻访客仓储；
  /// 生成的 `submitVisitorInquiryUseCaseProvider` 供 `VisitorNotifier.submitMessage` 调用。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `submitVisitorInquiryUseCaseProvider`。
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

/// 提供项目两阶段乐观点赞用例 `ToggleProjectLikeUseCase`（定义于 `lib/domain/usecases/toggle_project_like_use_case.dart`）。
///
/// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 从本文件 `visitorRepository(Ref ref)` 获取常驻访客仓储；
/// 生成的 `toggleProjectLikeUseCaseProvider` 供 `VisitorNotifier.likeProject` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `toggleProjectLikeUseCaseProvider`。

@ProviderFor(toggleProjectLikeUseCase)
final toggleProjectLikeUseCaseProvider = ToggleProjectLikeUseCaseProvider._();

/// 提供项目两阶段乐观点赞用例 `ToggleProjectLikeUseCase`（定义于 `lib/domain/usecases/toggle_project_like_use_case.dart`）。
///
/// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 从本文件 `visitorRepository(Ref ref)` 获取常驻访客仓储；
/// 生成的 `toggleProjectLikeUseCaseProvider` 供 `VisitorNotifier.likeProject` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `toggleProjectLikeUseCaseProvider`。

final class ToggleProjectLikeUseCaseProvider
    extends
        $FunctionalProvider<
          ToggleProjectLikeUseCase,
          ToggleProjectLikeUseCase,
          ToggleProjectLikeUseCase
        >
    with $Provider<ToggleProjectLikeUseCase> {
  /// 提供项目两阶段乐观点赞用例 `ToggleProjectLikeUseCase`（定义于 `lib/domain/usecases/toggle_project_like_use_case.dart`）。
  ///
  /// 【依赖来源】通过 `ref.watch(visitorRepositoryProvider)` 从本文件 `visitorRepository(Ref ref)` 获取常驻访客仓储；
  /// 生成的 `toggleProjectLikeUseCaseProvider` 供 `VisitorNotifier.likeProject` 调用。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `toggleProjectLikeUseCaseProvider`。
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

/// 提供 AI 数字分身提问与回复组装用例 `AskDigitalTwinUseCase`（定义于 `lib/domain/usecases/ask_digital_twin_use_case.dart`）。
///
/// 【依赖来源】通过 `ref.watch(twinRepositoryProvider)` 从本文件 `twinRepository(Ref ref)` 获取常驻数字分身仓储；
/// 生成的 `askDigitalTwinUseCaseProvider` 供 `TwinChatNotifier.askQuestion` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `askDigitalTwinUseCaseProvider`。

@ProviderFor(askDigitalTwinUseCase)
final askDigitalTwinUseCaseProvider = AskDigitalTwinUseCaseProvider._();

/// 提供 AI 数字分身提问与回复组装用例 `AskDigitalTwinUseCase`（定义于 `lib/domain/usecases/ask_digital_twin_use_case.dart`）。
///
/// 【依赖来源】通过 `ref.watch(twinRepositoryProvider)` 从本文件 `twinRepository(Ref ref)` 获取常驻数字分身仓储；
/// 生成的 `askDigitalTwinUseCaseProvider` 供 `TwinChatNotifier.askQuestion` 调用。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `askDigitalTwinUseCaseProvider`。

final class AskDigitalTwinUseCaseProvider
    extends
        $FunctionalProvider<
          AskDigitalTwinUseCase,
          AskDigitalTwinUseCase,
          AskDigitalTwinUseCase
        >
    with $Provider<AskDigitalTwinUseCase> {
  /// 提供 AI 数字分身提问与回复组装用例 `AskDigitalTwinUseCase`（定义于 `lib/domain/usecases/ask_digital_twin_use_case.dart`）。
  ///
  /// 【依赖来源】通过 `ref.watch(twinRepositoryProvider)` 从本文件 `twinRepository(Ref ref)` 获取常驻数字分身仓储；
  /// 生成的 `askDigitalTwinUseCaseProvider` 供 `TwinChatNotifier.askQuestion` 调用。
  // 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：生成常驻 `askDigitalTwinUseCaseProvider`。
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
