package me.eneisyou.sp_svc_admin_vanilla.dto;

import java.util.List;

/**
 * 【L1 文件定位】管理后台发往 {@code sp_svc_resume} 的新建作品项目不可变 JSON 载荷（对应 {@code POST /api/v1/resume/projects}）
 * <p>
 * - 上下游联动：由 {@link ProjectForm#toPayload()} 构造生成，经 {@code ResumeAdminClient#createProject} 发往 8081 简历服务。
 * - 现代 Java 25 {@code record} vs 旧版 Lombok {@code @Value} 教学对照：
 *   过去在 Java 8/11 中常借助 Lombok {@code @Value} 生成不可变 DTO，而在 Java 25 中原生 {@code record} 以语言一级语法
 *   替代了这部分编译期代码生成，语义更直观且对 Jackson 3 与 GraalVM Native Image 更友好。
 */
public record ProjectCreatePayload(
        // 项目 URL 友好唯一标识（小写字母、数字与连字符）
        String slug,
        // 项目主标题
        String title,
        // 项目副标题（选填）
        String subtitle,
        // 项目所属分类
        String category,
        // 一句话核心简介
        String summary,
        // 详细介绍正文或 Markdown
        String content,
        // 封面图地址（选填）
        String coverUrl,
        // 结构化技术栈标签列表
        List<String> techStack,
        // 代码仓库链接（选填）
        String repoUrl,
        // 在线演示链接（选填）
        String demoUrl,
        // 是否标记为首页精选项目
        boolean highlight,
        // 展示排序权重（越小越靠前）
        int displayOrder
) {
}
