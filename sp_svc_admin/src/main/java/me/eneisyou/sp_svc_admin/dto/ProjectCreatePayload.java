package me.eneisyou.sp_svc_admin.dto;

import java.util.List;

/**
 * 【L1 文件定位】管理后台发往 {@code sp_svc_resume} 的新建项目 JSON 载荷（对应 {@code POST /api/v1/resume/projects}）
 * <p>
 * - 上下游联动：由 {@link ProjectForm#toPayload()} 将逗号分隔的 {@code techStackText} 清洗拆分为标准 {@code List<String>} 后生成，
 *   经 {@code ResumeAdminClient#createProject} 发往 8081 简历服务持久化并触发缓存/MQ 同步。
 */
public record ProjectCreatePayload(
        // 【字段】项目 URL 友好唯一标识（小写字母/数字/连字符）
        String slug,
        // 【字段】项目主标题
        String title,
        // 【字段】项目副标题（选填）
        String subtitle,
        // 【字段】项目所属分类标签
        String category,
        // 【字段】一句话核心简介
        String summary,
        // 【字段】详细介绍 Markdown/正文
        String content,
        // 【字段】封面图 URL（选填）
        String coverUrl,
        // 【字段】结构化技术栈标签列表（供前端渲染技术徽章与数字分身关键词检索）
        List<String> techStack,
        // 【字段】源码仓库链接（选填）
        String repoUrl,
        // 【字段】在线演示链接（选填）
        String demoUrl,
        // 【字段】是否置顶标记为首页精选项目
        boolean highlight,
        // 【字段】展示排序权重（越小越靠前）
        int displayOrder
) {
}
