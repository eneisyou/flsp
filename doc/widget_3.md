# Flutter + Dart 3.14 现代全栈实战手册（下）：企业级 Bloc、`go_router`、Web 优化与测试金字塔

> **阅读指南**：本篇对应 `flsp` 主应用 **`fl_app_client`**，完整串起企业级 `Bloc` 状态机、`go_router` Web 路由、与 Spring 后端联调、Flutter Web 性能调优，以及与后端第 8 章对称的 **Dart/Flutter 测试金字塔**。

---

## 第 7 章：企业级状态管理 —— `Cubit` 与 `Bloc` 实战

什么时候用 **`Cubit`**，什么时候用 **`Bloc`**？
- **`Cubit`**（轻量直接调方法）：适合简单状态切换，如 **明暗主题切换（`ThemeCubit`）**、数字分身抽屉开关。
- **`Bloc`**（严格 `Event -> Handler -> State` 单向流）：适合复杂异步业务、需要追踪操作轨迹、或需要并发控制（如防抖搜索、防重复提交面试邀约、加载作品集数据 `ResumeBloc`、`TwinChatBloc`）。

### 7.1 `Bloc` + `@freezed` + `@injectable` 完整源码：`fl_app_client/lib/features/resume/bloc/resume_bloc.dart`

```dart
import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

part 'resume_bloc.freezed.dart';

@freezed
sealed class ResumeEvent with _$ResumeEvent {
  const factory ResumeEvent.started() = _Started;
  const factory ResumeEvent.skillFilterChanged(String? category) = _SkillFilterChanged;
}

@freezed
sealed class ResumeState with _$ResumeState {
  const factory ResumeState.initial() = ResumeInitial;
  const factory ResumeState.loading() = ResumeLoading;
  const factory ResumeState.loaded({
    required ProfileDto profile,
    required List<ProjectDto> projects,
    String? selectedCategory,
  }) = ResumeLoaded;
  const factory ResumeState.failure(String message) = ResumeFailure;
}

/// @injectable 标记为每次页面打开创建独立实例，配合 BlocProvider 自动管理生命周期
@injectable
class ResumeBloc extends Bloc<ResumeEvent, ResumeState> {
  ResumeBloc(this._apiClient) : super(const ResumeState.initial()) {
    on<_Started>(_onStarted);
    on<_SkillFilterChanged>(_onSkillFilterChanged);
  }

  final FlspApiClient _apiClient;

  Future<void> _onStarted(_Started event, Emitter<ResumeState> emit) async {
    emit(const ResumeState.loading());
    try {
      // 并行拉取个人档案与精选项目（类似 Java 25 结构化并发）
      final (profile, projects) = await (
        _apiClient.fetchProfile(),
        _apiClient.fetchProjects(),
      ).wait;
      emit(ResumeState.loaded(profile: profile, projects: projects));
    } on ApiException catch (e) {
      emit(ResumeState.failure(e.toUserFriendlyMessage()));
    } catch (e) {
      emit(ResumeState.failure('加载简历数据失败，请稍后重试'));
    }
  }

  void _onSkillFilterChanged(_SkillFilterChanged event, Emitter<ResumeState> emit) {
    final current = state;
    if (current is ResumeLoaded) {
      emit(current.copyWith(selectedCategory: event.category));
    }
  }
}
```

### 7.2 UI 层消费 `Bloc` 的 4 个核心组件对比

| 组件 | 作用 | 什么时候用？ |
| :--- | :--- | :--- |
| **`BlocProvider` / `MultiBlocProvider`** | 向子树注入 `Bloc`/`Cubit` 并在销毁时自动 `close()` | 页面入口或全局根 `MaterialApp` 外层（如 `ThemeCubit`）。 |
| **`BlocBuilder<B, S>`** | 根据状态变化局部重建 UI（支持 `buildWhen` 精准过滤） | 渲染列表、卡片、Loading 骨架屏、错误重试按钮。 |
| **`BlocListener<B, S>`** | 监听状态变化执行**一次性副作用**，**不重建 UI** | 弹出 `SnackBar`（面试邀约提交成功）、路由跳转、打开弹窗。 |
| **`BlocConsumer<B, S>`** | `BlocBuilder` + `BlocListener` 二合一 | 表单提交页（既要切按钮 Loading，又要在成功后弹 Toast）。 |
| **`BlocSelector<B, S, T>`** | 从大 `State` 中只订阅单个字段（如仅订阅 `selectedCategory`） | **性能优化利器**：避免大对象其他字段变化导致无关按钮重绘。 |

---

## 第 8 章：`go_router` Web 路由与全局 Shell 布局

Flutter Web 相比移动端的特殊之处在于 **浏览器地址栏、刷新与分享链接**：
1. 在 `main.dart` 调用 `usePathUrlStrategy()`（来自 `flutter_web_plugins`），把默认丑陋的 `/#/projects/flsp` 变成干净的 `/projects/flsp`（上线静态托管时配好 SPA Fallback 到 `index.html`）。
2. 使用 `ShellRoute`（或 `@TypedShellRoute`）把**毛玻璃顶部导航栏**与**右下角悬浮数字分身聊天气泡**固定在全站外壳上，切换首页与项目详情页时聊天上下文绝不丢失！

---

## 第 9 章：Flutter Web 生产构建与性能优化清单

1. **渲染器与编译模式**：
   - 最新稳定版 Flutter Web 默认支持 **WebAssembly (`flutter build web --wasm`)** 与 CanvasKit 自动回退，复杂渐变、毛玻璃与 60fps 动画流畅度远超旧版 HTML 渲染器。
2. **中文字体体积优化**：
   - 避免打包 15MB 的完整中文字体进资源目录；优先使用系统无衬线字体栈兜底（`PingFang SC` / `Noto Sans SC` CDN 按需分片加载），保持首屏加载极快。
3. **跨域（CORS）与 API 网关**：
   - 开发期后端通过 `sp_lib_config` 的统一 CORS 自动装配放行 `http://localhost:*`；生产期将 Flutter Web 与后端 API 挂在同一主域名下的不同子域名（如 `eneisyou.me` 与 `api.eneisyou.me`），并在云端配置精确的 `allowed-origins`。

---

## 第 10 章：Dart / Flutter 自动化测试金字塔

与后端第 8 章（单测 → 切片测试 → 集成测试）完全对称，前端也按三层构建自动化防线：

### 10.1 `bloc_test` 状态机单元测试源码

```dart
import 'package:bloc_test/bloc_test.dart';
import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mocktail/mocktail.dart';
import 'package:fl_app_client/features/resume/bloc/resume_bloc.dart';

class MockFlspApiClient extends Mock implements FlspApiClient {}

void main() {
  late MockFlspApiClient apiClient;

  setUp(() {
    apiClient = MockFlspApiClient();
  });

  blocTest<ResumeBloc, ResumeState>(
    '触发 started 事件后，应依次发出 loading -> loaded 状态',
    build: () {
      when(() => apiClient.fetchProfile()).thenAnswer(
        (_) async => const ProfileDto(id: 1, fullName: 'Eneisyou', headline: 'Full-Stack'),
      );
      when(() => apiClient.fetchProjects()).thenAnswer((_) async => const []);
      return ResumeBloc(apiClient);
    },
    act: (bloc) => bloc.add(const ResumeEvent.started()),
    expect: () => [
      const ResumeState.loading(),
      isA<ResumeLoaded>().having((s) => s.profile.fullName, 'fullName', 'Eneisyou'),
    ],
  );
}
```

### 10.2 三层测试对照总表

| 测试层级 | 核心工具 | 速度 | 测试目标（`flsp` 实践） |
| :--- | :--- | :--- | :--- |
| **1. 纯 Dart 单元测试** | `package:test` + `mocktail` | 毫秒级 | `da_pkg_common` 的 JSON 反序列化、错误处理、工具函数 |
| **2. Bloc 状态机测试** | `bloc_test` + `mocktail` | 毫秒级 | `ResumeBloc` / `VisitorBloc` / `TwinChatBloc` 的所有成功/异常/边界状态流转 |
| **3. Widget 组件测试** | `flutter_test` (`WidgetTester`) | 秒级 | `fl_pkg_widget` 的明暗主题、响应式断点渲染、表单校验交互与动效渲染不报错 |

---

## 附录：Dart / Flutter 注解与核心组件高频速查总表

| 分类 | 核心清单 | 一句话定位 |
| :--- | :--- | :--- |
| **Dart & `meta` 注解** | `@override`, `@immutable`, `@visibleForTesting`, `@useResult`, `@protected`, `@mustCallSuper`, `@Deprecated`, `@pragma` | 编译器契约检查、不可变约束与 AOT 裁剪保护 |
| **代码生成注解** | `@freezed`, `@Default`, `@JsonSerializable`, `@JsonKey`, `@JsonValue`, `@InjectableInit`, `@singleton`, `@lazySingleton`, `@injectable`, `@module`, `@Named`, `@TypedGoRoute` | 零反射不可变模型、JSON 编解码、编译期 DI 与强类型路由 |
| **布局与响应式** | `Row`/`Column(spacing:)`, `Wrap`, `Stack`, `CustomScrollView`, `SliverAppBar`, `SliverGrid`, `ConstrainedBox`, `LayoutBuilder`, `MediaQuery.sizeOf` | 自适应桌面/平板/移动端的高性能排版骨架 |
| **主题与视觉** | `ColorScheme.fromSeed`, `ThemeExtension`, `BackdropFilter`, `ClipRRect`, `RepaintBoundary`, `LinearGradient` | Material 3 双主题平滑过渡与玻璃拟态质感 |
| **动效体系** | `AnimatedContainer`, `AnimatedSwitcher`, `TweenAnimationBuilder`, `AnimationController`, `CurvedAnimation`, `AnimatedBuilder`, `MouseRegion`, `Hero` | 从微交互 Hover 到交错入场与跨页共享元素转场 |
| **状态与测试** | `Bloc`, `Cubit`, `BlocProvider`, `BlocBuilder`, `BlocListener`, `BlocConsumer`, `BlocSelector`, `blocTest`, `testWidgets`, `Mock` (`mocktail`) | 企业级单向状态流与全覆盖自动化测试 |
