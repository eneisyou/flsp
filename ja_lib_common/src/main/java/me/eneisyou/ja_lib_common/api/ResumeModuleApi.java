package me.eneisyou.ja_lib_common.api;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;

import java.util.List;

/// 【文件定位】简历域对外公开的模块化单体进程内契约接口（ja_lib_common/.../api/ResumeModuleApi.java）
///
/// - 所属层级：后端纯 Java 公共库 -> 模块间公开接口契约层（不依赖 Spring，也不暴露任何 JPA/MyBatis 实体或 Mapper）。
/// - 【作用与原理】
///   在模块化单体架构（`sp_app_flsp`）中，管理后台（`sp_svc_admin_*`）与 AI 数字分身（`sp_svc_twin_*`）
///   不再通过 HTTP 环回调用本机 `localhost`，而是直接面向本接口进行进程内强类型 Java 方法调用：
///   1. 编译期物理隔离：调用方模块只需依赖 `ja_lib_common`，根本无法 `import` 简历模块的 Entity、Repository 或 Mapper；
///   2. 双路线无缝切换：`sp_svc_resume_mybatis`（默认）与 `sp_svc_resume_jpa`（对照）均实现本接口，
///      在 `sp_app_flsp` 中通过 Gradle 属性切换装配任意一套实现时，调用方业务代码一行不用改。
/// - 【调用链路】
///   - 实现方：`sp_svc_resume_mybatis/.../ResumeMybatisService` 或 `sp_svc_resume_jpa/.../ResumeJpaService`；
///   - 调用方：`sp_svc_admin_{vendor,vanilla}`（控制台、项目 CRUD、档案更新）与 `sp_svc_twin_{vt,r4j}`（知识源拉取）。
/// - 【规则级别】《架构取舍》 遵循日本 SIer 模块化单体与 DDD 限界上下文规范：跨模块只依赖公开 API 与不可变 DTO/Command。
public interface ResumeModuleApi {

    /// 【作用与原理】加载首屏完整简历聚合包（个人名片、履历时间线、技能栈与作品集），内部走统一缓存（生产为托管 Redis）。
    ResumeBundleDto getBundle();

    /// 【作用与原理】读取当前个人名片档案信息。
    ProfileDto getProfile();

    /// 【作用与原理】全量更新个人名片档案，写库成功后自动清除缓存并发布进程内刷新事件。
    ProfileDto updateProfile(UpdateProfileCommand command);

    /// 【作用与原理】按展示排序权重查询全部精选作品集项目列表。
    List<ProjectDto> listProjects();

    /// 【作用与原理】创建新的作品集项目记录，写库成功后自动清除缓存并发布进程内刷新事件。
    ProjectDto createProject(CreateProjectCommand command);

    /// 【作用与原理】按主键删除指定作品集项目记录，并清除缓存与通知同进程监听器。
    void deleteProject(Long id);

    /// 【作用与原理】跨模块更新个人档案的不可变指令载体（替代原微服务跨网 `ProfileUpdatePayload`）。
    record UpdateProfileCommand(
            String fullName,
            String headline,
            String bio,
            String location,
            String email,
            String githubUrl,
            String avatarModelUrl,
            boolean openToWork
    ) {
    }

    /// 【作用与原理】跨模块新增作品项目的不可变指令载体（替代原微服务跨网 `ProjectCreatePayload`）。
    record CreateProjectCommand(
            String slug,
            String title,
            String subtitle,
            String category,
            String summary,
            String content,
            String coverUrl,
            List<String> techStack,
            String repoUrl,
            String demoUrl,
            boolean highlight,
            int displayOrder
    ) {
    }
}
