// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'data_providers.dart';

// **************************************************************************
// RiverpodGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// ignore_for_file: type=lint, type=warning
/// 提供简历微服务（`sp_svc_resume`）的基础接口地址，根据 `FLSP_ENV` 在本地端口与生产网关间切换。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：指示代码生成器产出一个
/// 常驻内存的 `resumeBaseUrlProvider`，在整个应用生命周期内保持存活而不会在短暂无监听时被自动回收。

@ProviderFor(resumeBaseUrl)
final resumeBaseUrlProvider = ResumeBaseUrlProvider._();

/// 提供简历微服务（`sp_svc_resume`）的基础接口地址，根据 `FLSP_ENV` 在本地端口与生产网关间切换。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：指示代码生成器产出一个
/// 常驻内存的 `resumeBaseUrlProvider`，在整个应用生命周期内保持存活而不会在短暂无监听时被自动回收。

final class ResumeBaseUrlProvider
    extends $FunctionalProvider<String, String, String>
    with $Provider<String> {
  /// 提供简历微服务（`sp_svc_resume`）的基础接口地址，根据 `FLSP_ENV` 在本地端口与生产网关间切换。
  ///
  /// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：指示代码生成器产出一个
  /// 常驻内存的 `resumeBaseUrlProvider`，在整个应用生命周期内保持存活而不会在短暂无监听时被自动回收。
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

String _$resumeBaseUrlHash() => r'89961aa0324027f4cc9734e345ef8bc03b14d11b';

/// 提供访客互动微服务（`sp_svc_visitor`）的基础接口地址，根据 `FLSP_ENV` 自动选择开发或生产入口。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成常驻内存的
/// `visitorBaseUrlProvider`，供 `flspApiClientProvider` 组装访客接口连接配置。

@ProviderFor(visitorBaseUrl)
final visitorBaseUrlProvider = VisitorBaseUrlProvider._();

/// 提供访客互动微服务（`sp_svc_visitor`）的基础接口地址，根据 `FLSP_ENV` 自动选择开发或生产入口。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成常驻内存的
/// `visitorBaseUrlProvider`，供 `flspApiClientProvider` 组装访客接口连接配置。

final class VisitorBaseUrlProvider
    extends $FunctionalProvider<String, String, String>
    with $Provider<String> {
  /// 提供访客互动微服务（`sp_svc_visitor`）的基础接口地址，根据 `FLSP_ENV` 自动选择开发或生产入口。
  ///
  /// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成常驻内存的
  /// `visitorBaseUrlProvider`，供 `flspApiClientProvider` 组装访客接口连接配置。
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

String _$visitorBaseUrlHash() => r'15c2bda8ac2ac4dccc4b5fb0c0b91995b31dc31c';

/// 提供 AI 数字分身微服务（`sp_svc_twin`）的基础接口地址，根据 `FLSP_ENV` 自动选择开发或生产入口。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成常驻内存的
/// `twinBaseUrlProvider`，供 `flspApiClientProvider` 组装智能问答接口地址。

@ProviderFor(twinBaseUrl)
final twinBaseUrlProvider = TwinBaseUrlProvider._();

/// 提供 AI 数字分身微服务（`sp_svc_twin`）的基础接口地址，根据 `FLSP_ENV` 自动选择开发或生产入口。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成常驻内存的
/// `twinBaseUrlProvider`，供 `flspApiClientProvider` 组装智能问答接口地址。

final class TwinBaseUrlProvider
    extends $FunctionalProvider<String, String, String>
    with $Provider<String> {
  /// 提供 AI 数字分身微服务（`sp_svc_twin`）的基础接口地址，根据 `FLSP_ENV` 自动选择开发或生产入口。
  ///
  /// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成常驻内存的
  /// `twinBaseUrlProvider`，供 `flspApiClientProvider` 组装智能问答接口地址。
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

String _$twinBaseUrlHash() => r'fc534671220c4c0ca61546202aa54ea3bcffa88f';

/// 提供全应用共享的统一 REST 客户端，自动订阅三个环境地址 Provider 并构造单例 `FlspApiClient`。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成常驻单例级别的
/// `flspApiClientProvider`，避免页面切换时反复重建底层 Dio 连接池。

@ProviderFor(flspApiClient)
final flspApiClientProvider = FlspApiClientProvider._();

/// 提供全应用共享的统一 REST 客户端，自动订阅三个环境地址 Provider 并构造单例 `FlspApiClient`。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成常驻单例级别的
/// `flspApiClientProvider`，避免页面切换时反复重建底层 Dio 连接池。

final class FlspApiClientProvider
    extends $FunctionalProvider<FlspApiClient, FlspApiClient, FlspApiClient>
    with $Provider<FlspApiClient> {
  /// 提供全应用共享的统一 REST 客户端，自动订阅三个环境地址 Provider 并构造单例 `FlspApiClient`。
  ///
  /// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成常驻单例级别的
  /// `flspApiClientProvider`，避免页面切换时反复重建底层 Dio 连接池。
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

/// 提供简历与聚合分析报表数据仓储实例，把并发拉取与离线演示降级能力直接注入给简历状态层。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成 `resumeRepositoryProvider`，
/// 在单元测试中可以直接使用 `resumeRepositoryProvider.overrideWithValue(mockRepo)` 零侵入替换。

@ProviderFor(resumeRepository)
final resumeRepositoryProvider = ResumeRepositoryProvider._();

/// 提供简历与聚合分析报表数据仓储实例，把并发拉取与离线演示降级能力直接注入给简历状态层。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成 `resumeRepositoryProvider`，
/// 在单元测试中可以直接使用 `resumeRepositoryProvider.overrideWithValue(mockRepo)` 零侵入替换。

final class ResumeRepositoryProvider
    extends
        $FunctionalProvider<
          ResumeRepository,
          ResumeRepository,
          ResumeRepository
        >
    with $Provider<ResumeRepository> {
  /// 提供简历与聚合分析报表数据仓储实例，把并发拉取与离线演示降级能力直接注入给简历状态层。
  ///
  /// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成 `resumeRepositoryProvider`，
  /// 在单元测试中可以直接使用 `resumeRepositoryProvider.overrideWithValue(mockRepo)` 零侵入替换。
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

/// 提供访客留言墙与项目点赞统计数据仓储实例，供访客互动 Notifier 统一执行读写与离线回退。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成 `visitorRepositoryProvider`，
/// 自动复用共享的网络客户端并保持整个会话期间常驻。

@ProviderFor(visitorRepository)
final visitorRepositoryProvider = VisitorRepositoryProvider._();

/// 提供访客留言墙与项目点赞统计数据仓储实例，供访客互动 Notifier 统一执行读写与离线回退。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成 `visitorRepositoryProvider`，
/// 自动复用共享的网络客户端并保持整个会话期间常驻。

final class VisitorRepositoryProvider
    extends
        $FunctionalProvider<
          VisitorRepository,
          VisitorRepository,
          VisitorRepository
        >
    with $Provider<VisitorRepository> {
  /// 提供访客留言墙与项目点赞统计数据仓储实例，供访客互动 Notifier 统一执行读写与离线回退。
  ///
  /// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成 `visitorRepositoryProvider`，
  /// 自动复用共享的网络客户端并保持整个会话期间常驻。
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

/// 提供 AI 数字分身问答数据仓储实例，封装远程 Spring AI 请求与断网离线简历关键词应答。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成 `twinRepositoryProvider`，
/// 供数字分身对话 Notifier 发起多轮问答并在测试中便捷替换替身实现。

@ProviderFor(twinRepository)
final twinRepositoryProvider = TwinRepositoryProvider._();

/// 提供 AI 数字分身问答数据仓储实例，封装远程 Spring AI 请求与断网离线简历关键词应答。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成 `twinRepositoryProvider`，
/// 供数字分身对话 Notifier 发起多轮问答并在测试中便捷替换替身实现。

final class TwinRepositoryProvider
    extends $FunctionalProvider<TwinRepository, TwinRepository, TwinRepository>
    with $Provider<TwinRepository> {
  /// 提供 AI 数字分身问答数据仓储实例，封装远程 Spring AI 请求与断网离线简历关键词应答。
  ///
  /// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成 `twinRepositoryProvider`，
  /// 供数字分身对话 Notifier 发起多轮问答并在测试中便捷替换替身实现。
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
