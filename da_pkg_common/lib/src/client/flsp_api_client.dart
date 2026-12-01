// =============================================================================
// 【L1 文件定位】全栈统一 REST API 客户端（基于纯 Dart Dio 5，零 Flutter 依赖）
// -----------------------------------------------------------------------------
// - 职责：作为前端唯一的 HTTP 通信出口，集中封装对后端 3 个对外 REST 微服务的全部调用、
//   统一外层信封解包（`ApiResponse<T>`）以及语义化错误翻译（`ApiException`）：
//   1) `sp_svc_resume`（默认 `http://localhost:8081`）：首屏简历聚合包、JPA 项目列表/详情、
//      MyBatis 动态技能筛选与 `GROUP BY` 聚合报表；
//   2) `sp_svc_visitor`（默认 `http://localhost:8082`）：公开访客留言、提交面试邀约、项目点赞与浏览量；
//   3) `sp_svc_twin`（默认 `http://localhost:8083`）：Spring AI 2.0 数字分身对话与推荐提问引导。
// - 上下游联动：
//   * 依赖注入：在 `fl_app_client/lib/di/injection.dart` 通过 `@lazySingleton` 注册为全局单例，
//     并读取 `--dart-define` 注入的云端各微服务 HTTPS 域名；
//   * 业务消费方：`ResumeBloc`、`VisitorCubit`、`TwinChatBloc`；
//   * 后端 CORS 放行：由 `sp_lib_config/.../WebCommonAutoConfiguration` 统一放开 `/api/**` 跨域请求。
// =============================================================================

import 'package:dio/dio.dart';

import '../model/api_exception.dart';
import '../model/api_response.dart';
import '../model/resume_models.dart';

/// 全栈统一 REST API 客户端（门面模式 + 泛型模板方法管道）。
///
/// - 为什么不直接在 Bloc/Cubit 里零散调用 `Dio.get(...)`？
///   [架构规范] 集中收敛 URL 拼接、超时策略、蛇形 JSON 解码、统一信封校验与异常翻译后，
///   上层状态管理只面向强类型 `Future<XxxDto>` 编程，且单元测试只需注入 Mock `Dio` 即可覆盖全链路！
class FlspApiClient {
  /// 构造 API 客户端；本地联调默认指向 8081/8082/8083，云端发布时由 DI 覆盖为真实 HTTPS 域名。
  FlspApiClient({
    this.resumeBaseUrl = 'http://localhost:8081',
    this.visitorBaseUrl = 'http://localhost:8082',
    this.twinBaseUrl = 'http://localhost:8083',
    // 【可测试性设计 · 依赖倒置】允许单元测试注入自定义或 Mock `Dio` 实例；未传时创建生产默认配置。
    Dio? dio,
  }) : _dio =
           dio ??
           Dio(
             BaseOptions(
               // 【前端健壮性规范 · 快速失败与降级】
               // 连接超时设为 4 秒、接收超时设为 12 秒（兼顾 AI 分身流式思考耗时）：
               // 若后端离线或 Serverless 冷启动不可达，前端能在 4 秒内捕获连接错误并无缝切入
               // `DemoResumeData` 离线演示模式，绝不让访客面对无限 Loading 白屏！
               connectTimeout: const Duration(seconds: 4),
               receiveTimeout: const Duration(seconds: 12),
               headers: const {
                 'Accept': 'application/json',
                 'Content-Type': 'application/json',
               },
             ),
           );

  /// 简历与作品集微服务基地址（对应后端 `sp_svc_resume`）。
  final String resumeBaseUrl;

  /// 访客留言与点赞统计微服务基地址（对应后端 `sp_svc_visitor`）。
  final String visitorBaseUrl;

  /// AI 数字分身微服务基地址（对应后端 `sp_svc_twin`）。
  final String twinBaseUrl;

  /// 底层复用的 Dio HTTP 客户端实例（持有连接池与默认超时配置）。
  final Dio _dio;

  // ---------------------------------------------------------------------------
  // 1. sp_svc_resume (8081) —— JPA（档案/项目）+ MyBatis（技能/聚合报表）
  // ---------------------------------------------------------------------------

  /// 拉取首屏全量简历聚合包（单次 RTT 获取名片+履历+技能+项目，后端命中 `ResumeCacheManager` Redis/内存缓存）。
  Future<ResumeBundleDto> fetchResumeBundle() async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(resumeBaseUrl)}/api/v1/resume/bundle',
      ),
      (raw) => ResumeBundleDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  /// 单独拉取个人名片信息（对应 `GET /api/v1/resume/profile`）。
  Future<ProfileDto> fetchProfile() async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(resumeBaseUrl)}/api/v1/resume/profile',
      ),
      (raw) => ProfileDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  /// 查询全部项目作品列表（后端由 Spring Data JPA `ProjectRepository` 驱动，按 `display_order` 升序返回）。
  Future<List<ProjectDto>> fetchProjects() async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(resumeBaseUrl)}/api/v1/resume/projects',
      ),
      // 【性能与不可变细节】`toList(growable: false)` 生成定长列表，减少 Dart 堆内存碎片并契合不可变状态树。
      (raw) => (raw as List<dynamic>)
          .map((e) => ProjectDto.fromJson(e as Map<String, dynamic>))
          .toList(growable: false),
    );
  }

  /// 按 URL 唯一标识查询单个项目详情（用于前端右侧面板局域路由 `/projects/:slug` 直接刷新深链落地）。
  Future<ProjectDto> fetchProjectBySlug(String slug) async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        // 【安全规范】路径参数必须经 `Uri.encodeComponent` 编码，防止特殊字符（如 `/`, `?`, `#`）造成路径注入。
        '${_trim(resumeBaseUrl)}/api/v1/resume/projects/${Uri.encodeComponent(slug)}',
      ),
      (raw) => ProjectDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  /// 按可选条件动态查询技能列表（后端由 MyBatis 4.0.1 `SkillMapper` XML `<where>/<if>` 动态 SQL 驱动）。
  Future<List<SkillDto>> fetchSkills({
    String? category,
    int? minProficiency,
  }) async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(resumeBaseUrl)}/api/v1/resume/skills',
        queryParameters: <String, dynamic>{
          // 【Dart Collection-if 语法】仅当分类非空字符串时才附加查询参数，避免发 `?category=` 干扰后端动态 SQL。
          if (category != null && category.isNotEmpty) 'category': category,
          // 【Dart 3.8+ 现代语法 · Null-Aware Map Element】`?minProficiency` 在值为 null 时自动省略整个键值对，比 `if (x != null)` 更精炼！
          'minProficiency': ?minProficiency,
        },
      ),
      (raw) => (raw as List<dynamic>)
          .map((e) => SkillDto.fromJson(e as Map<String, dynamic>))
          .toList(growable: false),
    );
  }

  /// 获取简历技能分类聚合与项目统计报表（对接后端 MyBatis `GROUP BY` + JPA 联合聚合接口 `/analytics`）。
  Future<ResumeAnalyticsDto> fetchResumeAnalytics() async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(resumeBaseUrl)}/api/v1/resume/analytics',
      ),
      (raw) => ResumeAnalyticsDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  // ---------------------------------------------------------------------------
  // 2. sp_svc_visitor (8082) —— 访客留言 / 面试邀约 / 项目点赞与浏览计数
  // ---------------------------------------------------------------------------

  /// 拉取已审核公开的访客留言墙列表（对应 `GET /api/v1/visitor/messages`）。
  Future<List<VisitorMessageDto>> fetchVisitorMessages() async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(visitorBaseUrl)}/api/v1/visitor/messages',
      ),
      (raw) => (raw as List<dynamic>)
          .map((e) => VisitorMessageDto.fromJson(e as Map<String, dynamic>))
          .toList(growable: false),
    );
  }

  /// 提交访客留言或面试邀约（对应 `POST /api/v1/visitor/messages`，后端同步入库并通过 RabbitMQ 异步通知）。
  Future<VisitorMessageDto> submitVisitorMessage(
    SubmitVisitorMessageRequest request,
  ) async {
    return _request(
      () => _dio.post<Map<String, dynamic>>(
        '${_trim(visitorBaseUrl)}/api/v1/visitor/messages',
        data: request.toJson(),
      ),
      (raw) => VisitorMessageDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  /// 批量拉取全部项目的实时点赞数与浏览量（用于 `01` 作品集列表初始化徽标计数）。
  Future<List<ProjectLikeStatsDto>> fetchProjectStats() async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(visitorBaseUrl)}/api/v1/visitor/stats',
      ),
      (raw) => (raw as List<dynamic>)
          .map((e) => ProjectLikeStatsDto.fromJson(e as Map<String, dynamic>))
          .toList(growable: false),
    );
  }

  /// 为指定项目点赞 +1（后端经 Redis 原子自增与限流校验后返回最新计数值）。
  Future<ProjectLikeStatsDto> likeProject(String slug) async {
    return _request(
      () => _dio.post<Map<String, dynamic>>(
        '${_trim(visitorBaseUrl)}/api/v1/visitor/stats/${Uri.encodeComponent(slug)}/like',
      ),
      (raw) => ProjectLikeStatsDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  /// 记录一次项目详情浏览 +1（前端进入 `/projects/:slug` 局域详情视图时静默上报）。
  Future<ProjectLikeStatsDto> recordProjectView(String slug) async {
    return _request(
      () => _dio.post<Map<String, dynamic>>(
        '${_trim(visitorBaseUrl)}/api/v1/visitor/stats/${Uri.encodeComponent(slug)}/view',
      ),
      (raw) => ProjectLikeStatsDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  // ---------------------------------------------------------------------------
  // 3. sp_svc_twin (8083) —— AI 数字分身（Resilience4j 熔断 + @RedisHash 会话 + Spring AI 2.0）
  // ---------------------------------------------------------------------------

  /// 向 AI 数字分身提问（后端自动调用 Spring AI Tool Calling 实时查简历，支持代发面试邀约）。
  Future<TwinChatResponseDto> askDigitalTwin({
    required String question,
    String? visitorName,
    String? company,
    String? contact,
  }) async {
    return _request(
      () => _dio.post<Map<String, dynamic>>(
        '${_trim(twinBaseUrl)}/api/v1/twin/chat',
        // 【Dart 语法技巧 · Collection-if 条件键值】仅当访客主动填写了可选联系信息时才写入 JSON Body，
        // 避免向后端传输大量 `null` 或空字符串字段，保持 HTTP 请求载荷整洁且契合 Jakarta Validation。
        data: <String, dynamic>{
          'question': question,
          if (visitorName != null && visitorName.isNotEmpty)
            'visitor_name': visitorName,
          if (company != null && company.isNotEmpty) 'company': company,
          if (contact != null && contact.isNotEmpty) 'contact': contact,
        },
      ),
      (raw) => TwinChatResponseDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  /// 拉取推荐提问引导词列表（渲染在 `04 AI 数字分身` 聊天框上方供面试官一键点击发问）。
  Future<List<String>> fetchTwinSuggestions() async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(twinBaseUrl)}/api/v1/twin/suggestions',
      ),
      (raw) => (raw as List<dynamic>)
          .map((e) => e.toString())
          .toList(growable: false),
    );
  }

  // ---------------------------------------------------------------------------
  // 4. 统一响应信封拆包与异常翻译中心（消除全文件重复 try-catch 样板）
  // ---------------------------------------------------------------------------

  /// 统一泛型请求执行管道（模板方法模式）。
  ///
  /// 【四步执行流程】
  /// 1) 执行传入的 Dio 请求闭包 `call()` 并校验响应体非空；
  /// 2) 通过 `ApiResponse<T>.fromJson(body, fromJsonT)` 反序列化外层信封与内层业务泛型 `T`；
  /// 3) 若业务码非 `200` 或 `data` 为 `null`，立即抛出携带 `traceId` 的强类型 [ApiException]；
  /// 4) 捕获底层 [DioException] 并委托 [_mapDioException] 翻译，捕获意外解码错误兜底为 `code: -1`。
  Future<T> _request<T>(
    Future<Response<Map<String, dynamic>>> Function() call,
    T Function(Object? json) fromJsonT,
  ) async {
    try {
      final response = await call();
      final body = response.data;
      // 【防御性校验】部分代理网关（如 502/204）可能返回空响应体，提前拦截给出明确中文诊断
      if (body == null) {
        throw ApiException(
          code: response.statusCode ?? 500,
          message: '服务器返回空响应体',
          statusCode: response.statusCode,
        );
      }

      // 【关键】借助 `@JsonSerializable(genericArgumentFactories: true)` 零反射解码外层信封 + 内层 T
      final envelope = ApiResponse<T>.fromJson(body, fromJsonT);
      if (!envelope.isSuccess || envelope.data == null) {
        throw ApiException(
          code: envelope.code,
          message: envelope.message,
          traceId: envelope.traceId,
          statusCode: response.statusCode,
        );
      }
      // 经过上方 `envelope.data == null` 守卫后，此处强转为非空泛型 `T` 100% 安全
      return envelope.data as T;
    } on ApiException {
      // 【异常透传规范】已构造好的业务异常直接 `rethrow` 保留原始调用栈，不重复包装
      rethrow;
    } on DioException catch (e) {
      throw _mapDioException(e);
    } catch (e) {
      // 兜底捕获 JSON 字段类型不匹配等未知异常，防止未捕获 TypeError 击穿 UI
      throw ApiException(code: -1, message: '数据解析异常: $e');
    }
  }

  /// 将底层 [DioException] 翻译为面向业务层的强类型 [ApiException]。
  ///
  /// 【优先级策略】
  /// 1) 若服务端已返回结构化 JSON（即后端 `GlobalExceptionHandler` 输出的 `ApiResponse.error`，
  ///    如 400 参数校验提示、429 限流提示），优先提取其 `code` / `message` / `trace_id`；
  /// 2) 若服务端不可达（断网、DNS 失败、超时、主动取消），使用 Dart 3 `switch` 表达式给出可读中文提示。
  ApiException _mapDioException(DioException e) {
    final statusCode = e.response?.statusCode;
    final data = e.response?.data;
    if (data is Map<String, dynamic>) {
      final code = data['code'] is int
          ? data['code'] as int
          : (statusCode ?? 500);
      final message = data['message'] is String
          ? data['message'] as String
          : (e.message ?? '服务请求失败');
      final traceId = data['trace_id'] as String?;
      return ApiException(
        code: code,
        message: message,
        traceId: traceId,
        statusCode: statusCode,
      );
    }

    // 【Dart 3 现代语法 · Switch 表达式 + 逻辑或模式匹配 (`||`)】
    // 相比传统 `switch-case-break`，表达式直接返回值且由编译器保证穷尽性，彻底杜绝漏写 break 的隐患。
    final friendlyMessage = switch (e.type) {
      DioExceptionType.connectionTimeout ||
      DioExceptionType.sendTimeout ||
      DioExceptionType.receiveTimeout => '请求超时，请检查后端微服务是否已启动',
      DioExceptionType.connectionError => '无法连接后端服务，已自动回退至本地演示模式',
      DioExceptionType.cancel => '请求已取消',
      _ => e.message ?? '网络通信异常',
    };

    return ApiException(
      code: statusCode ?? -1,
      message: friendlyMessage,
      statusCode: statusCode,
    );
  }

  /// 规范化服务基地址：剥离末尾多余斜杠 `/`，避免拼接路径时出现 `//api/v1/...` 双斜杠异常。
  String _trim(String baseUrl) => baseUrl.endsWith('/')
      ? baseUrl.substring(0, baseUrl.length - 1)
      : baseUrl;
}
