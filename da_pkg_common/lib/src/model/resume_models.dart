// =============================================================================
// 【L1 文件定位】全栈共享不可变 DTO 契约中心（Freezed 3.0 —— 1:1 镜像后端 `ResumeContracts.java`）
// -----------------------------------------------------------------------------
// - 职责：将后端 `sp_svc_resume`（JPA + MyBatis 双持久层）、`sp_svc_visitor`（访客/点赞）、
//   `sp_svc_twin`（AI 数字分身）的全部 REST JSON 契约映射为编译期类型安全、值相等、深不可变、
//   支持 `copyWith` 与零反射 JSON 序列化的 Dart 模型（对标 Java 25 `record`）。
// - 上下游联动：
//   * 后端源头：`ja_lib_common/.../ResumeContracts.java`（Jackson `@JsonProperty` 蛇形字段）；
//   * 网络解码方：`FlspApiClient`；
//   * 离线降级方：`DemoResumeData`（借助 `const factory` 在编译期零分配实例化）；
//   * UI / 状态消费方：`fl_pkg_widget`（`ResumeTimelineOverlay`）与 `fl_app_client` 全量 Bloc/Cubit。
// =============================================================================

// 【静态分析指令说明】屏蔽 Dart Analyzer 对写在 Freezed `const factory` 形参上的 `@JsonKey` 报出的告警。
// 【原理】`@JsonKey` 元注解声明的合法目标不含普通构造器形参，但 Freezed 代码生成器会在编译期把这些注解
//         精准搬运到 `resume_models.freezed.dart` 私有实现类的真实字段上，再交由 `json_serializable` 消费。
// 【性质】[Freezed + json_serializable 官方强制规避写法]
// ignore_for_file: invalid_annotation_target

import 'package:freezed_annotation/freezed_annotation.dart';

// =============================================================================
// 【L4 代码生成产物边界说明 · 双生成器协作链（Freezed -> json_serializable）】
// - `part 'resume_models.freezed.dart';`：由 `freezed` 3.x 生成，产出不可变私有实现类（如 `_ProfileDto`）、
//   混入接口 `_$ProfileDto`、`copyWith(...)`、按值比较的 `==` / `hashCode` 以及可读 `toString()`；
// - `part 'resume_models.g.dart';`：由 `json_serializable` 扫描 `fromJson` 工厂后生成，产出零反射的
//   `_$ProfileDtoFromJson` / `_$ProfileDtoToJson`，满足 Flutter Web / Wasm 严苛的 Tree-Shaking 要求；
// - 维护红线：[build_runner 强制] 严禁手改 `*.freezed.dart` 或 `*.g.dart`；修改字段后在 `da_pkg_common/`
//   目录运行 `dart run build_runner build --delete-conflicting-outputs` 重新生成即可。
// =============================================================================
part 'resume_models.freezed.dart';
part 'resume_models.g.dart';

/// 个人名片与 3D 形象模型路径契约（镜像后端 Java `ResumeContracts.ProfileDto`，表 `t_profile`）。
// 【注解】@freezed（来自 `package:freezed_annotation`，Freezed 3.0 现代语法）：让代码生成器自动合成不可变实现类、
// 值相等判断、`copyWith` 拷贝与 JSON 序列化方法；Freezed 3 规定单构造器数据类必须写成 `abstract class Xxx with _$Xxx`。
@freezed
abstract class ProfileDto with _$ProfileDto {
  // 【作用】`const factory` 重定向构造器：允许在 `DemoResumeData` 中编译期常量实例化（零运行时堆分配）；
  //         右侧 `= _ProfileDto` 指向 `resume_models.freezed.dart` 中自动生成的私有不可变实现类。
  const factory ProfileDto({
    required int id,
    // 【注解】@JsonKey(name: 'full_name')（来自 `package:json_annotation`）：因为 Flutter Web/Wasm 禁用运行期反射，
    // 这里在编译期把后端 JSON 的蛇形键名 `full_name` 明确对应到 Dart 的驼峰字段 `fullName`。
    @JsonKey(name: 'full_name') required String fullName,
    required String headline,
    // 【注解】@Default('')（来自 `package:freezed_annotation`）：当后端接口未返回个人简介或值为 `null` 时，
    // 自动把 `bio` 兜底成空字符串，避免前端渲染个人名片时因为判空遗漏而报错。
    @Default('') String bio,
    // 【注解】@Default('')（来自 `package:freezed_annotation`）：当后端未填写所在城市或返回 `null` 时自动兜底为空字符串，让前端名片区可以直接安全展示。
    @Default('') String location,
    // 【注解】@Default('')（来自 `package:freezed_annotation`）：当后端未配置联系邮箱或返回 `null` 时自动兜底为空字符串，省去视图层反复判空的样板代码。
    @Default('') String email,
    // 【注解】@JsonKey(name: 'github_url')：把后端 JSON 里的蛇形键名 `github_url` 对应到 Dart 驼峰字段 `githubUrl`，供顶部导航栏的源码外链按钮读取。
    @JsonKey(name: 'github_url') String? githubUrl,
    // 【注解】@JsonKey(name: 'avatar_model_url')：把后端返回的 3D 模型资产路径键 `avatar_model_url` 对应到 `avatarModelUrl`，方便后续接入远程 3D 形象。
    @JsonKey(name: 'avatar_model_url') String? avatarModelUrl,
    // 【注解】@JsonKey(name: 'open_to_work') + @Default(true)：把后端蛇形键 `open_to_work` 对应到求职状态开关，字段缺失时默认处于开放机会状态。
    @JsonKey(name: 'open_to_work') @Default(true) bool openToWork,
  }) = _ProfileDto;

  /// 反序列化工厂入口：触发 `json_serializable` 生成零反射 `_$ProfileDtoFromJson`。
  factory ProfileDto.fromJson(Map<String, dynamic> json) =>
      _$ProfileDtoFromJson(json);
}

/// 履历时间线节点（镜像 Java `ResumeContracts.ExperienceDto`，驱动 Stage 2 3D 环绕机位与右侧无卡片时间线）。
// 【注解】@freezed：为履历节点生成不可变实现类 `_ExperienceDto`、值相等与 `copyWith`。
@freezed
abstract class ExperienceDto with _$ExperienceDto {
  const factory ExperienceDto({
    required int id,
    required String period,
    required String organization,
    required String role,
    // 【注解】@Default('work')：图标名缺省时兜底为 `'work'`，避免前端图标映射分支落空。
    @Default('work') String icon,
    // 【注解】@Default(<String>[])：亮点条目列表缺省兜底为常量空列表，避免遍历时报空。
    @Default(<String>[]) List<String> highlights,
    // 【注解】@JsonKey(name: 'camera_preset')：映射后端 3D 机位预设键 `camera_preset` -> `cameraPreset`。
    @JsonKey(name: 'camera_preset')
    // 【注解】@Default('closeup_left')：未配置机位时默认切至左侧特写机位。
    @Default('closeup_left')
    String cameraPreset,
    // 【注解】@JsonKey(name: 'display_order') + @Default(0)：映射排序权重 `display_order`，缺省为 0。
    @JsonKey(name: 'display_order') @Default(0) int displayOrder,
  }) = _ExperienceDto;

  factory ExperienceDto.fromJson(Map<String, dynamic> json) =>
      _$ExperienceDtoFromJson(json);
}

/// 技能矩阵条目（镜像 Java `ResumeContracts.SkillDto` —— 后端由 MyBatis 4.0.1 `SkillMapper` 独立管理 CRUD）。
// 【注解】@freezed：为技能模型生成不可变实现类 `_SkillDto` 与零反射序列化胶水。
@freezed
abstract class SkillDto with _$SkillDto {
  const factory SkillDto({
    required int id,
    required String category,
    required String name,
    required int proficiency,
    // 【注解】@Default('')（来自 `package:freezed_annotation`）：当某项技能没有填写补充简介或后端返回 `null` 时兜底为空字符串，避免技能列表项渲染判空报错。
    @Default('') String summary,
    // 【注解】@JsonKey(name: 'display_order') + @Default(0)：映射后端排序权重 `display_order`。
    @JsonKey(name: 'display_order') @Default(0) int displayOrder,
  }) = _SkillDto;

  factory SkillDto.fromJson(Map<String, dynamic> json) =>
      _$SkillDtoFromJson(json);
}

/// 按技能分类聚合的统计项（镜像 Java `ResumeContracts.SkillCategoryStatDto`，由后端 MyBatis `GROUP BY` 产出）。
// 【注解】@freezed：为技能分类聚合报表项生成不可变值对象 `_SkillCategoryStatDto`。
@freezed
abstract class SkillCategoryStatDto with _$SkillCategoryStatDto {
  const factory SkillCategoryStatDto({
    required String category,
    // 【注解】@JsonKey(name: 'skill_count') + @Default(0)：映射该分类技能总数 `skill_count`。
    @JsonKey(name: 'skill_count') @Default(0) int skillCount,
    // 【注解】@JsonKey(name: 'avg_proficiency') + @Default(0.0)：映射平均熟练度 `avg_proficiency`。
    @JsonKey(name: 'avg_proficiency') @Default(0.0) double avgProficiency,
    // 【注解】@JsonKey(name: 'max_proficiency') + @Default(0)：映射最高熟练度 `max_proficiency`。
    @JsonKey(name: 'max_proficiency') @Default(0) int maxProficiency,
  }) = _SkillCategoryStatDto;

  factory SkillCategoryStatDto.fromJson(Map<String, dynamic> json) =>
      _$SkillCategoryStatDtoFromJson(json);
}

/// 简历技能与项目全局聚合报表（镜像 Java `ResumeContracts.ResumeAnalyticsDto`，对应 `GET /api/v1/resume/analytics`）。
// 【注解】@freezed：为 MyBatis + JPA 联合统计报表生成不可变值对象 `_ResumeAnalyticsDto`。
@freezed
abstract class ResumeAnalyticsDto with _$ResumeAnalyticsDto {
  const factory ResumeAnalyticsDto({
    // 【注解】@JsonKey(name: 'total_skills') + @Default(0)：映射技能总条数 `total_skills`。
    @JsonKey(name: 'total_skills') @Default(0) int totalSkills,
    // 【注解】@JsonKey(name: 'total_projects') + @Default(0)：映射项目作品总数 `total_projects`。
    @JsonKey(name: 'total_projects') @Default(0) int totalProjects,
    // 【注解】@JsonKey(name: 'highlighted_projects') + @Default(0)：映射精选项目数 `highlighted_projects`。
    @JsonKey(name: 'highlighted_projects') @Default(0) int highlightedProjects,
    // 【注解】@JsonKey(name: 'category_stats')：映射分类聚合统计数组 `category_stats` -> `categoryStats`。
    @JsonKey(name: 'category_stats')
    // 【注解】@Default(<SkillCategoryStatDto>[])：分类统计缺省兜底为空列表。
    @Default(<SkillCategoryStatDto>[])
    List<SkillCategoryStatDto> categoryStats,
  }) = _ResumeAnalyticsDto;

  factory ResumeAnalyticsDto.fromJson(Map<String, dynamic> json) =>
      _$ResumeAnalyticsDtoFromJson(json);
}

/// 精选项目作品（镜像 Java `ResumeContracts.ProjectDto` —— 后端由 Spring Data JPA `ProjectRepository` 独立管理）。
// 【注解】@freezed：为作品集项目模型生成不可变实现类 `_ProjectDto`、值相等与 JSON 编解码。
@freezed
abstract class ProjectDto with _$ProjectDto {
  const factory ProjectDto({
    required int id,
    required String slug,
    required String title,
    // 【注解】@Default('')（来自 `package:freezed_annotation`）：当项目没有副标题或后端返回 `null` 时兜底为空字符串，让作品集列表和详情页都能直接安全展示。
    @Default('') String subtitle,
    // 【注解】@Default('全栈架构')（来自 `package:freezed_annotation`）：当后端未指定项目所属分类时自动兜底为 `'全栈架构'`，保证分类标签不会空白。
    @Default('全栈架构') String category,
    required String summary,
    // 【注解】@Default('')（来自 `package:freezed_annotation`）：当项目暂未撰写深度详情正文或字段缺失时兜底为空字符串，确保详情页正文区域不会报空。
    @Default('') String content,
    // 【注解】@JsonKey(name: 'cover_url')：映射封面图 URL `cover_url` -> `coverUrl`。
    @JsonKey(name: 'cover_url') String? coverUrl,
    // 【注解】@JsonKey(name: 'tech_stack') + @Default(<String>[])：映射技术栈标签数组 `tech_stack`。
    @JsonKey(name: 'tech_stack') @Default(<String>[]) List<String> techStack,
    // 【注解】@JsonKey(name: 'repo_url')：映射源码仓库链接 `repo_url` -> `repoUrl`。
    @JsonKey(name: 'repo_url') String? repoUrl,
    // 【注解】@JsonKey(name: 'demo_url')：映射线上演示地址 `demo_url` -> `demoUrl`。
    @JsonKey(name: 'demo_url') String? demoUrl,
    // 【注解】@Default(false)：是否为首页精选项目，缺省 false。
    @Default(false) bool highlight,
    // 【注解】@JsonKey(name: 'display_order') + @Default(0)：映射展示排序权重 `display_order`。
    @JsonKey(name: 'display_order') @Default(0) int displayOrder,
  }) = _ProjectDto;

  factory ProjectDto.fromJson(Map<String, dynamic> json) =>
      _$ProjectDtoFromJson(json);
}

/// 首屏简历全量聚合包（镜像 Java `ResumeContracts.ResumeBundleDto`，单次 RTT 拉回名片+履历+技能+项目）。
// 【注解】@freezed：为聚合包生成深层不可变对象 `_ResumeBundleDto`，直接作为 `ResumeBloc` 状态载体。
@freezed
abstract class ResumeBundleDto with _$ResumeBundleDto {
  const factory ResumeBundleDto({
    required ProfileDto profile,
    // 【注解】@Default(<ExperienceDto>[])：履历列表缺省兜底为空列表。
    @Default(<ExperienceDto>[]) List<ExperienceDto> experiences,
    // 【注解】@Default(<SkillDto>[])：技能列表缺省兜底为空列表。
    @Default(<SkillDto>[]) List<SkillDto> skills,
    // 【注解】@Default(<ProjectDto>[])：项目列表缺省兜底为空列表。
    @Default(<ProjectDto>[]) List<ProjectDto> projects,
  }) = _ResumeBundleDto;

  factory ResumeBundleDto.fromJson(Map<String, dynamic> json) =>
      _$ResumeBundleDtoFromJson(json);
}

/// 访客留言 / 面试邀约记录（镜像 Java `ResumeContracts.VisitorMessageDto`，对接 `sp_svc_visitor`）。
// 【注解】@freezed：为访客留言模型生成不可变实现类 `_VisitorMessageDto` 与 ISO-8601 时间解析。
@freezed
abstract class VisitorMessageDto with _$VisitorMessageDto {
  const factory VisitorMessageDto({
    required int id,
    // 【注解】@JsonKey(name: 'visitor_name')：映射访客姓名 `visitor_name` -> `visitorName`。
    @JsonKey(name: 'visitor_name') required String visitorName,
    String? company,
    String? role,
    String? contact,
    // 【注解】@JsonKey(name: 'message_type') + @Default('GUESTBOOK')：映射消息类型（留言/面试邀约），缺省公开留言。
    @JsonKey(name: 'message_type') @Default('GUESTBOOK') String messageType,
    required String content,
    // 【注解】@Default(true)（来自 `package:freezed_annotation`）：控制这条留言是否已通过审核并公开展示，后端未显式传值时默认按已审核通过处理。
    @Default(true) bool approved,
    // 【注解】@JsonKey(name: 'created_at')：映射创建时间 `created_at` -> `DateTime? createdAt`。
    @JsonKey(name: 'created_at') DateTime? createdAt,
  }) = _VisitorMessageDto;

  factory VisitorMessageDto.fromJson(Map<String, dynamic> json) =>
      _$VisitorMessageDtoFromJson(json);
}

/// 提交访客留言 / 面试邀约请求体（经 `POST /api/v1/visitor/messages` 发往后端 Jakarta Validation 校验）。
// 【注解】@freezed：为表单提交请求体生成不可变实现类与 `toJson()` 序列化器。
@freezed
abstract class SubmitVisitorMessageRequest with _$SubmitVisitorMessageRequest {
  const factory SubmitVisitorMessageRequest({
    // 【注解】@JsonKey(name: 'visitor_name')：序列化为后端期望的蛇形字段 `visitor_name`。
    @JsonKey(name: 'visitor_name') required String visitorName,
    String? company,
    String? role,
    String? contact,
    // 【注解】@JsonKey(name: 'message_type')：序列化为 `message_type`。
    @JsonKey(name: 'message_type')
    // 【注解】@Default('INTERVIEW_INVITE')：表单默认提交类型为面试邀约。
    @Default('INTERVIEW_INVITE')
    String messageType,
    required String content,
  }) = _SubmitVisitorMessageRequest;

  factory SubmitVisitorMessageRequest.fromJson(Map<String, dynamic> json) =>
      _$SubmitVisitorMessageRequestFromJson(json);
}

/// 项目点赞与浏览实时统计（镜像 Java `ResumeContracts.ProjectLikeStatsDto`，支持 Redis 原子自增后回写）。
// 【注解】@freezed：为项目互动计数器生成不可变值对象 `_ProjectLikeStatsDto`。
@freezed
abstract class ProjectLikeStatsDto with _$ProjectLikeStatsDto {
  const factory ProjectLikeStatsDto({
    // 【注解】@JsonKey(name: 'project_slug')：映射项目唯一路由标识 `project_slug` -> `projectSlug`。
    @JsonKey(name: 'project_slug') required String projectSlug,
    // 【注解】@JsonKey(name: 'like_count') + @Default(0)：映射累计点赞数 `like_count`。
    @JsonKey(name: 'like_count') @Default(0) int likeCount,
    // 【注解】@JsonKey(name: 'view_count') + @Default(0)：映射累计浏览量 `view_count`。
    @JsonKey(name: 'view_count') @Default(0) int viewCount,
  }) = _ProjectLikeStatsDto;

  factory ProjectLikeStatsDto.fromJson(Map<String, dynamic> json) =>
      _$ProjectLikeStatsDtoFromJson(json);
}

/// AI 数字分身回复结果（镜像 Java `ResumeContracts.TwinChatResponseDto`，对接 `sp_svc_twin` Spring AI 2.0）。
// 【注解】@freezed：为 AI 对话响应生成不可变值对象 `_TwinChatResponseDto`，便于展示工具调用徽标与降级提示。
@freezed
abstract class TwinChatResponseDto with _$TwinChatResponseDto {
  const factory TwinChatResponseDto({
    required String answer,
    // 【注解】@JsonKey(name: 'tools_used') + @Default(<String>[])：映射本次触发的 Spring AI Tool Calling 名称列表。
    @JsonKey(name: 'tools_used') @Default(<String>[]) List<String> toolsUsed,
    // 【注解】@Default(false)：标识本次是否走了 Resilience4j 断路器或本地规则降级通道。
    @Default(false) bool degraded,
  }) = _TwinChatResponseDto;

  factory TwinChatResponseDto.fromJson(Map<String, dynamic> json) =>
      _$TwinChatResponseDtoFromJson(json);
}
