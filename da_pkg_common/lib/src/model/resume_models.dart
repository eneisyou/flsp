// =============================================================================
// 【文件定位】前端全部业务数据传输模型（da_pkg_common/lib/src/model/resume_models.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 数据模型（model/）。
// - 【作用与原理】
//   本文件用 Freezed 3.x 定义了前端与后端 3 组业务微服务之间交换的全部 11 个不可变数据类
//   （个人名片、履历、技能、技能统计、全局报表、项目、首屏简历包、访客留言、提交留言请求、项目统计、AI 回复）。
//   所有字段名与类型都和后端 `ja_lib_common/.../ResumeContracts.java` 输出的 JSON 一一对应。
// - 【对比学习】
//   后端用 Java 25 的 `record` 保证数据不可变并自动生成 `equals`/`hashCode`/`toString`；
//   前端用 Dart 地道的 `@freezed` 代码生成获得同等不可变性，并额外得到 `copyWith(...)` 局部拷贝能力。
// - 【调用链路】
//   * 对应后端文件：`ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java`；
//   * 远程反序列化方：`da_pkg_common/lib/src/client/flsp_api_client.dart`；
//   * 本地离线数据方：`da_pkg_common/lib/src/local/demo_resume_data.dart`；
//   * 下游消费方：三大仓储、共享界面包 `fl_pkg_widget` 以及 `fl_app_client_{bloc,cubit,riverpod}` 全部用例和状态层。
// =============================================================================

// 【作用与原理】下面这行指令告诉 Dart 静态分析器，不要对写在 Freezed 工厂构造器参数上的 `@JsonKey` 报错。
//   因为 `@JsonKey` 原本设计是贴在类字段上的，但 Freezed 会在编译期把这些参数注解原样搬到
//   `resume_models.freezed.dart` 里生成的真实字段上，再交给 `json_serializable` 处理。
// 【规则级别】[框架强制] 在 Freezed 工厂构造器参数里写 `@JsonKey` 时，官方要求在文件顶部加上这一行忽略指令。
// ignore_for_file: invalid_annotation_target

import 'package:freezed_annotation/freezed_annotation.dart';

// 【分区】编译期双代码生成器产物声明
// 【作用与原理】本文件同时配合两个代码生成器工作：
//   1. `part 'resume_models.freezed.dart';` 由 `freezed` 生成，负责产出不可变实现类（如 `_ProfileDto`）、
//      `copyWith(...)`、按值比较的 `==` 和 `hashCode` 以及可读的 `toString()`；
//   2. `part 'resume_models.g.dart';` 由 `json_serializable` 生成，负责产出零反射的 `fromJson` 和 `toJson`。
// 【规则级别】[框架强制] 严禁手动修改这两个自动生成的文件；以后增删字段只需在 `da_pkg_common/` 目录运行 `dart run build_runner build`。
part 'resume_models.freezed.dart';
part 'resume_models.g.dart';

// 【分区】一、简历与作品集领域模型（对应后端 `sp_svc_resume_jpa` 8081 / `sp_svc_resume_mybatis` 8181）

/// 个人名片与 3D 形象路径模型，字段结构与后端 `ResumeContracts.ProfileDto` 及表 `t_profile` 一一对应。
// 【注解】@freezed（来自 `package:freezed_annotation`）：告诉 Freezed 3 代码生成器自动为当前抽象类生成
//   不可变实现类 `_ProfileDto`、按字段值比较的 `==`/`hashCode`、`copyWith` 以及 JSON 转换辅助代码。
// 【规则级别】[框架强制] Freezed 3 规定单个构造器的数据类必须写成 `abstract class 类名 with _$类名`。
@freezed
abstract class ProfileDto with _$ProfileDto {
  // 【作用与原理】`const factory` 把构造调用转交给生成文件里的 `_ProfileDto`，这样 `DemoResumeData.profile`
  //   就能在编译期作为常量定型，运行期间无需重复在堆内存里分配新对象。
  const factory ProfileDto({
    required int id,
    // 【注解】@JsonKey(name: 'full_name')（来自 `package:json_annotation`）：
    //   后端 Java 接口按蛇形命名输出 `"full_name"`，这里明确告诉代码生成器把它读进 Dart 驼峰字段 `fullName`。
    @JsonKey(name: 'full_name') required String fullName,
    required String headline,
    // 【注解】@Default('')（来自 `package:freezed_annotation`）：当后端没有返回个人简介或值为 `null` 时，
    //   自动给 `bio` 填入空字符串，这样界面直接显示文本时不会遇到空指针问题。
    @Default('') String bio,
    // 【注解】@Default('')（来自 `package:freezed_annotation`）：当后端没有返回所在城市或值为 `null` 时，
    //   自动填入空字符串，省去各个展示组件反复判空的麻烦。
    @Default('') String location,
    // 【注解】@Default('')（来自 `package:freezed_annotation`）：当后端没有配置联系邮箱或值为 `null` 时，
    //   自动填入空字符串，供名片区和数字分身安全读取。
    @Default('') String email,
    // 【注解】@JsonKey(name: 'github_url')（来自 `package:json_annotation`）：把后端 JSON 里的 `github_url`
    //   对应到 Dart 驼峰属性 `githubUrl`，供顶部导航栏的源码外链按钮使用。
    @JsonKey(name: 'github_url') String? githubUrl,
    // 【注解】@JsonKey(name: 'avatar_model_url')（来自 `package:json_annotation`）：把后端 JSON 里的
    //   `avatar_model_url` 对应到 `avatarModelUrl`，预留给远程 3D 形象资产加载使用。
    @JsonKey(name: 'avatar_model_url') String? avatarModelUrl,
    // 【注解】@JsonKey(name: 'open_to_work') 与 @Default(true)：把后端蛇形键 `open_to_work` 对应到求职状态开关，
    //   如果接口漏传该字段则默认设为 `true`（开放工作机会）。
    @JsonKey(name: 'open_to_work') @Default(true) bool openToWork,
  }) = _ProfileDto;

  /// 把 JSON Map 转为 `ProfileDto`，实际解析函数 `_$ProfileDtoFromJson` 由 `json_serializable` 在 `resume_models.g.dart` 生成。
  factory ProfileDto.fromJson(Map<String, dynamic> json) =>
      _$ProfileDtoFromJson(json);
}

/// 个人成长履历节点模型，字段结构与后端 `ResumeContracts.ExperienceDto` 及表 `t_experience` 一一对应。
///
/// 【调用链路】在 `PortfolioShellView` 的 Stage 2 履历时间线中展示，每条节点的 `cameraPreset` 会通知左侧 3D 舞台切换特写视角。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为履历节点生成不可变实现类 `_ExperienceDto`、值相等比较和 `copyWith`。
@freezed
abstract class ExperienceDto with _$ExperienceDto {
  const factory ExperienceDto({
    required int id,
    required String period,
    required String organization,
    required String role,
    // 【注解】@Default('work')（来自 `package:freezed_annotation`）：当后端没有指定图标代号时默认使用 `'work'`，
    //   保证前端时间线图标选择器一定能匹配到合法图标。
    @Default('work') String icon,
    // 【注解】@Default(<String>[])（来自 `package:freezed_annotation`）：当该段经历没有亮点条目时默认给一个空列表，
    //   方便界面直接用 `for` 循环渲染而不需要先判空。
    @Default(<String>[]) List<String> highlights,
    // 【注解】@JsonKey(name: 'camera_preset')（来自 `package:json_annotation`）：把后端 JSON 里的 `camera_preset`
    //   对应到 Dart 字段 `cameraPreset`，用来告诉 3D 舞台该把镜头移向哪个方位。
    @JsonKey(name: 'camera_preset')
    // 【注解】@Default('closeup_left')（来自 `package:freezed_annotation`）：如果后端未填写机位预设，默认使用左侧特写视角。
    @Default('closeup_left')
    String cameraPreset,
    // 【注解】@JsonKey(name: 'display_order') 与 @Default(0)：把后端排序字段 `display_order` 对应到 `displayOrder`，
    //   缺省为 0，前端 `LoadResumeOverviewUseCase` 会按这个数字从小到大排列履历。
    @JsonKey(name: 'display_order') @Default(0) int displayOrder,
  }) = _ExperienceDto;

  factory ExperienceDto.fromJson(Map<String, dynamic> json) =>
      _$ExperienceDtoFromJson(json);
}

/// 单项技术技能模型，字段结构与后端 `ResumeContracts.SkillDto` 及表 `t_skill` 一一对应。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为技能模型生成不可变实现类 `_SkillDto` 与零反射 JSON 编解码方法。
@freezed
abstract class SkillDto with _$SkillDto {
  const factory SkillDto({
    required int id,
    required String category,
    required String name,
    required int proficiency,
    // 【注解】@Default('')（来自 `package:freezed_annotation`）：当某项技能没有填写补充说明或后端返回 `null` 时，
    //   自动填入空字符串，让技能卡片可以直接安全渲染文本。
    @Default('') String summary,
    // 【注解】@JsonKey(name: 'display_order') 与 @Default(0)：把后端排序字段 `display_order` 对应到 `displayOrder`，缺省为 0。
    @JsonKey(name: 'display_order') @Default(0) int displayOrder,
  }) = _SkillDto;

  factory SkillDto.fromJson(Map<String, dynamic> json) =>
      _$SkillDtoFromJson(json);
}

/// 按技能分类汇总后的单条统计数据，字段结构与后端 `ResumeContracts.SkillCategoryStatDto` 一一对应。
///
/// 【调用链路】后端在 `sp_svc_resume_jpa` 里用 JPQL `GROUP BY`、在 `sp_svc_resume_mybatis` 里用原生 SQL `GROUP BY` 计算，
/// 返回给前端后展示在 `SkillsSectionView` 顶部的统计摘要区。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为分类统计项生成不可变实现类 `_SkillCategoryStatDto` 与 JSON 解析方法。
@freezed
abstract class SkillCategoryStatDto with _$SkillCategoryStatDto {
  const factory SkillCategoryStatDto({
    required String category,
    // 【注解】@JsonKey(name: 'skill_count') 与 @Default(0)：把后端 JSON 里的 `skill_count` 对应到 `skillCount`，记录该分类下共有几项技能。
    @JsonKey(name: 'skill_count') @Default(0) int skillCount,
    // 【注解】@JsonKey(name: 'avg_proficiency') 与 @Default(0.0)：把后端 JSON 里的 `avg_proficiency` 对应到 `avgProficiency`，记录平均熟练度分数。
    @JsonKey(name: 'avg_proficiency') @Default(0.0) double avgProficiency,
    // 【注解】@JsonKey(name: 'max_proficiency') 与 @Default(0)：把后端 JSON 里的 `max_proficiency` 对应到 `maxProficiency`，记录该分类最高熟练度。
    @JsonKey(name: 'max_proficiency') @Default(0) int maxProficiency,
  }) = _SkillCategoryStatDto;

  factory SkillCategoryStatDto.fromJson(Map<String, dynamic> json) =>
      _$SkillCategoryStatDtoFromJson(json);
}

/// 简历全局统计报表模型，字段结构与后端 `GET /api/v1/resume/analytics` 返回的 `ResumeAnalyticsDto` 一一对应。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为全局统计报表生成不可变实现类 `_ResumeAnalyticsDto` 与 JSON 解析代码。
@freezed
abstract class ResumeAnalyticsDto with _$ResumeAnalyticsDto {
  const factory ResumeAnalyticsDto({
    // 【注解】@JsonKey(name: 'total_skills') 与 @Default(0)：把后端 JSON 里的 `total_skills` 对应到 `totalSkills`，记录全部技能总数。
    @JsonKey(name: 'total_skills') @Default(0) int totalSkills,
    // 【注解】@JsonKey(name: 'total_projects') 与 @Default(0)：把后端 JSON 里的 `total_projects` 对应到 `totalProjects`，记录全部作品总数。
    @JsonKey(name: 'total_projects') @Default(0) int totalProjects,
    // 【注解】@JsonKey(name: 'highlighted_projects') 与 @Default(0)：把后端 JSON 里的 `highlighted_projects` 对应到 `highlightedProjects`，记录精选作品数量。
    @JsonKey(name: 'highlighted_projects') @Default(0) int highlightedProjects,
    // 【注解】@JsonKey(name: 'category_stats')（来自 `package:json_annotation`）：把后端 JSON 数组 `category_stats` 对应到 `categoryStats`。
    @JsonKey(name: 'category_stats')
    // 【注解】@Default(<SkillCategoryStatDto>[])（来自 `package:freezed_annotation`）：当统计列表为空或缺失时默认使用空列表，防止界面遍历报空。
    @Default(<SkillCategoryStatDto>[])
    List<SkillCategoryStatDto> categoryStats,
  }) = _ResumeAnalyticsDto;

  factory ResumeAnalyticsDto.fromJson(Map<String, dynamic> json) =>
      _$ResumeAnalyticsDtoFromJson(json);
}

/// 精选作品集项目模型，字段结构与后端 `ResumeContracts.ProjectDto` 及表 `t_project` 一一对应。
///
/// 【调用链路】在 `ProjectsSectionView` 展示列表与悬停封面；用户点击某一行后，路由携带本类的 `slug` 跳转到 `/projects/:slug` 详情页。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为作品集项目生成不可变实现类 `_ProjectDto`、按值比较和 JSON 编解码方法。
@freezed
abstract class ProjectDto with _$ProjectDto {
  const factory ProjectDto({
    required int id,
    required String slug,
    required String title,
    // 【注解】@Default('')（来自 `package:freezed_annotation`）：当项目没有填写副标题或后端返回 `null` 时默认给空字符串，确保列表和详情页安全展示。
    @Default('') String subtitle,
    // 【注解】@Default('全栈架构')（来自 `package:freezed_annotation`）：当后端未指定项目所属分类时默认归为 `'全栈架构'`，防止界面分类徽章显示空白。
    @Default('全栈架构') String category,
    required String summary,
    // 【注解】@Default('')（来自 `package:freezed_annotation`）：当项目暂未填写详细正文时默认给空字符串，保证详情页正文区域不报错。
    @Default('') String content,
    // 【注解】@JsonKey(name: 'cover_url')（来自 `package:json_annotation`）：把后端 JSON 里的 `cover_url` 对应到 `coverUrl`，预留给自定义封面图地址。
    @JsonKey(name: 'cover_url') String? coverUrl,
    // 【注解】@JsonKey(name: 'tech_stack') 与 @Default(<String>[])：把后端技术标签数组 `tech_stack` 对应到 `techStack`，缺省为空列表。
    @JsonKey(name: 'tech_stack') @Default(<String>[]) List<String> techStack,
    // 【注解】@JsonKey(name: 'repo_url')（来自 `package:json_annotation`）：把后端源码仓库地址 `repo_url` 对应到 `repoUrl`。
    @JsonKey(name: 'repo_url') String? repoUrl,
    // 【注解】@JsonKey(name: 'demo_url')（来自 `package:json_annotation`）：把后端线上演示地址 `demo_url` 对应到 `demoUrl`。
    @JsonKey(name: 'demo_url') String? demoUrl,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记该项目是否属于首页重点推荐作品，后端未传时默认为 `false`。
    @Default(false) bool highlight,
    // 【注解】@JsonKey(name: 'display_order') 与 @Default(0)：把后端排序权重 `display_order` 对应到 `displayOrder`，缺省为 0。
    @JsonKey(name: 'display_order') @Default(0) int displayOrder,
  }) = _ProjectDto;

  factory ProjectDto.fromJson(Map<String, dynamic> json) =>
      _$ProjectDtoFromJson(json);
}

/// 首屏简历打包数据模型，字段结构与后端 `GET /api/v1/resume/bundle` 返回的 `ResumeBundleDto` 一一对应。
///
/// 【作用与原理】把个人名片、履历列表、技能列表和项目列表合并成一次 HTTP 请求一起拉回前端，
/// 避免网页刚打开时连续发 4 次零散请求拖慢首屏出现速度。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为首屏聚合包生成不可变实现类 `_ResumeBundleDto`，供状态层和 `LoadResumeOverviewUseCase` 传递使用。
@freezed
abstract class ResumeBundleDto with _$ResumeBundleDto {
  const factory ResumeBundleDto({
    required ProfileDto profile,
    // 【注解】@Default(<ExperienceDto>[])（来自 `package:freezed_annotation`）：当履历数组缺失时默认给空列表，保证时间线组件安全遍历。
    @Default(<ExperienceDto>[]) List<ExperienceDto> experiences,
    // 【注解】@Default(<SkillDto>[])（来自 `package:freezed_annotation`）：当技能数组缺失时默认给空列表，保证技能矩阵和筛选用例安全遍历。
    @Default(<SkillDto>[]) List<SkillDto> skills,
    // 【注解】@Default(<ProjectDto>[])（来自 `package:freezed_annotation`）：当项目数组缺失时默认给空列表，保证作品集列表安全遍历。
    @Default(<ProjectDto>[]) List<ProjectDto> projects,
  }) = _ResumeBundleDto;

  factory ResumeBundleDto.fromJson(Map<String, dynamic> json) =>
      _$ResumeBundleDtoFromJson(json);
}

// 【分区】二、访客留言与项目点赞领域模型（对应后端 `sp_svc_visitor_jpa` 8082 / `sp_svc_visitor_mybatis` 8182）

/// 访客留言或面试邀约展示模型，字段结构与后端 `ResumeContracts.VisitorMessageDto` 及表 `t_visitor_message` 一一对应。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为访客留言记录生成不可变实现类 `_VisitorMessageDto`，并自动解析 ISO-8601 时间字符串。
@freezed
abstract class VisitorMessageDto with _$VisitorMessageDto {
  const factory VisitorMessageDto({
    required int id,
    // 【注解】@JsonKey(name: 'visitor_name')（来自 `package:json_annotation`）：把后端 JSON 里的 `visitor_name` 对应到 Dart 驼峰属性 `visitorName`。
    @JsonKey(name: 'visitor_name') required String visitorName,
    String? company,
    String? role,
    String? contact,
    // 【注解】@JsonKey(name: 'message_type') 与 @Default('GUESTBOOK')：把后端消息类型 `message_type` 对应到 `messageType`，缺省归为普通公开留言。
    @JsonKey(name: 'message_type') @Default('GUESTBOOK') String messageType,
    required String content,
    // 【注解】@Default(true)（来自 `package:freezed_annotation`）：标记这条留言是否已审核通过可以公开显示，后端缺省不传时默认按已审核处理。
    @Default(true) bool approved,
    // 【注解】@JsonKey(name: 'created_at')（来自 `package:json_annotation`）：把后端 ISO-8601 时间字符串 `created_at` 自动解析进 `DateTime? createdAt`。
    @JsonKey(name: 'created_at') DateTime? createdAt,
  }) = _VisitorMessageDto;

  factory VisitorMessageDto.fromJson(Map<String, dynamic> json) =>
      _$VisitorMessageDtoFromJson(json);
}

/// 访客提交留言或面试邀约的请求体模型，经 `POST /api/v1/visitor/messages` 发给后端进行参数校验并写入数据库。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为表单提交入参生成不可变实现类与 `toJson()` 方法，供 `SubmitVisitorInquiryUseCase` 构造后发送。
@freezed
abstract class SubmitVisitorMessageRequest with _$SubmitVisitorMessageRequest {
  const factory SubmitVisitorMessageRequest({
    // 【注解】@JsonKey(name: 'visitor_name')（来自 `package:json_annotation`）：转成 JSON 时输出蛇形键名 `visitor_name`，匹配后端接收格式。
    @JsonKey(name: 'visitor_name') required String visitorName,
    String? company,
    String? role,
    String? contact,
    // 【注解】@JsonKey(name: 'message_type')（来自 `package:json_annotation`）：转成 JSON 时输出 `message_type`，区分普通留言还是面试邀约。
    @JsonKey(name: 'message_type')
    // 【注解】@Default('INTERVIEW_INVITE')（来自 `package:freezed_annotation`）：未显式指定类型时默认当作面试邀约提交。
    @Default('INTERVIEW_INVITE')
    String messageType,
    required String content,
  }) = _SubmitVisitorMessageRequest;

  factory SubmitVisitorMessageRequest.fromJson(Map<String, dynamic> json) =>
      _$SubmitVisitorMessageRequestFromJson(json);
}

/// 单个项目的点赞数与浏览量统计模型，字段结构与后端 `ResumeContracts.ProjectLikeStatsDto` 及表 `t_project_stats` 一一对应。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为项目统计模型生成不可变实现类与 `copyWith`，方便 `ToggleProjectLikeUseCase` 计算本地先加一的乐观数值。
@freezed
abstract class ProjectLikeStatsDto with _$ProjectLikeStatsDto {
  const factory ProjectLikeStatsDto({
    // 【注解】@JsonKey(name: 'project_slug')（来自 `package:json_annotation`）：把后端项目路由标识 `project_slug` 对应到 `projectSlug`。
    @JsonKey(name: 'project_slug') required String projectSlug,
    // 【注解】@JsonKey(name: 'like_count') 与 @Default(0)：把后端累计点赞数 `like_count` 对应到 `likeCount`，缺省为 0。
    @JsonKey(name: 'like_count') @Default(0) int likeCount,
    // 【注解】@JsonKey(name: 'view_count') 与 @Default(0)：把后端累计浏览数 `view_count` 对应到 `viewCount`，缺省为 0。
    @JsonKey(name: 'view_count') @Default(0) int viewCount,
  }) = _ProjectLikeStatsDto;

  factory ProjectLikeStatsDto.fromJson(Map<String, dynamic> json) =>
      _$ProjectLikeStatsDtoFromJson(json);
}

// 【分区】三、AI 数字分身领域模型（对应后端 `sp_svc_twin_r4j` 8083 / `sp_svc_twin_vt` 8183）

/// AI 数字分身单轮回答模型，字段结构与后端 `ResumeContracts.TwinChatResponseDto` 一一对应。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为 AI 回复结果生成不可变实现类 `_TwinChatResponseDto`，方便展示本次调用了哪些工具以及是否走了降级路径。
@freezed
abstract class TwinChatResponseDto with _$TwinChatResponseDto {
  const factory TwinChatResponseDto({
    required String answer,
    // 【注解】@JsonKey(name: 'tools_used') 与 @Default(<String>[])：把后端触发的 Spring AI 工具名数组 `tools_used` 对应到 `toolsUsed`，缺省为空列表。
    @JsonKey(name: 'tools_used') @Default(<String>[]) List<String> toolsUsed,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标识本次回答是否走过断路器降级或本地规则回复，默认 `false`。
    @Default(false) bool degraded,
  }) = _TwinChatResponseDto;

  factory TwinChatResponseDto.fromJson(Map<String, dynamic> json) =>
      _$TwinChatResponseDtoFromJson(json);
}
