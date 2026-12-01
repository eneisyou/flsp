# Flutter + Dart 3.14 现代全栈实战手册（上）：Pub Workspaces 与全生态注解解析

> **阅读指南**：本文档与 [annotation_1.md](./annotation_1.md) 保持完全一致的体例——**「生态版图（横向对照 Spring）→ 完整实战源码 → 逐个拆解注解（所属生态/库 + 通俗作用 + 同类替换）」**。本篇覆盖 `flsp` 前端三包（`da_pkg_common`、`fl_pkg_widget`、`fl_app_client`）的工程骨架与 Dart 全生态注解体系。

---

## 2026 现代 Dart / Flutter 生态版图（与 Spring 后端横向对照）

如果你熟悉 Java/Spring，只需记住一个核心差异：**Spring 注解大多在运行期（或 AOT 阶段）通过反射/代理生效；Dart/Flutter 禁止运行期反射（`dart:mirrors` 不可用），因此几乎所有业务注解都通过 `build_runner` 在编译期生成零开销的强类型 `.g.dart` / `.freezed.dart` 代码！**

| Dart / Flutter 生态库 | 核心定位 | 代表注解 | 对应的 Spring / Java 镜像概念 |
| :--- | :--- | :--- | :--- |
| **Dart 语言核心 + `package:meta`** | 编译器契约、静态分析提示与树摇优化 | `@override`, `@deprecated`, `@pragma`, `@immutable`, `@visibleForTesting`, `@useResult` | JDK `@Override` / `@Deprecated` / Nullness 注解 |
| **`freezed_annotation` + `freezed`** | 不可变数据模型、联合类型（Sealed Union）、`copyWith`、深比较 | `@freezed`, `@Default`, `@Assert`, `@FreezedUnionValue` | Java 25 `record` + Lombok `@Builder` / `@With` |
| **`json_annotation` + `json_serializable`** | 零反射 JSON 序列化 / 反序列化代码生成 | `@JsonSerializable`, `@JsonKey`, `@JsonValue`, `@JsonEnum` | Jackson `@JsonProperty` / `@JsonInclude` / `@JsonFormat` |
| **`injectable` + `get_it`** | 编译期依赖注入容器与多环境 Bean 注册 | `@InjectableInit`, `@singleton`, `@lazySingleton`, `@injectable`, `@module`, `@Named`, `@Environment` | Spring IoC `@Component` / `@Service` / `@Bean` / `@Qualifier` / `@Profile` |
| **`go_router` + `go_router_builder`** | 类型安全声明式路由与 Web URL 深链接 | `@TypedGoRoute`, `@TypedShellRoute` | Spring MVC `@GetMapping` / `@PathVariable` |
| **`flutter_bloc` + `bloc`** | 企业级单向事件驱动状态管理 | *(纯类与状态机，常搭配 `@freezed` 定义 Event / State)* | 领域事件与状态编排 Service |

---

## 第 0 章：Dart Pub Workspaces 平铺多包骨架

`flsp` 根目录的 `pubspec.yaml` 作为空壳总管（`name: _`），统一锁定三包的依赖版本并生成**唯一一份 `pubspec.lock`**，子包之间直接写版本号互引（无需写本地 `path:`）：

```yaml
# flsp/pubspec.yaml（根目录空壳总管）
name: _
publish_to: none

environment:
  sdk: ^3.14.0

workspace:
  - da_pkg_common   # 纯 Dart 公共契约库（零 Flutter 依赖，与 ja_lib_common 对称）
  - fl_pkg_widget   # Flutter 共享 UI 设计系统与高质感动效组件库
  - fl_app_client   # Flutter 多端客户端主应用（一期 Web，预留 iOS/Android/macOS）
```

每个子包的 `pubspec.yaml` 必须声明 `resolution: workspace`：

```yaml
# da_pkg_common/pubspec.yaml（纯 Dart 包，不引入 flutter SDK）
name: da_pkg_common
version: 0.1.0
publish_to: none

environment:
  sdk: ^3.14.0

resolution: workspace

dependencies:
  dio: ^5.8.0
  freezed_annotation: ^3.0.0
  json_annotation: ^4.9.0
  meta: ^1.16.0

dev_dependencies:
  build_runner: ^2.4.15
  freezed: ^3.0.0
  json_serializable: ^6.9.4
  lints: ^5.1.1
  test: ^1.25.15
```

---

## 第 1 章：Dart 语言内置注解与 `package:meta` 静态契约

### 1.1 通用契约与静态保护源码：`da_pkg_common/lib/src/model/api_exception.dart`

```dart
import 'package:meta/meta.dart';

/// 镜像后端 ja_lib_common 的 BusinessException
@immutable
final class ApiException implements Exception {
  const ApiException({
    required this.code,
    required this.message,
    this.traceId,
  });

  final int code;
  final String message;
  final String? traceId;

  /// @useResult 强制调用方必须使用返回值（例如不能忽略校验或格式化结果）
  @useResult
  String toUserFriendlyMessage() => '[$code] $message';

  /// @visibleForTesting 允许测试代码调用，但业务代码直接调用会触发静态分析告警
  @visibleForTesting
  static ApiException mockServerError() =>
      const ApiException(code: 500, message: 'Mock internal error');

  @override
  String toString() => 'ApiException(code: $code, message: $message, traceId: $traceId)';
}
```

#### 代码注解逐一详解（Dart Core & `package:meta`）

| 注解 | 所属库 | 通俗作用与原理 | 同类 / 注意事项 |
| :--- | :--- | :--- | :--- |
| **`@override`** | `dart:core` | 显式标记覆写父类/接口方法，若签名拼错编译器立刻报错。 | 与 Java `@Override` 完全一致。 |
| **`@immutable`** | `package:meta` | 声明该类及其所有子类字段都必须是 `final`，确保可安全用于 `const` 构造函数、Widget 树和 Bloc State 比较。 | Flutter 的 `Widget` 基类本身就贴了 `@immutable`。 |
| **`@visibleForTesting`** | `package:meta` | 标记仅供 `test/` 目录访问的方法或构造参数（例如注入 Mock 客户端）。 | 生产代码误用时 `dart analyze` 会直接给出警告。 |
| **`@useResult`** | `package:meta` | 要求调用方必须消费返回值（适合不可变对象的转换方法或 `Result` 封装）。 | 防止开发者误以为方法是原地修改（in-place mutate）。 |
| **`@protected` / `@mustCallSuper`** | `package:meta` | `@protected` 限制仅子类可调用；`@mustCallSuper` 要求子类覆写 `dispose()` / `initState()` 时必须调用 `super`。 | Flutter `State.initState` 与 `State.dispose` 均标注了 `@mustCallSuper`。 |
| **`@deprecated` / `@Deprecated('...')`** | `dart:core` | 标记废弃 API，IDE 自动划线并提示替代方案。 | 带消息参数的版本（首字母大写 `@Deprecated`）可写迁移指引。 |
| **`@pragma('vm:entry-point')`** | `dart:core` | 告诉 AOT 编译器“不要在 Tree-shaking 中裁剪掉此函数/类”（常用于原生桥接或 Isolate 入口）。 | **对标 Spring 的 `@RegisterReflectionForBinding`**！ |

> **Dart 3.14 现代语法贴士**：
> - **`sealed class`**：穷尽式模式匹配（`switch (state)` 漏掉任何分支编译期直接报错），极其适合配合 `Bloc` 的状态与事件。
> - **Dot Shorthand（点简写）**：当上下文类型明确时可直接写 `mainAxisAlignment: .center`、`colorScheme: .fromSeed(...)`，大幅精简 Flutter 样板代码。

---

## 第 2 章：数据契约与 JSON 代码生成（`freezed` + `json_serializable`）

### 2.1 镜像后端的统一响应体与作品模型：`da_pkg_common/lib/src/model/project_dto.dart`

```dart
import 'package:freezed_annotation/freezed_annotation.dart';

part 'project_dto.freezed.dart';
part 'project_dto.g.dart';

/// 对应后端 sp_svc_resume 返回的项目作品集 DTO
@freezed
abstract class ProjectDto with _$ProjectDto {
  const factory ProjectDto({
    required int id,
    required String slug,
    required String title,
    required String summary,
    @JsonKey(name: 'tech_stack') required List<String> techStack,
    @Default(false) bool highlight,
    @JsonKey(name: 'display_order') @Default(0) int displayOrder,
    @JsonKey(name: 'repo_url') String? repoUrl,
    @JsonKey(name: 'demo_url') String? demoUrl,
  }) = _ProjectDto;

  factory ProjectDto.fromJson(Map<String, dynamic> json) =>
      _$ProjectDtoFromJson(json);
}

/// 对应后端 ja_lib_common 的 ApiResponse<T>（泛型 JSON 解析）
@JsonSerializable(genericArgumentFactories: true)
class ApiResponse<T> {
  const ApiResponse({
    required this.code,
    required this.message,
    this.data,
    this.traceId,
  });

  final int code;
  final String message;
  final T? data;
  @JsonKey(name: 'trace_id')
  final String? traceId;

  bool get isSuccess => code == 200;

  factory ApiResponse.fromJson(
    Map<String, dynamic> json,
    T Function(Object? json) fromJsonT,
  ) => _$ApiResponseFromJson(json, fromJsonT);
}
```

执行代码生成命令（根目录或对应子包）：

```bash
dart run build_runner build --delete-conflicting-outputs
```

#### 代码注解逐一详解（Freezed & JSON 生态）

| 注解 | 所属库 | 通俗作用与原理 | 对应的 Java / Spring 镜像 |
| :--- | :--- | :--- | :--- |
| **`@freezed`** | `freezed_annotation` | 编译期自动生成不可变类、深值相等（`==` / `hashCode`）、`copyWith()`、`toString()` 以及 `sealed` 联合状态类。 | Java `record` + Lombok `@Value` + `@Builder(toBuilder = true)` |
| **`@Default(...)`** | `freezed_annotation` | 为不可变构造参数提供编译期常量默认值，JSON 缺字段时自动兜底。 | Lombok `@Builder.Default` |
| **`@JsonSerializable`** | `json_annotation` | 触发生成 `_$XxxFromJson` / `_$XxxToJson`；`genericArgumentFactories: true` 专门用于 `ApiResponse<T>` 这类泛型响应封装。 | Jackson 自动序列化 + `TypeReference<ApiResponse<T>>` |
| **`@JsonKey`** | `json_annotation` | 精细定制字段映射：`name`（蛇形/驼峰映射）、`includeIfNull: false`、`includeFromJson`/`includeToJson`（只读/只写）、`defaultValue`。 | Jackson `@JsonProperty` + `@JsonInclude` + `@JsonIgnore` |
| **`@JsonValue`** | `json_annotation` | 标注在 `enum` 字段上，控制枚举序列化为自定义字符串/数字值（如 `'PENDING'` / `1`）。 | Jackson `@JsonValue` |

---

## 第 3 章：编译期依赖注入（`injectable`）与类型安全路由（`go_router_builder`）

### 3.1 对标 Spring IoC 的依赖注入源码：`fl_app_client/lib/di/injection.dart`

```dart
import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:get_it/get_it.dart';
import 'package:injectable/injectable.dart';

import 'injection.config.dart';

final GetIt getIt = GetIt.instance;

/// 等价于 Spring @SpringBootApplication 触发容器扫描与 Bean 注册
@InjectableInit(
  initializerName: 'init',
  preferRelativeImports: true,
  asExtension: true,
)
void configureDependencies({String env = Environment.dev}) =>
    getIt.init(environment: env);

/// 等价于 Spring @Configuration 配置类：用于注册第三方库对象（如 Dio / ApiClient）
@module
abstract class NetworkModule {
  @lazySingleton
  FlspApiClient apiClient(@Named('baseUrl') String baseUrl) =>
      FlspApiClient(baseUrl: baseUrl);

  @dev
  @Named('baseUrl')
  String get devBaseUrl => 'http://localhost:8081';

  @prod
  @Named('baseUrl')
  String get prodBaseUrl => 'https://api.eneisyou.me';
}
```

### 3.2 类型安全声明式路由源码：`fl_app_client/lib/router/app_routes.dart`

```dart
import 'package:flutter/widgets.dart';
import 'package:go_router/go_router.dart';

part 'app_routes.g.dart';

/// 首页路由：`/`，支持子路由 `/projects/:slug`（浏览器地址栏直达深链接！）
@TypedGoRoute<HomeRoute>(
  path: '/',
  routes: [
    TypedGoRoute<ProjectDetailRoute>(path: 'projects/:slug'),
  ],
)
class HomeRoute extends GoRouteData with $HomeRoute {
  const HomeRoute();

  @override
  Widget build(BuildContext context, GoRouterState state) =>
      const Placeholder(); // 实际指向 HomePage()
}

class ProjectDetailRoute extends GoRouteData with $ProjectDetailRoute {
  const ProjectDetailRoute({required this.slug});

  /// 自动映射 URL 中的 :slug 路径参数，跳转时完全类型安全：
  /// ProjectDetailRoute(slug: 'flsp').go(context);
  final String slug;

  @override
  Widget build(BuildContext context, GoRouterState state) =>
      const Placeholder(); // 实际指向 ProjectDetailPage(slug: slug)
}
```

#### 代码注解逐一详解（DI 与路由代码生成）

| 注解 | 所属库 | 通俗作用与原理 | 对应的 Spring 注解 |
| :--- | :--- | :--- | :--- |
| **`@InjectableInit`** | `injectable` | 扫描项目内所有 DI 注解，生成 `injection.config.dart` 注册表。 | `@ComponentScan` |
| **`@singleton` / `@lazySingleton`** | `injectable` | 注册单例服务（前者启动即创建，后者首次 `getIt<T>()` 时懒加载）。 | `@Component` / `@Service` + `@Lazy` |
| **`@injectable`** | `injectable` | 每次获取都创建新实例（极其适合页面级 `Bloc`，退出页面自动释放）。 | `@Scope("prototype")` |
| **`@module`** | `injectable` | 在抽象类里用方法注册无法加注解的第三方对象（如 `Dio`、`SharedPreferences`）。 | `@Configuration` + `@Bean` |
| **`@Named` / `@dev` / `@prod`** | `injectable` | 按名称区分同类型 Bean、按运行环境切换配置（如开发/生产 API 域名）。 | `@Qualifier` + `@Profile("dev" / "prod")` |
| **`@TypedGoRoute` / `@TypedShellRoute`** | `go_router` | 为 Web/App 路由生成强类型跳转方法，彻底杜绝手拼 `'/projects/' + id` 拼错路径的 Bug。 | `@RequestMapping` + `@PathVariable` |
