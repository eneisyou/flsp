package me.eneisyou.sp_svc_resume.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 【L1 文件定位】新增/更新项目作品入参契约（JPA 写链路入口 DTO）
 * <p>
 * - 上下游引用：
 *   * 入口：{@code ResumeController#createProject}（{@code POST /api/v1/resume/projects}）；
 *   * 落库：经 {@code ResumeService} 转换为 {@code ProjectEntity} 后由 JPA {@code ProjectRepository} 持久化。
 * - 为什么不直接把 {@code ProjectEntity} 当 Controller 入参？
 *   【原理/安全强制规范】直接暴露 JPA 实体作为接口入参会导致「Mass Assignment（批量赋值漏洞）」，
 *   恶意客户端可伪造 {@code id}、{@code version} 或 {@code createdAt} 篡改数据库！输入 DTO 与数据库 Entity 必须严格隔离。
 */
public record UpsertProjectRequest(
        // 【注解】@NotBlank：Jakarta Bean Validation 非空白约束，拒绝 null / "" / 纯空白字符串，确保项目 URL 标识必填。
        // 【原理】由 ResumeController#createProject 的 @Valid 触发 Hibernate Validator 校验，失败经 GlobalExceptionHandler 返回 400。
        @NotBlank(message = "项目标识 slug 不能为空")
        // 【注解】@Pattern：Jakarta Bean Validation 正则表达式约束注解，强制 slug 仅含小写字母、数字与连字符（URL 安全 kebab-case）。
        // 【原理/联动】前端局域路由 `/projects/:slug` 直接拼接此字段，禁止空格与特殊符号可省去二次转义并防路径穿越风险。
        // 【性质】[API 安全与路由规范] 已由 ResumeControllerTest#shouldRejectInvalidProjectPayload 专项测试覆盖。
        @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
        // 【注解】@Size：字符长度约束注解，限制 slug <= 80（对齐 Liquibase 001 `t_project.slug VARCHAR(80)`）。
        @Size(max = 80)
        String slug,
        // 【注解】@NotBlank：确保项目主标题非空白
        // 【注解】@Size：限制项目标题长度 <= 120（对齐 t_project.title VARCHAR(120)）
        @NotBlank(message = "项目标题不能为空") @Size(max = 120) String title,
        // 【注解】@Size：限制副标题长度 <= 180（可选字段，允许 null）
        @Size(max = 180) String subtitle,
        // 【注解】@NotBlank：确保项目分类非空白
        // 【注解】@Size：限制分类名称 <= 60（对齐 t_project.category VARCHAR(60)）
        @NotBlank(message = "分类不能为空") @Size(max = 60) String category,
        // 【注解】@NotBlank：确保卡片列表摘要非空白
        // 【注解】@Size：限制摘要长度 <= 400（对齐 t_project.summary VARCHAR(400)）
        @NotBlank(message = "简介不能为空") @Size(max = 400) String summary,
        // 项目详情完整长文本正文（对应数据库 TEXT 列，允许为空）
        String content,
        // 【注解】@Size：限制封面图 URL <= 255（对齐 t_project.cover_url VARCHAR(255)）
        @Size(max = 255) String coverUrl,
        // 【联动】前端传数组 ["Java 25", "Flutter"]，Service 层落库时序列化为 tech_stack_csv 逗号分隔字符串
        List<String> techStack,
        // 【注解】@Size：限制代码仓库地址 <= 255（对齐 t_project.repo_url VARCHAR(255)）
        @Size(max = 255) String repoUrl,
        // 【注解】@Size：限制在线演示地址 <= 255（对齐 t_project.demo_url VARCHAR(255)）
        @Size(max = 255) String demoUrl,
        // 是否为精选高亮项目（置顶统计维度）
        boolean highlight,
        // 列表展示排序权重（升序排列，值越小越靠前）
        int displayOrder
) {
}
