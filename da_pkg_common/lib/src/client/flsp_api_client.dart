// =============================================================================
// 【文件定位】前端统一远程 HTTP 请求客户端（da_pkg_common/lib/src/client/flsp_api_client.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 远程请求层（client/），与本地离线数据源 `local/` 相对。
// - 【作用与原理】
//   本类基于纯 Dart 的 Dio 5 封装了前端对模块化单体后端（`sp_app_flsp_mybatis` / `sp_app_flsp_jpa`，本地默认监听 `http://localhost:8080`）
//   三大业务接口域（简历、访客、AI 数字分身）的 HTTP 请求，同时集中完成：
//   1. 拼接统一服务地址（`apiBaseUrl`，仍向下兼容单独覆盖某模块地址）与接口路径；
//   2. 统一解包后端最外层的 `ApiResponse<T>` 返回格式并核对 `code == 200`；
//   3. 把所有网络超时、断网、HTTP 4xx/5xx 统一翻译成强类型的 `ApiException` 抛给上层仓储。
//   注意：本类只管“老老实实发请求和报错误”，绝不在里面掺杂断网假数据逻辑（那属于 `repository/` 的职责）。
// - 【依赖来源】
//   本类自身定义在纯 Dart 包 `da_pkg_common` 里，它的全局唯一实例分别由 3 个前端应用创建并注入给三大仓储：
//   * 在 `fl_app_client_bloc/lib/di/injection.dart` 中由 `DataDependencyModule.apiClient(...)` 创建并注册为 `@lazySingleton`；
//   * 在 `fl_app_client_cubit/lib/di/injection.dart` 中由 `DataDependencyModule.apiClient(...)` 创建并注册为 `@lazySingleton`；
//   * 在 `fl_app_client_riverpod/lib/providers/data_providers.dart` 中由 `flspApiClientProvider` 创建并常驻缓存。
// - 【调用链路】
//   * 上游调用方：`ResumeRepository`、`VisitorRepository`、`TwinRepository`；
//   * 下游目标后端：统一对接双模块化单体（`sp_app_flsp_mybatis` 或 `sp_app_flsp_jpa`，默认端口 `8080`，聚合 `/api/v1/resume/**`、`/api/v1/visitor/**`、`/api/v1/twin/**`）；
//   * 浏览器跨域放行由后端公共库 `sp_lib_config/.../WebCommonAutoConfiguration.java` 与 `MonolithApiSecurityAutoConfiguration.java` 统一配置。
// =============================================================================

import 'package:dio/dio.dart';

import '../model/api_exception.dart';
import '../model/api_response.dart';
import '../model/resume_models.dart';

/// 全栈统一远程 HTTP 请求客户端。
///
/// 【作用与原理】为什么不直接在状态层或页面里到处写 `Dio().get(...)`？
/// 【规则级别】《工程规范》 把超时时间、公共请求头、路径编码、统一结果解包和异常翻译全部集中在本类里后，
/// 上层 `Repository` 只需要面对强类型的 `Future<ProjectDto>` 编程；同时在单元测试里，
/// 只要通过构造器参数传入一个带自定义拦截器的 `Dio`，就能不连真实网络毫秒级测完所有接口解析逻辑。
class FlspApiClient {
  /// 创建远程 HTTP 客户端；模块化单体本地默认统一连接 `http://localhost:8080`，上线时由各前端应用的依赖注入配置替换为云端单一 HTTPS 域名。
  /// 若未来需要局部拆分或单测精准打桩，仍可通过可选参数单独覆写某业务域地址。
  FlspApiClient({
    String apiBaseUrl = 'http://localhost:8080',
    String? resumeBaseUrl,
    String? visitorBaseUrl,
    String? twinBaseUrl,
    // 【依赖来源】可选传入自定义 `Dio` 实例：生产代码不传，使用下面默认配置的新 `Dio`；
    // 单元测试（`da_pkg_common_test.dart`）会传入挂了 `_StubHttpClientAdapter` 的 `Dio` 来模拟各种返回和断网。
    Dio? dio,
  }) : resumeBaseUrl = resumeBaseUrl ?? apiBaseUrl,
       visitorBaseUrl = visitorBaseUrl ?? apiBaseUrl,
       twinBaseUrl = twinBaseUrl ?? apiBaseUrl,
       _dio =
           dio ??
           Dio(
             BaseOptions(
               // 【作用与原理】把连接超时设短为 4 秒、读取响应超时设为 12 秒（照顾 AI 数字分身生成回复需要几秒）：
               // 如果用户只打开了纯前端网页而没有启动本地后端，4 秒内就会快速失败并被仓储层自动切到本地演示数据，
               // 避免访客对着白屏一直转圈等待几十秒。
               // 【规则级别】《工程规范》
               connectTimeout: const Duration(seconds: 4),
               receiveTimeout: const Duration(seconds: 12),
               headers: const {
                 'Accept': 'application/json',
                 'Content-Type': 'application/json',
               },
             ),
           );

  /// 简历业务域接口根地址（默认复用统一单体 `apiBaseUrl`，本地默认 `http://localhost:8080`）。
  final String resumeBaseUrl;

  /// 访客互动业务域接口根地址（默认复用统一单体 `apiBaseUrl`，本地默认 `http://localhost:8080`）。
  final String visitorBaseUrl;

  /// AI 数字分身业务域接口根地址（默认复用统一单体 `apiBaseUrl`，本地默认 `http://localhost:8080`）。
  final String twinBaseUrl;

  /// 内部复用的 Dio 实例，负责维护底层网络连接池与默认超时配置。
  final Dio _dio;

  // 【分区】一、简历与作品集领域接口（`/api/v1/resume/**`，后端由 `sp_svc_resume_mybatis` 或 `sp_svc_resume_jpa` 承载）

  /// 一次性拉取首屏完整简历数据（名片 + 履历 + 技能 + 项目），由 `ResumeRepository.loadResumeSnapshot` 调用。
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

  /// 查询全部精选作品列表（对应后端 `GET /api/v1/resume/projects`，按 `display_order` 从小到大排序）。
  Future<List<ProjectDto>> fetchProjects() async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(resumeBaseUrl)}/api/v1/resume/projects',
      ),
      // 【作用与原理】传 `growable: false` 创建固定长度列表，既能节省少量内存，也能防止外部不小心调用 `.add()` 改动返回结果。
      (raw) => (raw as List<dynamic>)
          .map((e) => ProjectDto.fromJson(e as Map<String, dynamic>))
          .toList(growable: false),
    );
  }

  /// 按项目的 URL 唯一标识 `slug` 查询单个项目详情（对应后端 `GET /api/v1/resume/projects/{slug}`）。
  Future<ProjectDto> fetchProjectBySlug(String slug) async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        // 【避坑提醒】拼进 URL 路径的变量一定要经过 `Uri.encodeComponent` 转义，防止参数里万一带有 `/`、`?`、`#` 破坏路由路径。
        '${_trim(resumeBaseUrl)}/api/v1/resume/projects/${Uri.encodeComponent(slug)}',
      ),
      (raw) => ProjectDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  /// 按可选的分类名和最低熟练度查询技能列表（对应后端 `GET /api/v1/resume/skills` 动态条件查询）。
  Future<List<SkillDto>> fetchSkills({
    String? category,
    int? minProficiency,
  }) async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(resumeBaseUrl)}/api/v1/resume/skills',
        queryParameters: <String, dynamic>{
          // 只有分类非空字符串时才放进查询参数，避免发一个空的 `?category=` 干扰后端动态条件判断。
          if (category != null && category.isNotEmpty) 'category': category,
          // 【作用与原理】这是 Dart 3.8+ 引入的空感知 Map 写法：当 `minProficiency` 为 `null` 时会自动跳过整个键值对。
          'minProficiency': ?minProficiency,
        },
      ),
      (raw) => (raw as List<dynamic>)
          .map((e) => SkillDto.fromJson(e as Map<String, dynamic>))
          .toList(growable: false),
    );
  }

  /// 拉取简历的技能分类统计和项目计数报表（对应后端 `GET /api/v1/resume/analytics`），由 `ResumeRepository.loadResumeSnapshot` 并发调用。
  Future<ResumeAnalyticsDto> fetchResumeAnalytics() async {
    return _request(
      () => _dio.get<Map<String, dynamic>>(
        '${_trim(resumeBaseUrl)}/api/v1/resume/analytics',
      ),
      (raw) => ResumeAnalyticsDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  // 【分区】二、访客留言与项目互动统计接口（`/api/v1/visitor/**`，后端由 `sp_svc_visitor_mybatis` 或 `sp_svc_visitor_jpa` 承载）

  /// 拉取所有已审核通过的公开访客留言（对应后端 `GET /api/v1/visitor/messages`），由 `VisitorRepository.loadInitialData` 调用。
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

  /// 向后端提交一条新的访客留言或面试邀约（对应后端 `POST /api/v1/visitor/messages`），由 `VisitorRepository.submitMessageDetailed` 调用。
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

  /// 为指定项目点赞加一（对应后端 `POST /api/v1/visitor/stats/{slug}/like`，后端用原子 UPDATE SQL 防止并发丢赞），由 `VisitorRepository.likeProject` 调用。
  Future<ProjectLikeStatsDto> likeProject(String slug) async {
    return _request(
      () => _dio.post<Map<String, dynamic>>(
        '${_trim(visitorBaseUrl)}/api/v1/visitor/stats/${Uri.encodeComponent(slug)}/like',
      ),
      (raw) => ProjectLikeStatsDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  /// 为指定项目记录一次浏览量加一（对应后端 `POST /api/v1/visitor/stats/{slug}/view`）。
  Future<ProjectLikeStatsDto> recordProjectView(String slug) async {
    return _request(
      () => _dio.post<Map<String, dynamic>>(
        '${_trim(visitorBaseUrl)}/api/v1/visitor/stats/${Uri.encodeComponent(slug)}/view',
      ),
      (raw) => ProjectLikeStatsDto.fromJson(raw as Map<String, dynamic>),
    );
  }

  // 【分区】三、AI 数字分身领域接口（`/api/v1/twin/**`，后端由 `sp_svc_twin_vt` 或 `sp_svc_twin_r4j` 承载）

  /// 向后端 AI 数字分身发送一条问题并等待回复（对应后端 `POST /api/v1/twin/chat`），由 `TwinRepository.ask` 调用。
  Future<TwinChatResponseDto> askDigitalTwin({
    required String question,
    String? visitorName,
    String? company,
    String? contact,
  }) async {
    return _request(
      () => _dio.post<Map<String, dynamic>>(
        '${_trim(twinBaseUrl)}/api/v1/twin/chat',
        // 只在访客真的填写了姓名、公司或联系方式时才写进请求体 JSON，不发无用的空字段。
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

  // 【分区】四、统一响应解包与异常翻译管道（所有公开请求方法都共用这一段逻辑）

  /// 通用请求执行与解包方法。
  ///
  /// 【数据流向】
  /// 第 1 步：执行传入的 Dio 请求 `call()` 拿到 HTTP 响应体；
  /// 第 2 步：把响应体交给 `ApiResponse<T>.fromJson(body, fromJsonT)`，同时解开外层状态信息和内层业务数据；
  /// 第 3 步：确认 `code == 200` 且 `data != null`，否则立刻抛出带错误码和追踪号的 `ApiException`；
  /// 第 4 步：捕获底层 `DioException` 或字段类型不匹配错误，全部转成统一的 `ApiException` 抛给上层仓储处理。
  Future<T> _request<T>(
    Future<Response<Map<String, dynamic>>> Function() call,
    T Function(Object? json) fromJsonT,
  ) async {
    try {
      final response = await call();
      final body = response.data;
      // 如果网关报错或返回了空响应体，直接提前拦截并给出明确的中文提示。
      if (body == null) {
        throw ApiException(
          code: response.statusCode ?? 500,
          message: '服务器返回空响应体',
          statusCode: response.statusCode,
        );
      }

      // 借助 `ApiResponse.fromJson` 和调用方传进来的 `fromJsonT` 函数，一次性完成外层和内层强类型解析。
      final envelope = ApiResponse<T>.fromJson(body, fromJsonT);
      if (!envelope.isSuccess || envelope.data == null) {
        throw ApiException(
          code: envelope.code,
          message: envelope.message,
          traceId: envelope.traceId,
          statusCode: response.statusCode,
        );
      }
      // 上面已经检查过 `envelope.data == null`，这里强转为非空 `T` 是安全的。
      return envelope.data as T;
    } on ApiException {
      // 已经是标准的 `ApiException` 就直接继续往上抛，保留原始堆栈，不要重复再包一层。
      rethrow;
    } on DioException catch (e) {
      throw _mapDioException(e);
    } catch (e) {
      // 兜底捕获 JSON 字段类型不匹配等解析异常，防止未捕获的 TypeError 直接让界面崩溃。
      throw ApiException(code: -1, message: '数据解析异常: $e');
    }
  }

  /// 把 Dio 抛出的底层网络异常翻译成可读的 `ApiException`。
  ///
  /// 【作用与原理】如果服务器已经返回了标准错误 JSON（例如 400 参数校验失败或 429 请求过频），
  /// 优先直接把服务器写的中文原因和 `trace_id` 提取出来；如果是根本连不上服务器或超时，再用 Dart 3 `switch` 表达式给出友好提示。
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

    // 用 Dart 3 的 switch 表达式直接返回匹配到的中文文案，编译器会自动保证所有分支都有返回值且不会漏写 break。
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

  /// 去掉服务地址末尾可能多写的斜杠 `/`，防止和后面的 `/api/v1/...` 拼在一起变成双斜杠 `//api/v1/...`。
  String _trim(String baseUrl) => baseUrl.endsWith('/')
      ? baseUrl.substring(0, baseUrl.length - 1)
      : baseUrl;
}
