// =============================================================================
// 【文件定位】前端全部业务数据传输模型（da_pkg_common/lib/src/model/resume_models.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 数据模型（model/）。
// - 【作用与原理】
//   使用 Freezed 3.x + json_serializable 定义前端与后端模块化单体 3 个 REST 业务域之间交换的全部
//   11 个不可变数据类（个人名片、履历、技能、技能统计、全局报表、项目、首屏简历包、访客留言、
//   提交留言请求、项目统计、AI 回答）。全部字段名与类型与后端
//   ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java
//   输出的 JSON 蛇形契约严格对齐。
// - 【对比学习】
//   后端用 Java 25 record 一次获得不可变性 + equals/hashCode/toString；
//   前端用 Dart 的 @freezed 编译期代码生成获得同等不可变性与按值比较，并额外获得 copyWith(...)
//   局部复制能力（便于在 Bloc / Cubit / Riverpod 中无副作用地更新局部状态）。
// - 【多对多关联文件】
//   * 对应后端契约：ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java；
//   * 远程反序列化方：da_pkg_common/lib/src/client/flsp_api_client.dart；
//   * 本地离线数据源：da_pkg_common/lib/src/local/demo_resume_data.dart；
//   * 编译期生成文件（严禁手改）：同目录 resume_models.freezed.dart 与 resume_models.g.dart；
//   * 下游消费方：三大仓储、fl_pkg_widget 视图层以及 fl_app_client_{bloc,cubit,riverpod} 全部用例与状态层。
// =============================================================================

// 【作用与原理】文件级分析器忽略指令：告诉 Dart Analyzer 不要对写在 Freezed 工厂构造器形参上的
// @JsonKey 发出 invalid_annotation_target 告警——因为 @JsonKey 原本声明只允许贴在字段或 getter 上，
// 而 Freezed 会在编译期把工厂参数上的 @JsonKey 原样搬运到 resume_models.freezed.dart 的真实字段上。
// 【规则级别】《框架强制》在 Freezed 工厂构造器参数里写 @JsonKey 时官方要求添加本指令。
// ignore_for_file: invalid_annotation_target

// 导入 Freezed 3 与 json_annotation 合并导出包（freezed_annotation 内部已重新导出 @JsonKey）
import 'package:freezed_annotation/freezed_annotation.dart';

// 【分区】编译期双代码生成器产物声明
// 【作用与原理】本文件同时接入两个代码生成器并经 part 指令合并为同一库单元：
//   1. resume_models.freezed.dart（freezed 生成）：提供不可变私有实现类（如 _ProfileDto）、copyWith、==、hashCode 与 toString；
//   2. resume_models.g.dart（json_serializable 生成）：提供零反射的 _$*FromJson / _$*ToJson 编解码函数。
// 【规则级别】《框架强制》严禁手改这两个生成文件；修改字段后在 da_pkg_common/ 目录执行 dart run build_runner build。
part 'resume_models.freezed.dart';
part 'resume_models.g.dart';

// 【分区】一、简历与作品集领域模型（对应后端 sp_svc_resume_mybatis / sp_svc_resume_jpa）

/// 个人名片与 3D 形象路径模型，字段与后端 `ResumeContracts.ProfileDto` 及 `resume.t_profile` 一一对应。
// 【注解】@freezed（来自 package:freezed_annotation）：
//   - 实际效果：触发 Freezed 3 生成不可变实现类 _ProfileDto、值语义 ==/hashCode、深度 copyWith 与 toJson 桥接。
//   - 等效写法：手写全 final 字段类 + 手写 ==/hashCode/copyWith + 类上贴 @JsonSerializable()；
//     或用 @Freezed(copyWith: true, equal: true) 显式定制开关（@freezed 即其默认常量实例）。
//   - 选择原因：11 个 DTO 若全部手写 ==/hashCode/copyWith 代码冗长且新增字段极易漏改。
// 【规则级别】《框架强制》Freezed 3 要求单构造器数据类声明为 `abstract class 类名 with _$类名`。
@freezed
abstract class ProfileDto with _$ProfileDto {
  /// 构造不可变个人名片实例（`const factory` 转发给生成类 `_ProfileDto`，允许 `DemoResumeData.profile` 编译期常量化）。
  const factory ProfileDto({
    // 形参 id：数据库主键编号（来自 resume.t_profile.id）
    required int id,
    // 【注解】@JsonKey(name: 'full_name')（来自 package:json_annotation）：
    //   - 实际效果：把后端蛇形 JSON 键 'full_name' 双向映射到 Dart 驼峰字段 fullName。
    //   - 等效写法：在 build.yaml 或 @JsonSerializable(fieldRename: FieldRename.snake) 全局开启蛇形转换。
    //   - 选择原因：在每个字段旁显式标明 JSON 键名，对照后端 ResumeContracts.java 核查字段时无需查全局配置。
    // 形参 fullName：候选人显示姓名（来自 JSON full_name）
    @JsonKey(name: 'full_name') required String fullName,
    // 形参 headline：一句核心职业定位标题（来自 JSON headline）
    required String headline,
    // 【注解】@Default('')（来自 package:freezed_annotation）：
    //   - 实际效果：同时为构造器参数和 JSON 反序列化提供默认值 ''，当后端省略或传 null 时自动兜底，避免 UI 空指针。
    //   - 等效写法：手工改为 String? 可空类型并在每个展示组件写 bio ?? ''。
    //   - 选择原因：在反序列化入口一次性收口空值，让下游展示组件拿到保证非空的字符串。
    // 形参 bio：个人简介正文，后端缺失时默认空字符串
    @Default('') String bio,
    // 形参 location：常驻城市，后端缺失时默认空字符串
    @Default('') String location,
    // 形参 email：对外联系邮箱，后端缺失时默认空字符串
    @Default('') String email,
    // 形参 githubUrl：可选 GitHub 主页链接（映射自 JSON github_url），供导航栏外链按钮使用
    @JsonKey(name: 'github_url') String? githubUrl,
    // 形参 avatarModelUrl：可选 3D 模型或序列帧资产路径（映射自 JSON avatar_model_url）
    @JsonKey(name: 'avatar_model_url') String? avatarModelUrl,
    // 形参 openToWork：当前是否开放求职与面试邀约（映射自 JSON open_to_work，缺省为 true）
    @JsonKey(name: 'open_to_work') @Default(true) bool openToWork,
  }) = _ProfileDto;

  /// 将 JSON Map 反序列化为 [ProfileDto]（形参 [json] 为后端响应体中的名片对象 Map）。
  factory ProfileDto.fromJson(
    // 形参 json：来自后端 /api/v1/resume/profile 或 /bundle 的 JSON Map
    Map<String, dynamic> json,
  ) => _$ProfileDtoFromJson(json);
}

/// 个人成长履历节点模型，字段与后端 `ResumeContracts.ExperienceDto` 及 `resume.t_experience` 一一对应。
///
/// 【调用链路】在 `fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart` 的 Stage 2 居中时间线中渲染，
/// 每条节点的 `cameraPreset` 用于通知 `AvatarStage` 切换到对应 3D 特写机位。
// 【注解】@freezed（来自 package:freezed_annotation）：生成不可变实现类 _ExperienceDto、copyWith 与 JSON 编解码。
@freezed
abstract class ExperienceDto with _$ExperienceDto {
  /// 构造不可变成长履历节点实例。
  const factory ExperienceDto({
    // 形参 id：数据库主键编号（来自 resume.t_experience.id）
    required int id,
    // 形参 period：起止时间段文案（例如 '2024 - 至今'）
    required String period,
    // 形参 organization：所属院校或公司/团队名称
    required String organization,
    // 形参 role：担任职位或研究方向
    required String role,
    // 形参 icon：前端图标代号（如 'school' / 'cloud' / 'auto_awesome'，缺省为 'work'）
    @Default('work') String icon,
    // 形参 highlights：该阶段关键成果亮点列表（缺省为空列表，避免模板遍历判空）
    @Default(<String>[]) List<String> highlights,
    // 形参 cameraPreset：3D 舞台特写镜头预设（映射自 JSON camera_preset，缺省 'closeup_left'）
    @JsonKey(name: 'camera_preset')
    @Default('closeup_left')
    String cameraPreset,
    // 形参 displayOrder：前端展示排序权重（映射自 JSON display_order，数字越小越靠前，缺省 0）
    @JsonKey(name: 'display_order') @Default(0) int displayOrder,
  }) = _ExperienceDto;

  /// 将 JSON Map 反序列化为 [ExperienceDto]（形参 [json] 为后端返回的单条履历 JSON Map）。
  factory ExperienceDto.fromJson(
    // 形参 json：单条履历节点 JSON Map
    Map<String, dynamic> json,
  ) => _$ExperienceDtoFromJson(json);
}

/// 单项技术技能模型，字段与后端 `ResumeContracts.SkillDto` 及 `resume.t_skill` 一一对应。
// 【注解】@freezed（来自 package:freezed_annotation）：生成不可变实现类 _SkillDto 与零反射 JSON 编解码。
@freezed
abstract class SkillDto with _$SkillDto {
  /// 构造不可变单项技能实例。
  const factory SkillDto({
    // 形参 id：数据库主键编号（来自 resume.t_skill.id）
    required int id,
    // 形参 category：技能所属技术大类（如 'Java / Spring'、'Flutter / Dart'），供 FilterSkillsByCategoryUseCase 筛选
    required String category,
    // 形参 name：具体技能名称
    required String name,
    // 形参 proficiency：熟练度百分制分数（0-100），用于渲染技能进度条
    required int proficiency,
    // 形参 summary：技能实践要点简介（缺省为空字符串）
    @Default('') String summary,
    // 形参 displayOrder：展示排序权重（映射自 JSON display_order，缺省 0）
    @JsonKey(name: 'display_order') @Default(0) int displayOrder,
  }) = _SkillDto;

  /// 将 JSON Map 反序列化为 [SkillDto]（形参 [json] 为后端返回的单条技能 JSON Map）。
  factory SkillDto.fromJson(
    // 形参 json：单条技能记录 JSON Map
    Map<String, dynamic> json,
  ) => _$SkillDtoFromJson(json);
}

/// 按技能分类汇总后的单条统计数据，字段与后端 `ResumeContracts.SkillCategoryStatDto` 一一对应。
///
/// 【调用链路】后端在 `sp_svc_resume_jpa` 用 JPQL `GROUP BY`、在 `sp_svc_resume_mybatis` 用原生 SQL `GROUP BY` 聚合计算，
/// 前端在 `fl_pkg_widget/lib/src/views/skills_section_view.dart` 顶部统计卡片展示。
// 【注解】@freezed（来自 package:freezed_annotation）：生成不可变实现类 _SkillCategoryStatDto 与 JSON 编解码。
@freezed
abstract class SkillCategoryStatDto with _$SkillCategoryStatDto {
  /// 构造不可变技能分类统计项实例。
  const factory SkillCategoryStatDto({
    // 形参 category：技能分类名
    required String category,
    // 形参 skillCount：该分类下的技能条目总数（映射自 JSON skill_count，缺省 0）
    @JsonKey(name: 'skill_count') @Default(0) int skillCount,
    // 形参 avgProficiency：该分类的平均熟练度分值（映射自 JSON avg_proficiency，缺省 0.0）
    @JsonKey(name: 'avg_proficiency') @Default(0.0) double avgProficiency,
    // 形参 maxProficiency：该分类的最高熟练度分值（映射自 JSON max_proficiency，缺省 0）
    @JsonKey(name: 'max_proficiency') @Default(0) int maxProficiency,
  }) = _SkillCategoryStatDto;

  /// 将 JSON Map 反序列化为 [SkillCategoryStatDto]（形参 [json] 为单条分组统计 JSON Map）。
  factory SkillCategoryStatDto.fromJson(
    // 形参 json：单条分类统计 JSON Map
    Map<String, dynamic> json,
  ) => _$SkillCategoryStatDtoFromJson(json);
}

/// 简历全局统计报表模型，字段与后端 `GET /api/v1/resume/analytics` 返回的 `ResumeAnalyticsDto` 一一对应。
// 【注解】@freezed（来自 package:freezed_annotation）：生成不可变实现类 _ResumeAnalyticsDto 与 JSON 编解码。
@freezed
abstract class ResumeAnalyticsDto with _$ResumeAnalyticsDto {
  /// 构造不可变简历统计报表实例。
  const factory ResumeAnalyticsDto({
    // 形参 totalSkills：全部技能条目总数（映射自 JSON total_skills，缺省 0）
    @JsonKey(name: 'total_skills') @Default(0) int totalSkills,
    // 形参 totalProjects：全部作品集项目总数（映射自 JSON total_projects，缺省 0）
    @JsonKey(name: 'total_projects') @Default(0) int totalProjects,
    // 形参 highlightedProjects：首页精选项目总数（映射自 JSON highlighted_projects，缺省 0）
    @JsonKey(name: 'highlighted_projects') @Default(0) int highlightedProjects,
    // 形参 categoryStats：各技能分类的聚合统计数组（映射自 JSON category_stats，缺省空列表）
    @JsonKey(name: 'category_stats')
    @Default(<SkillCategoryStatDto>[])
    List<SkillCategoryStatDto> categoryStats,
  }) = _ResumeAnalyticsDto;

  /// 将 JSON Map 反序列化为 [ResumeAnalyticsDto]（形参 [json] 为 `/api/v1/resume/analytics` 返回体）。
  factory ResumeAnalyticsDto.fromJson(
    // 形参 json：简历统计报表 JSON Map
    Map<String, dynamic> json,
  ) => _$ResumeAnalyticsDtoFromJson(json);
}

/// 精选作品集项目模型，字段与后端 `ResumeContracts.ProjectDto` 及 `resume.t_project` 一一对应。
///
/// 【调用链路】在 `fl_pkg_widget/lib/src/views/projects_section_view.dart` 展示作品列表，
/// 点击某一项后以本类的 `slug` 触发右侧局域路由 `/projects/:slug` 渲染 `ScopedProjectDetailView`。
// 【注解】@freezed（来自 package:freezed_annotation）：生成不可变实现类 _ProjectDto 与 JSON 编解码。
@freezed
abstract class ProjectDto with _$ProjectDto {
  /// 构造不可变作品集项目实例。
  const factory ProjectDto({
    // 形参 id：数据库主键编号（来自 resume.t_project.id）
    required int id,
    // 形参 slug：URL 安全唯一项目标识（同时作为点赞统计表关联键和详情路由参数）
    required String slug,
    // 形参 title：项目主标题
    required String title,
    // 形参 subtitle：可选副标题（缺省为空字符串）
    @Default('') String subtitle,
    // 形参 category：项目所属领域分类（缺省归类为 '全栈架构'）
    @Default('全栈架构') String category,
    // 形参 summary：列表卡片用一句话核心简介
    required String summary,
    // 形参 content：详情页详细介绍长正文（缺省为空字符串）
    @Default('') String content,
    // 形参 coverUrl：可选封面图片链接（映射自 JSON cover_url）
    @JsonKey(name: 'cover_url') String? coverUrl,
    // 形参 techStack：技术栈标签数组（映射自 JSON tech_stack，缺省为空列表）
    @JsonKey(name: 'tech_stack') @Default(<String>[]) List<String> techStack,
    // 形参 repoUrl：可选源码仓库地址（映射自 JSON repo_url）
    @JsonKey(name: 'repo_url') String? repoUrl,
    // 形参 demoUrl：可选在线演示地址（映射自 JSON demo_url）
    @JsonKey(name: 'demo_url') String? demoUrl,
    // 形参 highlight：是否属于首页精选推荐项目（缺省 false）
    @Default(false) bool highlight,
    // 形参 displayOrder：展示排序权重（映射自 JSON display_order，缺省 0）
    @JsonKey(name: 'display_order') @Default(0) int displayOrder,
  }) = _ProjectDto;

  /// 将 JSON Map 反序列化为 [ProjectDto]（形参 [json] 为单条作品集项目 JSON Map）。
  factory ProjectDto.fromJson(
    // 形参 json：单条项目记录 JSON Map
    Map<String, dynamic> json,
  ) => _$ProjectDtoFromJson(json);
}

/// 首屏简历聚合数据包模型，字段与后端 `GET /api/v1/resume/bundle` 返回的 `ResumeBundleDto` 一一对应。
///
/// 【作用与原理】将个人名片、履历、技能和项目 4 类首屏数据合并在一次 HTTP 往返中返回，
/// 避免网页初始化时发出 4 个串行/零散请求增加首屏延迟。
// 【注解】@freezed（来自 package:freezed_annotation）：生成不可变实现类 _ResumeBundleDto 与 JSON 编解码。
@freezed
abstract class ResumeBundleDto with _$ResumeBundleDto {
  /// 构造不可变首屏简历聚合数据包实例。
  const factory ResumeBundleDto({
    // 形参 profile：个人名片快照（必填）
    required ProfileDto profile,
    // 形参 experiences：成长履历节点列表（缺省为空列表）
    @Default(<ExperienceDto>[]) List<ExperienceDto> experiences,
    // 形参 skills：技能条目列表（缺省为空列表）
    @Default(<SkillDto>[]) List<SkillDto> skills,
    // 形参 projects：作品集项目列表（缺省为空列表）
    @Default(<ProjectDto>[]) List<ProjectDto> projects,
  }) = _ResumeBundleDto;

  /// 将 JSON Map 反序列化为 [ResumeBundleDto]（形参 [json] 为 `/api/v1/resume/bundle` 返回体）。
  factory ResumeBundleDto.fromJson(
    // 形参 json：首屏简历聚合包 JSON Map
    Map<String, dynamic> json,
  ) => _$ResumeBundleDtoFromJson(json);
}

// 【分区】二、访客留言与项目点赞领域模型（对应后端 sp_svc_visitor_mybatis / sp_svc_visitor_jpa）

/// 访客留言或面试邀约展示模型，字段与后端 `ResumeContracts.VisitorMessageDto` 及 `visitor.t_visitor_message` 一一对应。
// 【注解】@freezed（来自 package:freezed_annotation）：生成不可变实现类 _VisitorMessageDto 并自动解析 ISO-8601 时间戳。
@freezed
abstract class VisitorMessageDto with _$VisitorMessageDto {
  /// 构造不可变访客留言展示实例。
  const factory VisitorMessageDto({
    // 形参 id：留言主键编号（后端数据库生成，离线演示模式下由 VisitorRepository 用毫秒时间戳生成）
    required int id,
    // 形参 visitorName：访客姓名或称呼（映射自 JSON visitor_name）
    @JsonKey(name: 'visitor_name') required String visitorName,
    // 形参 company：可选访客所属公司或组织名
    String? company,
    // 形参 role：可选访客职位或头衔
    String? role,
    // 形参 contact：可选联系方式（邮箱或社交账号）
    String? contact,
    // 形参 messageType：消息类型（'GUESTBOOK' 普通留言 或 'INTERVIEW_INVITE' 面试邀约，映射自 message_type，缺省 'GUESTBOOK'）
    @JsonKey(name: 'message_type') @Default('GUESTBOOK') String messageType,
    // 形参 content：访客留言正文内容
    required String content,
    // 形参 approved：是否已通过后台审核可公开展示（缺省为 true）
    @Default(true) bool approved,
    // 形参 createdAt：留言提交 UTC 时间（映射自 JSON ISO-8601 字符串 created_at）
    @JsonKey(name: 'created_at') DateTime? createdAt,
  }) = _VisitorMessageDto;

  /// 将 JSON Map 反序列化为 [VisitorMessageDto]（形参 [json] 为单条访客留言 JSON Map）。
  factory VisitorMessageDto.fromJson(
    // 形参 json：单条访客留言 JSON Map
    Map<String, dynamic> json,
  ) => _$VisitorMessageDtoFromJson(json);
}

/// 访客提交留言或面试邀约的请求体模型，经 `POST /api/v1/visitor/messages` 发送至后端做校验并入库。
// 【注解】@freezed（来自 package:freezed_annotation）：生成不可变请求对象与 toJson()，供 SubmitVisitorInquiryUseCase 组装提交。
@freezed
abstract class SubmitVisitorMessageRequest with _$SubmitVisitorMessageRequest {
  /// 构造不可变提交留言请求载荷。
  const factory SubmitVisitorMessageRequest({
    // 形参 visitorName：必填访客姓名（序列化为 JSON 键 visitor_name）
    @JsonKey(name: 'visitor_name') required String visitorName,
    // 形参 company：可选公司名称
    String? company,
    // 形参 role：可选职位名称
    String? role,
    // 形参 contact：可选联系方式
    String? contact,
    // 形参 messageType：提交消息类型（序列化为 message_type，未指定时默认 'INTERVIEW_INVITE'）
    @JsonKey(name: 'message_type')
    @Default('INTERVIEW_INVITE')
    String messageType,
    // 形参 content：必填留言或面试邀约正文
    required String content,
  }) = _SubmitVisitorMessageRequest;

  /// 将 JSON Map 反序列化为 [SubmitVisitorMessageRequest]（形参 [json] 为待解析的提交载荷 Map）。
  factory SubmitVisitorMessageRequest.fromJson(
    // 形参 json：访客提交载荷 JSON Map
    Map<String, dynamic> json,
  ) => _$SubmitVisitorMessageRequestFromJson(json);
}

/// 单个项目的点赞数与浏览量统计模型，字段与后端 `ResumeContracts.ProjectLikeStatsDto` 及 `visitor.t_project_stats` 一一对应。
// 【注解】@freezed（来自 package:freezed_annotation）：生成不可变统计类与 copyWith，便于 ToggleProjectLikeUseCase 先做乐观加一。
@freezed
abstract class ProjectLikeStatsDto with _$ProjectLikeStatsDto {
  /// 构造不可变项目点赞与浏览统计实例。
  const factory ProjectLikeStatsDto({
    // 形参 projectSlug：关联的项目路由 slug（映射自 JSON project_slug）
    @JsonKey(name: 'project_slug') required String projectSlug,
    // 形参 likeCount：累计获赞次数（映射自 JSON like_count，缺省 0）
    @JsonKey(name: 'like_count') @Default(0) int likeCount,
    // 形参 viewCount：累计浏览次数（映射自 JSON view_count，缺省 0）
    @JsonKey(name: 'view_count') @Default(0) int viewCount,
  }) = _ProjectLikeStatsDto;

  /// 将 JSON Map 反序列化为 [ProjectLikeStatsDto]（形参 [json] 为单条项目统计 JSON Map）。
  factory ProjectLikeStatsDto.fromJson(
    // 形参 json：单条项目统计 JSON Map
    Map<String, dynamic> json,
  ) => _$ProjectLikeStatsDtoFromJson(json);
}

// 【分区】三、AI 数字分身领域模型（对应后端 sp_svc_twin_vt / sp_svc_twin_r4j）

/// AI 数字分身单轮回答模型，字段与后端 `ResumeContracts.TwinChatResponseDto` 一一对应。
// 【注解】@freezed（来自 package:freezed_annotation）：生成不可变 AI 回答类，便于展示调用过的工具徽标与降级状态。
@freezed
abstract class TwinChatResponseDto with _$TwinChatResponseDto {
  /// 构造不可变 AI 单轮回答实例。
  const factory TwinChatResponseDto({
    // 形参 answer：后端 AI 数字分身生成的中文回答正文
    required String answer,
    // 形参 toolsUsed：本轮回答中后端触发的工具名称列表（映射自 JSON tools_used，缺省空列表）
    @JsonKey(name: 'tools_used') @Default(<String>[]) List<String> toolsUsed,
    // 形参 degraded：是否走过断路器降级或规则兜底分支（缺省 false）
    @Default(false) bool degraded,
  }) = _TwinChatResponseDto;

  /// 将 JSON Map 反序列化为 [TwinChatResponseDto]（形参 [json] 为 `/api/v1/twin/chat` 返回体）。
  factory TwinChatResponseDto.fromJson(
    // 形参 json：AI 问答响应 JSON Map
    Map<String, dynamic> json,
  ) => _$TwinChatResponseDtoFromJson(json);
}
