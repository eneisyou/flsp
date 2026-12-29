// =============================================================================
// 【文件定位】前端统一远程 HTTP 请求客户端（da_pkg_common/lib/src/client/flsp_api_client.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 远程请求层（client/），与本地离线数据源 `local/` 相对。
// - 【作用与原理】
//   基于纯 Dart 的 Dio 5 封装前端对后端双模块化单体（`sp_app_flsp_mybatis` / `sp_app_flsp_jpa`，
//   本地默认监听 `http://localhost:8080`）全部三大公开 REST 接口域（简历、访客、AI 数字分身）的调用，并集中完成：
//   1. 拼接统一根地址 `apiBaseUrl`（支持按需覆盖单个业务域地址）与接口路径；
//   2. 统一解包后端外层 `ApiResponse<T>` 信封并核验 `code == 200` 与 `data != null`；
//   3. 将超时、断网、HTTP 4xx/5xx 与字段解析异常统一翻译为强类型 `ApiException` 抛给上层仓储。
//   注意：本类只负责发出网络请求和抛出真实异常，绝不夹杂本地离线假数据切换（该职责归 `repository/`）。
// - 【多对多关联文件】
//   * 依赖注入创建方（均以全局单例注册）：
//     - fl_app_client_bloc/lib/di/injection.dart（DataDependencyModule.apiClient）
//     - fl_app_client_cubit/lib/di/injection.dart（DataDependencyModule.apiClient）
//     - fl_app_client_riverpod/lib/providers/data_providers.dart（flspApiClientProvider）
//   * 上游调用方：
//     - da_pkg_common/lib/src/repository/resume_repository.dart
//     - da_pkg_common/lib/src/repository/visitor_repository.dart
//     - da_pkg_common/lib/src/repository/twin_repository.dart
//   * 下游对应后端：
//     - sp_app_flsp_mybatis 与 sp_app_flsp_jpa（聚合 `/api/v1/resume/**`、`/api/v1/visitor/**`、`/api/v1/twin/**`）；
//     - 跨域放行配置在 sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java
//       与 sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java。
// =============================================================================

// 导入纯 Dart HTTP 客户端库 Dio 5（负责连接池、超时、JSON 自动解码与异常分类）
import 'package:dio/dio.dart';

// 导入统一异常类、外层响应信封和全部不可变业务 DTO 模型
import '../model/api_exception.dart';
import '../model/api_response.dart';
import '../model/resume_models.dart';

/// 全栈统一远程 HTTP 请求客户端。
///
/// 【作用与原理】为什么不直接在状态层或页面里散落 `Dio().get(...)`？
/// 【规则级别】《工程规范》把超时时间、公共请求头、URL 编码、外层信封解包和异常翻译集中收口在本类后，
/// 上层仓储只面对强类型的 `Future<ProjectDto>` 编程；单测时只需经构造器传入挂有自定义适配器的 [Dio]，
/// 即可不连真实网络验证全部请求与异常解析逻辑。
class FlspApiClient {
  /// 创建远程 HTTP 客户端；模块化单体本地默认统一连接 `http://localhost:8080`，
  /// 生产构建时由 `.github/workflows/uat.yaml` 通过 `--dart-define=API_BASE_URL=...` 注入云端 HTTPS 入口。
  ///
  /// 参数说明：
  /// - [apiBaseUrl]：后端模块化单体统一基址（来自 `--dart-define=API_BASE_URL`，本地默认 `'http://localhost:8080'`）；
  /// - [resumeBaseUrl]：可选覆盖简历域根地址（未传时复用 [apiBaseUrl]）；
  /// - [visitorBaseUrl]：可选覆盖访客域根地址（未传时复用 [apiBaseUrl]）；
  /// - [twinBaseUrl]：可选覆盖 AI 分身域根地址（未传时复用 [apiBaseUrl]）；
  /// - [dio]：可选自定义 [Dio] 实例（生产不传使用默认超时配置；单测在 `da_pkg_common/test/da_pkg_common_test.dart`
  ///   传入挂载 `_StubHttpClientAdapter` 的 [Dio] 模拟在线与断网场景）。
  FlspApiClient({
    // 形参 apiBaseUrl：后端单体统一入口 URL（默认本地 8080 端口）
    String apiBaseUrl = 'http://localhost:8080',
    // 形参 resumeBaseUrl：可选单独覆盖简历接口域基址（通常留空复用 apiBaseUrl）
    String? resumeBaseUrl,
    // 形参 visitorBaseUrl：可选单独覆盖访客接口域基址（通常留空复用 apiBaseUrl）
    String? visitorBaseUrl,
    // 形参 twinBaseUrl：可选单独覆盖 AI 数字分身接口域基址（通常留空复用 apiBaseUrl）
    String? twinBaseUrl,
    // 形参 dio：可选外部传入的 Dio 实例（供单测注入内存桩适配器）
    Dio? dio,
  }) : resumeBaseUrl = resumeBaseUrl ?? apiBaseUrl,
       visitorBaseUrl = visitorBaseUrl ?? apiBaseUrl,
       twinBaseUrl = twinBaseUrl ?? apiBaseUrl,
       _dio =
           dio ??
           Dio(
             BaseOptions(
               // 【作用与原理】连接超时设短为 4 秒、响应读取超时设为 12 秒（留出 AI 回答生成时间）：
               // 当纯前端打开但本地后端未启动时，4 秒内即可快速超时并由仓储层切回本地离线演示数据集，避免长时间白屏。
               // 【规则级别】《工程规范》
               connectTimeout: const Duration(seconds: 4),
               receiveTimeout: const Duration(seconds: 12),
               // 显式声明只接收和发送 JSON 媒体类型，对齐后端 Spring MVC Jackson 编解码
               headers: const {
                 'Accept': 'application/json',
                 'Content-Type': 'application/json',
               },
             ),
           );

  /// 简历业务域接口根地址（默认复用 [FlspApiClient] 传入的统一单体 `apiBaseUrl`）。
  final String resumeBaseUrl;

  /// 访客互动业务域接口根地址（默认复用统一单体 `apiBaseUrl`）。
  final String visitorBaseUrl;

  /// AI 数字分身业务域接口根地址（默认复用统一单体 `apiBaseUrl`）。
  final String twinBaseUrl;

  /// 内部复用的 Dio 实例，维护 HTTP 连接池、默认超时与基础请求头。
  final Dio _dio;

  // 【分区】一、简历与作品集领域接口（`/api/v1/resume/**`，后端由 sp_svc_resume_mybatis 或 sp_svc_resume_jpa 提供）

  /// 一次性拉取首屏完整简历数据（名片 + 履历 + 技能 + 项目），由 `ResumeRepository.loadResumeSnapshot` 并发调用。
  Future<ResumeBundleDto> fetchResumeBundle() async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(resumeBaseUrl)}/api/v1/resume/bundle',
      ),
      (raw) => ResumeBundleDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  /// 单独拉取个人名片资料（对应后端 `GET /api/v1/resume/profile`）。
  Future<ProfileDto> fetchProfile() async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(resumeBaseUrl)}/api/v1/resume/profile',
      ),
      (raw) => ProfileDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  /// 查询全部精选作品列表（对应后端 `GET /api/v1/resume/projects`，按 `display_order` 升序返回）。
  Future<List<ProjectDto>> fetchProjects() async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(resumeBaseUrl)}/api/v1/resume/projects',
      ),
      // 【作用与原理】设置 growable: false 创建定长列表，减少内存开销并防止调用方意外执行 .add() 修改返回列表
      (raw) => (raw as List<dynamic>)
          .map((e) => ProjectDto.fromJson(e as Map<String, dynamic>))
          .toList(growable: false),
    );
  }

  /// 按项目的 URL 唯一标识查询单个项目详情（对应后端 `GET /api/v1/resume/projects/{slug}`）。
  ///
  /// 参数说明：
  /// - [slug]：目标作品集的 URL 路由标识（来自 `ProjectDto.slug` 或右侧局域路由 `/projects/:slug`）。
  Future<ProjectDto> fetchProjectBySlug(
    // 形参 slug：待查询项目的唯一 URL 标识（经 Uri.encodeComponent 编码后拼入路径）
    String slug,
  ) async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        // 【避坑提醒】拼入 URL 路径的参数必须调用 Uri.encodeComponent 编码，防止包含 `/`、`?`、`#` 破坏路径结构
        '${_trim(resumeBaseUrl)}/api/v1/resume/projects/${Uri.encodeComponent(slug)}',
      ),
      (raw) => ProjectDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  /// 按可选分类名与最低熟练度条件查询技能列表（对应后端 `GET /api/v1/resume/skills` 动态查询）。
  ///
  /// 参数说明：
  /// - [category]：可选技能分类名（非空字符串时作为查询参数 `category` 传给后端）；
  /// - [minProficiency]：可选最低熟练度阈值（非 `null` 时作为查询参数 `minProficiency` 传给后端）。
  Future<List<SkillDto>> fetchSkills({
    // 形参 category：可选技能分类筛选名（为空串或 null 时不发送该查询参数）
    String? category,
    // 形参 minProficiency：可选最低熟练度分数筛选阈值（为 null 时由空感知语法自动省略）
    int? minProficiency,
  }) async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(resumeBaseUrl)}/api/v1/resume/skills',
        queryParameters: <String, dynamic>{
          // 仅分类非空时才写入查询参数，避免发送空值 ?category= 触发后端精确匹配空串
          if (category != null && category.isNotEmpty) 'category': category,
          // Dart 3.8+ 空感知 Map 元素语法：minProficiency 为 null 时自动跳过该键值对
          'minProficiency': ?minProficiency,
        },
      ),
      (raw) => (raw as List<dynamic>)
          .map((e) => SkillDto.fromJson(e as Map<String, dynamic>))
          .toList(growable: false),
    );
  }

  /// 拉取简历技能分类统计与项目计数报表（对应后端 `GET /api/v1/resume/analytics`），由 `ResumeRepository.loadResumeSnapshot` 并发调用。
  Future<ResumeAnalyticsDto> fetchResumeAnalytics() async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(resumeBaseUrl)}/api/v1/resume/analytics',
      ),
      (raw) => ResumeAnalyticsDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  // 【分区】二、访客留言与项目互动统计接口（`/api/v1/visitor/**`，后端由 sp_svc_visitor_mybatis 或 sp_svc_visitor_jpa 提供）

  /// 拉取全部已审核通过的公开访客留言（对应后端 `GET /api/v1/visitor/messages`），由 `VisitorRepository.loadInitialData` 调用。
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

  /// 提交一条新的访客留言或面试邀约（对应后端 `POST /api/v1/visitor/messages`），由 `VisitorRepository.submitMessageDetailed` 调用。
  ///
  /// 参数说明：
  /// - [request]：经前端用例清洗校验后的提交载荷 [SubmitVisitorMessageRequest]（定义在 `resume_models.dart`）。
  Future<VisitorMessageDto> submitVisitorMessage(
    // 形参 request：由 SubmitVisitorInquiryUseCase 组装的不可变提交载荷，经 toJson() 转为蛇形 JSON 发送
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

  /// 拉取全部项目的累计点赞数与浏览量（对应后端 `GET /api/v1/visitor/stats`），由 `VisitorRepository.loadInitialData` 调用。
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

  /// 为指定项目点赞加一（对应后端 `POST /api/v1/visitor/stats/{slug}/like`，后端通过原子 SQL 防止并发丢赞）。
  ///
  /// 参数说明：
  /// - [slug]：被点赞项目的唯一路由标识（来自 `ProjectDto.slug`，由 `VisitorRepository.likeProject` 传入）。
  Future<ProjectLikeStatsDto> likeProject(
    // 形参 slug：目标作品集项目 slug（经 Uri.encodeComponent 安全编码）
    String slug,
  ) async {
    return _request(
      () => _dio.post<Map<String, dynamic>>(
        '${_trim(visitorBaseUrl)}/api/v1/visitor/stats/${Uri.encodeComponent(slug)}/like',
      ),
      (raw) => ProjectLikeStatsDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  /// 为指定项目记录一次浏览量加一（对应后端 `POST /api/v1/visitor/stats/{slug}/view`）。
  ///
  /// 参数说明：
  /// - [slug]：被浏览项目的唯一路由标识（来自 `ProjectDto.slug`）。
  Future<ProjectLikeStatsDto> recordProjectView(
    // 形参 slug：被打开详情页的项目 slug
    String slug,
  ) async {
    return _request(
      () => _dio.post<Map<String, dynamic>>(
        '${_trim(visitorBaseUrl)}/api/v1/visitor/stats/${Uri.encodeComponent(slug)}/view',
      ),
      (raw) => ProjectLikeStatsDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  // 【分区】三、AI 数字分身领域接口（`/api/v1/twin/**`，后端由 sp_svc_twin_vt 或 sp_svc_twin_r4j 提供）

  /// 向后端 AI 数字分身发送一轮提问并等待结构化回答（对应后端 `POST /api/v1/twin/chat`），由 `TwinRepository.ask` 调用。
  ///
  /// 参数说明：
  /// - [question]：用户输入的中文或英文提问正文（必填，来自 `TwinRepository.ask`）；
  /// - [visitorName]：可选访客姓名（非空时写入 JSON `visitor_name`）；
  /// - [company]：可选访客公司名（非空时写入 JSON `company`）；
  /// - [contact]：可选访客联系方式或会话键（非空时写入 JSON `contact`，供后端关联 Redis 多轮上下文）。
  Future<TwinChatResponseDto> askDigitalTwin({
    // 形参 question：发给后端 AI 数字分身的问题正文
    required String question,
    // 形参 visitorName：可选提问访客姓名
    String? visitorName,
    // 形参 company：可选提问访客所在公司
    String? company,
    // 形参 contact：可选联系方式或会话标识（后端据此写入 Redis twin:session:{contact}）
    String? contact,
  }) async {
    return _request(
      () => _dio.post<Map<String, dynamic>>(
        '${_trim(twinBaseUrl)}/api/v1/twin/chat',
        // 仅在可选字段非空时写入请求体，避免向后端传递无意义的空字符串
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

  /// 拉取后端推荐的面试官快捷提问列表（对应后端 `GET /api/v1/twin/suggestions`），由 `TwinRepository.loadSuggestedQuestions` 调用。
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

  // 【分区】四、统一响应解包与异常翻译管道（本类全部公开请求方法复用此内部管道）

  /// 通用请求执行与外层信封解包方法。
  ///
  /// 参数说明：
  /// - [call]：实际发出 Dio 请求的无参闭包（由上方各个公开业务请求方法传入）；
  /// - [fromJsonT]：将 `ApiResponse.data` 原始对象转换为强类型 `T` 的解析函数。
  ///
  /// 【数据流向】
  /// 1. 执行 `call()` 取得 Dio [Response]；
  /// 2. 调用 `ApiResponse<T>.fromJson(body, fromJsonT)` 一次性解包外层信封与内层业务数据；
  /// 3. 核验 `envelope.isSuccess`（`code == 200`）且 `envelope.data != null`，否则抛出带错误码与追踪号的 [ApiException]；
  /// 4. 捕获 [DioException] 或 JSON 类型不匹配异常，全部归一化为 [ApiException] 抛给仓储层。
  Future<T> _request<T>(
    // 形参 call：发起具体 GET/POST 请求的闭包函数
    Future<Response<Map<String, dynamic>>> Function() call,
    // 形参 fromJsonT：把响应体 data 节点转为业务类型 T 的解码函数
    T Function(Object? json) fromJsonT,
  ) async {
    try {
      // 执行底层 Dio HTTP 请求
      final response = await call();
      final body = response.data;
      // 网关异常或服务返回空体时提前抛出明确异常，防止后续 JSON 解码报空指针
      if (body == null) {
        throw ApiException(
          code: response.statusCode ?? 500,
          message: '服务器返回空响应体',
          statusCode: response.statusCode,
        );
      }

      // 解包统一外层信封与内层强类型业务载荷
      final envelope = ApiResponse<T>.fromJson(body, fromJsonT);
      if (!envelope.isSuccess || envelope.data == null) {
        throw ApiException(
          code: envelope.code,
          message: envelope.message,
          traceId: envelope.traceId,
          statusCode: response.statusCode,
        );
      }
      // 上方已校验 data 非空，安全返回强类型业务数据 T
      return envelope.data as T;
    } on ApiException {
      // 已是标准 ApiException 直接原样重抛，保留原始堆栈不重复包装
      rethrow;
    } on DioException catch (e) {
      // 把网络层/协议层 DioException 翻译为携带中文提示的 ApiException
      throw _mapDioException(e);
    } catch (e) {
      // 兜底捕获字段类型不匹配等反序列化错误，防止未捕获的 TypeError 导致前端崩溃
      throw ApiException(code: -1, message: '数据解析异常: $e');
    }
  }

  /// 将 Dio 抛出的网络或 HTTP 错误翻译为可读的 [ApiException]。
  ///
  /// 参数说明：
  /// - [e]：底层 Dio 抛出的 [DioException]（来自上方 `_request` 的 `on DioException` 捕获块）。
  ///
  /// 【作用与原理】若服务端已按 `GlobalExceptionHandler` 返回标准 JSON（400/404/409/429/500），
  /// 优先提取后端返回的业务 `code`、中文 `message` 与 `trace_id`；若是断网或超时未收到 JSON，
  /// 则用 Dart 3 `switch` 表达式映射为友好的中文提示。
  ApiException _mapDioException(
    // 形参 e：Dio 底层捕获的通信或状态码异常对象
    DioException e,
  ) {
    final statusCode = e.response?.statusCode;
    final data = e.response?.data;
    // 后端返回了标准 JSON 错误体时优先透传服务端精准错误码与 trace_id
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

    // 使用 Dart 3 穷尽 switch 表达式把各类网络层失败映射为中文可读提示
    final friendlyMessage = switch (e.type) {
      DioExceptionType.connectionTimeout ||
      DioExceptionType.sendTimeout ||
      DioExceptionType.receiveTimeout => '请求超时，请检查后端单体服务是否已启动',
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

  /// 去除服务根地址末尾可能误带的多余斜杠 `/`，防止拼接 `/api/v1/...` 时产生双斜杠。
  ///
  /// 参数说明：
  /// - [baseUrl]：待规范化的服务基址字符串（来自 [resumeBaseUrl]、[visitorBaseUrl] 或 [twinBaseUrl]）。
  String _trim(
    // 形参 baseUrl：待去除末尾斜杠的基础 URL
    String baseUrl,
  ) => baseUrl.endsWith('/')
      ? baseUrl.substring(0, baseUrl.length - 1)
      : baseUrl;
}
