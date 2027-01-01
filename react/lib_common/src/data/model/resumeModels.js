/**
 * 【文件定位】前端全部业务数据传输模型（DTO）定义与规范化映射（react/lib_common/src/data/model/resumeModels.js）
 *
 * - 所属层级：前端第 1 层 Data -> 数据模型（`data/model/`）。
 * - 【作用与原理】
 *   通过标准 JSDoc `@typedef` 定义前端与后端模块化单体（3 个 REST 业务域）交换的全部 11 个不可变数据契约：
 *   个人名片、成长履历、单项技能、技能分类统计、全局统计报表、作品集项目、首屏聚合包、
 *   访客留言、提交留言请求、项目点赞浏览统计以及 AI 数字分身回答。
 *   同时提供纯转换函数（`normalize*Dto` 与 `serializeSubmitVisitorMessageRequest`），
 *   在数据进入前端的一瞬间完成「后端蛇形 JSON 键名 ↔ 前端驼峰属性名」转换、缺失字段安全兜底以及 `Object.freeze` 不可变冻结。
 * - 【对比学习】
 *   后端 `spring/lib_common/.../ResumeContracts.java` 使用 Java 25 `record` + `@JsonProperty` 声明不可变契约；
 *   本文件使用纯 JavaScript + JSDoc `@typedef` + `Object.freeze` 实现完全等价的零代码生成、编译期可校验的不可变 DTO。
 * - 【多对多关联文件】
 *   * 对应后端契约：`spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java`。
 *   * 远程反序列化方：`react/lib_common/src/data/client/jaxpApiClient.js`。
 *   * 本地离线数据源：`react/lib_common/src/data/local/demoResumeData.js`。
 */

/**
 * 个人名片与 3D 形象资产路径契约模型（对应后端 `ResumeContracts.ProfileDto` 与表 `resume.t_profile`）。
 *
 * @typedef {Object} ProfileDto
 * @property {number} id - 数据库主键编号。
 * @property {string} fullName - 候选人展示姓名（映射自后端 JSON 键 `full_name`）。
 * @property {string} headline - 一句话职业定位标题。
 * @property {string} bio - 个人简介正文，后端缺失时兜底为空字符串。
 * @property {string} location - 常驻城市或远程办公说明，后端缺失时兜底为空字符串。
 * @property {string} email - 对外联系邮箱，后端缺失时兜底为空字符串。
 * @property {string | null} githubUrl - 可选 GitHub 主页链接（映射自 JSON `github_url`）。
 * @property {string | null} avatarModelUrl - 可选 3D 形象或序列帧资源路径（映射自 JSON `avatar_model_url`）。
 * @property {boolean} openToWork - 当前是否开放求职与面试邀约（映射自 JSON `open_to_work`，缺省为 `true`）。
 */

/**
 * 个人成长履历节点契约模型（对应后端 `ResumeContracts.ExperienceDto` 与表 `resume.t_experience`）。
 *
 * @typedef {Object} ExperienceDto
 * @property {number} id - 数据库主键编号。
 * @property {string} period - 起止时间段文案（例如 `'2024 - 至今'`）。
 * @property {string} organization - 所属院校、公司或研发团队名称。
 * @property {string} role - 担任职位或研究方向。
 * @property {string} icon - 前端图标代号（如 `'school'`、`'cloud'`、`'auto_awesome'`，缺省为 `'work'`）。
 * @property {readonly string[]} highlights - 该阶段关键成果亮点列表（冻结只读数组）。
 * @property {string} cameraPreset - 3D 舞台特写镜头预设名（映射自 JSON `camera_preset`，缺省 `'closeup_left'`）。
 * @property {number} displayOrder - 展示排序权重（映射自 JSON `display_order`，数值越小越靠前，缺省 `0`）。
 */

/**
 * 单项技术技能契约模型（对应后端 `ResumeContracts.SkillDto` 与表 `resume.t_skill`）。
 *
 * @typedef {Object} SkillDto
 * @property {number} id - 数据库主键编号。
 * @property {string} category - 技能所属技术大类（例如 `'Java / Spring'`），供分类筛选用例过滤使用。
 * @property {string} name - 具体技能名称。
 * @property {number} proficiency - 熟练度百分制分数（0 到 100），用于渲染技能进度条。
 * @property {string} summary - 技能实践要点说明，缺省为空字符串。
 * @property {number} displayOrder - 展示排序权重（映射自 JSON `display_order`，缺省 `0`）。
 */

/**
 * 按技能分类汇总后的单条统计数据（对应后端 `ResumeContracts.SkillCategoryStatDto`）。
 *
 * @typedef {Object} SkillCategoryStatDto
 * @property {string} category - 技能分类名称。
 * @property {number} skillCount - 该分类下的技能条目总数（映射自 JSON `skill_count`，缺省 `0`）。
 * @property {number} avgProficiency - 该分类的平均熟练度分数（映射自 JSON `avg_proficiency`，缺省 `0`）。
 * @property {number} maxProficiency - 该分类的最高熟练度分数（映射自 JSON `max_proficiency`，缺省 `0`）。
 */

/**
 * 简历全局统计报表契约模型（对应后端 `GET /api/v1/resume/analytics` 返回的 `ResumeAnalyticsDto`）。
 *
 * @typedef {Object} ResumeAnalyticsDto
 * @property {number} totalSkills - 全部技能条目总数（映射自 JSON `total_skills`）。
 * @property {number} totalProjects - 全部作品集项目总数（映射自 JSON `total_projects`）。
 * @property {number} highlightedProjects - 首页精选推荐项目总数（映射自 JSON `highlighted_projects`）。
 * @property {readonly SkillCategoryStatDto[]} categoryStats - 各技能分类的聚合统计只读数组（映射自 JSON `category_stats`）。
 */

/**
 * 精选作品集项目契约模型（对应后端 `ResumeContracts.ProjectDto` 与表 `resume.t_project`）。
 *
 * @typedef {Object} ProjectDto
 * @property {number} id - 数据库主键编号。
 * @property {string} slug - URL 安全唯一项目标识，同时作为详情路由 `/projects/:slug` 参数与点赞统计关联键。
 * @property {string} title - 项目主标题。
 * @property {string} subtitle - 可选项目副标题，缺省为空字符串。
 * @property {string} category - 项目领域分类，缺省归类为 `'全栈架构'`。
 * @property {string} summary - 列表卡片用一句话核心摘要。
 * @property {string} content - 详情页详细介绍长正文，缺省为空字符串。
 * @property {string | null} coverUrl - 可选封面图片链接（映射自 JSON `cover_url`）。
 * @property {readonly string[]} techStack - 技术栈标签只读数组（映射自 JSON `tech_stack`）。
 * @property {string | null} repoUrl - 可选源码仓库地址（映射自 JSON `repo_url`）。
 * @property {string | null} demoUrl - 可选在线演示地址（映射自 JSON `demo_url`）。
 * @property {boolean} highlight - 是否为首页精选推荐项目，缺省 `false`。
 * @property {number} displayOrder - 展示排序权重（映射自 JSON `display_order`，缺省 `0`）。
 */

/**
 * 首屏简历聚合数据包契约模型（对应后端 `GET /api/v1/resume/bundle`）。
 *
 * @typedef {Object} ResumeBundleDto
 * @property {ProfileDto} profile - 个人名片快照。
 * @property {readonly ExperienceDto[]} experiences - 成长履历节点只读数组。
 * @property {readonly SkillDto[]} skills - 技能条目只读数组。
 * @property {readonly ProjectDto[]} projects - 作品集项目只读数组。
 */

/**
 * 访客留言或面试邀约展示契约模型（对应后端 `ResumeContracts.VisitorMessageDto` 与表 `visitor.t_visitor_message`）。
 *
 * @typedef {Object} VisitorMessageDto
 * @property {number} id - 留言主键编号（在线由后端生成，离线演示模式下由仓储使用毫秒时间戳生成）。
 * @property {string} visitorName - 访客姓名或称呼（映射自 JSON `visitor_name`）。
 * @property {string | null} company - 可选访客所属公司或团队名。
 * @property {string | null} role - 可选访客职位或头衔。
 * @property {string | null} contact - 可选联系方式（邮箱或社交账号）。
 * @property {string} messageType - 消息类型：`'GUESTBOOK'`（公开留言）或 `'INTERVIEW_INVITE'`（面试邀约）。
 * @property {string} content - 访客留言正文内容。
 * @property {boolean} approved - 是否已通过管理后台审核可公开展示，缺省 `true`。
 * @property {string | null} createdAt - 留言提交 UTC 时间 ISO-8601 字符串（映射自 JSON `created_at`）。
 */

/**
 * 访客提交留言或面试邀约的前端请求载荷模型（经 `POST /api/v1/visitor/messages` 发送至后端）。
 *
 * @typedef {Object} SubmitVisitorMessageRequest
 * @property {string} visitorName - 必填访客称呼。
 * @property {string | null} [company] - 可选公司或团队名。
 * @property {string | null} [role] - 可选职位名称。
 * @property {string | null} [contact] - 可选联系方式。
 * @property {string} [messageType] - 消息类型（未指定时默认 `'INTERVIEW_INVITE'`）。
 * @property {string} content - 必填留言或面试邀约正文。
 */

/**
 * 单个作品集项目的累计点赞数与浏览量统计模型（对应后端 `ResumeContracts.ProjectLikeStatsDto`）。
 *
 * @typedef {Object} ProjectLikeStatsDto
 * @property {string} projectSlug - 关联的项目路由唯一标识（映射自 JSON `project_slug`）。
 * @property {number} likeCount - 累计获赞次数（映射自 JSON `like_count`，缺省 `0`）。
 * @property {number} viewCount - 累计浏览次数（映射自 JSON `view_count`，缺省 `0`）。
 */

/**
 * AI 数字分身单轮回答契约模型（对应后端 `ResumeContracts.TwinChatResponseDto`）。
 *
 * @typedef {Object} TwinChatResponseDto
 * @property {string} answer - AI 数字分身生成的中文回答正文。
 * @property {readonly string[]} toolsUsed - 本轮回答中后端触发的工具名称只读列表（映射自 JSON `tools_used`）。
 * @property {boolean} degraded - 是否走过断路器降级或规则兜底分支，缺省 `false`。
 */

// ============================================================================
// 【分区】内部字段类型安全读取辅助函数（避免直接强转导致 null/undefined 崩溃）
// ============================================================================

/**
 * 将未知 JSON 输入安全校验为普通键值对象；若不是合法对象则立即抛出带说明的异常。
 *
 * @param {unknown} raw - 待校验的未知 JSON 值。
 * @param {string} label - 用于报错定位的模型中文名称。
 * @returns {Record<string, unknown>} 确认可用的键值字典对象。
 */
function asRecord(raw, label) {
  if (raw === null || typeof raw !== 'object' || Array.isArray(raw)) {
    throw new Error(`${label} JSON 结构不是有效对象`);
  }
  return /** @type {Record<string, unknown>} */ (raw);
}

/**
 * 安全读取字符串字段；值不为字符串时返回指定默认值。
 *
 * @param {unknown} value - 原始字段值。
 * @param {string} [fallback=''] - 字段缺失或类型不符时的兜底字符串。
 * @returns {string} 保证非空的字符串结果。
 */
function asString(value, fallback = '') {
  return typeof value === 'string' ? value : fallback;
}

/**
 * 安全读取可空字符串字段；值不为字符串时统一返回 `null`。
 *
 * @param {unknown} value - 原始字段值。
 * @returns {string | null} 字符串值或 `null`。
 */
function asNullableString(value) {
  return typeof value === 'string' ? value : null;
}

/**
 * 安全读取数值字段；若值不是有限数字则返回指定默认值。
 *
 * @param {unknown} value - 原始字段值。
 * @param {number} [fallback=0] - 字段缺失或非法时的兜底数字。
 * @returns {number} 保证有限的数字结果。
 */
function asNumber(value, fallback = 0) {
  return typeof value === 'number' && Number.isFinite(value) ? value : fallback;
}

/**
 * 安全读取布尔字段；若值不是布尔值则返回指定默认值。
 *
 * @param {unknown} value - 原始字段值。
 * @param {boolean} [fallback=false] - 字段缺失时的兜底布尔值。
 * @returns {boolean} 布尔结果。
 */
function asBoolean(value, fallback = false) {
  return typeof value === 'boolean' ? value : fallback;
}

/**
 * 安全读取字符串数组并冻结返回，防止后续业务逻辑误修改 DTO 内部数组。
 *
 * @param {unknown} value - 原始字段值。
 * @returns {readonly string[]} 冻结后的只读字符串数组。
 */
function asFrozenStringArray(value) {
  if (!Array.isArray(value)) {
    return Object.freeze([]);
  }
  // 将数组元素统一转成字符串再冻结，避免后端偶发返回数字标签导致渲染报错。
  return Object.freeze(value.map((item) => String(item)));
}

// ============================================================================
// 【分区】11 个 DTO 的规范化反序列化函数与提交请求序列化函数
// ============================================================================

/**
 * 将后端蛇形 JSON 转换为冻结的 `ProfileDto` 个人名片对象。
 *
 * @param {unknown} raw - 来自 `/api/v1/resume/profile` 或 `/bundle` 的原始对象。
 * @returns {ProfileDto} 不可变个人名片 DTO。
 */
export function normalizeProfileDto(raw) {
  const r = asRecord(raw, 'ProfileDto');
  return Object.freeze({
    id: asNumber(r.id),
    fullName: asString(r.full_name ?? r.fullName),
    headline: asString(r.headline),
    bio: asString(r.bio),
    location: asString(r.location),
    email: asString(r.email),
    githubUrl: asNullableString(r.github_url ?? r.githubUrl),
    avatarModelUrl: asNullableString(r.avatar_model_url ?? r.avatarModelUrl),
    openToWork: asBoolean(r.open_to_work ?? r.openToWork, true),
  });
}

/**
 * 将后端蛇形 JSON 转换为冻结的 `ExperienceDto` 成长履历对象。
 *
 * @param {unknown} raw - 单条履历记录原始对象。
 * @returns {ExperienceDto} 不可变成长履历 DTO。
 */
export function normalizeExperienceDto(raw) {
  const r = asRecord(raw, 'ExperienceDto');
  return Object.freeze({
    id: asNumber(r.id),
    period: asString(r.period),
    organization: asString(r.organization),
    role: asString(r.role),
    icon: asString(r.icon, 'work'),
    highlights: asFrozenStringArray(r.highlights),
    cameraPreset: asString(r.camera_preset ?? r.cameraPreset, 'closeup_left'),
    displayOrder: asNumber(r.display_order ?? r.displayOrder, 0),
  });
}

/**
 * 将后端蛇形 JSON 转换为冻结的 `SkillDto` 单项技能对象。
 *
 * @param {unknown} raw - 单条技能记录原始对象。
 * @returns {SkillDto} 不可变单项技能 DTO。
 */
export function normalizeSkillDto(raw) {
  const r = asRecord(raw, 'SkillDto');
  return Object.freeze({
    id: asNumber(r.id),
    category: asString(r.category),
    name: asString(r.name),
    proficiency: asNumber(r.proficiency),
    summary: asString(r.summary),
    displayOrder: asNumber(r.display_order ?? r.displayOrder, 0),
  });
}

/**
 * 将后端蛇形 JSON 转换为冻结的 `SkillCategoryStatDto` 分类统计对象。
 *
 * @param {unknown} raw - 单条技能分类统计原始对象。
 * @returns {SkillCategoryStatDto} 不可变分类统计 DTO。
 */
export function normalizeSkillCategoryStatDto(raw) {
  const r = asRecord(raw, 'SkillCategoryStatDto');
  return Object.freeze({
    category: asString(r.category),
    skillCount: asNumber(r.skill_count ?? r.skillCount, 0),
    avgProficiency: asNumber(r.avg_proficiency ?? r.avgProficiency, 0),
    maxProficiency: asNumber(r.max_proficiency ?? r.maxProficiency, 0),
  });
}

/**
 * 将后端蛇形 JSON 转换为冻结的 `ResumeAnalyticsDto` 全局统计报表对象。
 *
 * @param {unknown} raw - 来自 `/api/v1/resume/analytics` 的原始对象。
 * @returns {ResumeAnalyticsDto} 不可变简历统计报表 DTO。
 */
export function normalizeResumeAnalyticsDto(raw) {
  const r = asRecord(raw, 'ResumeAnalyticsDto');
  const rawStats = r.category_stats ?? r.categoryStats;
  const categoryStats = Array.isArray(rawStats)
    ? Object.freeze(rawStats.map((item) => normalizeSkillCategoryStatDto(item)))
    : Object.freeze([]);
  return Object.freeze({
    totalSkills: asNumber(r.total_skills ?? r.totalSkills, 0),
    totalProjects: asNumber(r.total_projects ?? r.totalProjects, 0),
    highlightedProjects: asNumber(r.highlighted_projects ?? r.highlightedProjects, 0),
    categoryStats,
  });
}

/**
 * 将后端蛇形 JSON 转换为冻结的 `ProjectDto` 作品集项目对象。
 *
 * @param {unknown} raw - 单条项目记录原始对象。
 * @returns {ProjectDto} 不可变作品集项目 DTO。
 */
export function normalizeProjectDto(raw) {
  const r = asRecord(raw, 'ProjectDto');
  return Object.freeze({
    id: asNumber(r.id),
    slug: asString(r.slug),
    title: asString(r.title),
    subtitle: asString(r.subtitle),
    category: asString(r.category, '全栈架构'),
    summary: asString(r.summary),
    content: asString(r.content),
    coverUrl: asNullableString(r.cover_url ?? r.coverUrl),
    techStack: asFrozenStringArray(r.tech_stack ?? r.techStack),
    repoUrl: asNullableString(r.repo_url ?? r.repoUrl),
    demoUrl: asNullableString(r.demo_url ?? r.demoUrl),
    highlight: asBoolean(r.highlight, false),
    displayOrder: asNumber(r.display_order ?? r.displayOrder, 0),
  });
}

/**
 * 将后端蛇形 JSON 转换为冻结的 `ResumeBundleDto` 首屏聚合包对象。
 *
 * @param {unknown} raw - 来自 `/api/v1/resume/bundle` 的原始对象。
 * @returns {ResumeBundleDto} 不可变首屏简历聚合包 DTO。
 */
export function normalizeResumeBundleDto(raw) {
  const r = asRecord(raw, 'ResumeBundleDto');
  const experiences = Array.isArray(r.experiences)
    ? Object.freeze(r.experiences.map((item) => normalizeExperienceDto(item)))
    : Object.freeze([]);
  const skills = Array.isArray(r.skills)
    ? Object.freeze(r.skills.map((item) => normalizeSkillDto(item)))
    : Object.freeze([]);
  const projects = Array.isArray(r.projects)
    ? Object.freeze(r.projects.map((item) => normalizeProjectDto(item)))
    : Object.freeze([]);
  return Object.freeze({
    profile: normalizeProfileDto(r.profile),
    experiences,
    skills,
    projects,
  });
}

/**
 * 将后端蛇形 JSON 转换为冻结的 `VisitorMessageDto` 访客留言对象。
 *
 * @param {unknown} raw - 单条访客留言原始对象。
 * @returns {VisitorMessageDto} 不可变访客留言 DTO。
 */
export function normalizeVisitorMessageDto(raw) {
  const r = asRecord(raw, 'VisitorMessageDto');
  return Object.freeze({
    id: asNumber(r.id),
    visitorName: asString(r.visitor_name ?? r.visitorName),
    company: asNullableString(r.company),
    role: asNullableString(r.role),
    contact: asNullableString(r.contact),
    messageType: asString(r.message_type ?? r.messageType, 'GUESTBOOK'),
    content: asString(r.content),
    approved: asBoolean(r.approved, true),
    createdAt: asNullableString(r.created_at ?? r.createdAt),
  });
}

/**
 * 将前端驼峰格式的 `SubmitVisitorMessageRequest` 序列化为后端要求的蛇形 JSON 请求体对象。
 *
 * @param {SubmitVisitorMessageRequest} request - 经过用例清理校验的提交访客留言请求对象。
 * @returns {Record<string, unknown>} 供 `POST /api/v1/visitor/messages` 发送的蛇形 JSON 载荷对象。
 */
export function serializeSubmitVisitorMessageRequest(request) {
  return {
    visitor_name: request.visitorName,
    company: request.company ?? null,
    role: request.role ?? null,
    contact: request.contact ?? null,
    message_type: request.messageType ?? 'INTERVIEW_INVITE',
    content: request.content,
  };
}

/**
 * 将后端蛇形 JSON 转换为冻结的 `ProjectLikeStatsDto` 项目点赞浏览统计对象。
 *
 * @param {unknown} raw - 单条项目统计原始对象。
 * @returns {ProjectLikeStatsDto} 不可变项目统计 DTO。
 */
export function normalizeProjectLikeStatsDto(raw) {
  const r = asRecord(raw, 'ProjectLikeStatsDto');
  return Object.freeze({
    projectSlug: asString(r.project_slug ?? r.projectSlug),
    likeCount: asNumber(r.like_count ?? r.likeCount, 0),
    viewCount: asNumber(r.view_count ?? r.viewCount, 0),
  });
}

/**
 * 将后端蛇形 JSON 转换为冻结的 `TwinChatResponseDto` AI 数字分身回答对象。
 *
 * @param {unknown} raw - 来自 `/api/v1/twin/chat` 的原始对象。
 * @returns {TwinChatResponseDto} 不可变 AI 单轮回答 DTO。
 */
export function normalizeTwinChatResponseDto(raw) {
  const r = asRecord(raw, 'TwinChatResponseDto');
  return Object.freeze({
    answer: asString(r.answer),
    toolsUsed: asFrozenStringArray(r.tools_used ?? r.toolsUsed),
    degraded: asBoolean(r.degraded, false),
  });
}
