package me.eneisyou.ja_lib_common.api;

// 导入简历域不可变返回模型：全部定义在 ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/dto/ResumeContracts.java
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;

// 导入 Java 集合接口，用于返回作品集项目列表与承载技术栈标签列表
import java.util.List;

/**
 * 【文件定位】简历域对外公开的模块化单体进程内契约接口（ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/api/ResumeModuleApi.java）
 *
 * - 所属层级：后端纯 Java 公共契约库 -&gt; 跨模块同步调用接口层（不依赖 Spring，不暴露任何 JPA/MyBatis 实体或 Mapper/Repository）。
 * - 【作用与原理】
 *   在双静态模块化单体（{@code sp_app_flsp_mybatis} 与 {@code sp_app_flsp_jpa}）中，管理台与 AI 数字分身和简历模块运行在同一个 JVM 进程内。
 *   它们直接面向本接口发起强类型 Java 方法调用，不再走本机回环 HTTP：
 *   1. 编译期模块边界隔离：调用方只需要依赖 {@code ja_lib_common}，无法直接 {@code import} 简历模块的数据库实体或 SQL 访问层；
 *   2. 双持久层路线无感替换：{@code sp_app_flsp_mybatis} 静态装入 MyBatis 实现类，{@code sp_app_flsp_jpa} 静态装入 JPA 实现类，
 *      Spring 容器按本接口类型自动注入对应实现 Bean，调用方业务代码无需做任何修改。
 * - 【多对多关联文件】
 *   - 全部实现类（2 个，按两条静态单体路线各自装入 1 个）：
 *     1. sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/service/ResumeMybatisService.java（装入 sp_app_flsp_mybatis）
 *     2. sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java（装入 sp_app_flsp_jpa）
 *   - 全部调用方（6 个）：
 *     1. sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/service/AdminGatewayService.java
 *     2. sp_svc_admin_vanilla/src/main/java/me/eneisyou/sp_svc_admin_vanilla/service/AdminGatewayService.java
 *     3. sp_svc_twin_vt/src/main/java/me/eneisyou/sp_svc_twin_vt/service/TwinKnowledgeService.java
 *     4. sp_svc_twin_r4j/src/main/java/me/eneisyou/sp_svc_twin_r4j/service/TwinKnowledgeService.java
 *     5. sp_app_flsp_mybatis/vmodel/d_put/java/me/eneisyou/sp_app_flsp_mybatis/MybatisMonolithWiringTest.java
 *     6. sp_app_flsp_jpa/vmodel/d_put/java/me/eneisyou/sp_app_flsp_jpa/JpaMonolithWiringTest.java
 * - 【规则级别】《架构取舍》 遵循模块化单体与限界上下文边界原则：跨模块同步协作只暴露公开接口与不可变 Command / DTO。
 */
public interface ResumeModuleApi {

    /**
     * 【作用与原理】加载首屏完整简历聚合包（包含个人名片、成长履历、技能矩阵与作品集），内部优先读取缓存（生产为云托管 Redis）。
     * 【主要调用方】管理台总览看板（AdminGatewayService）与 AI 数字分身知识加载器（TwinKnowledgeService）。
     */
    ResumeBundleDto getBundle();

    /**
     * 【作用与原理】读取当前唯一个人名片档案信息。
     * 【主要调用方】管理台档案编辑表单回显（AdminGatewayService）。
     */
    ProfileDto getProfile();

    /**
     * 【作用与原理】全量更新个人名片档案；实现类写库成功后会自动清除简历缓存并发布进程内 {@link me.eneisyou.ja_lib_common.event.ResumeUpdatedLocalEvent}。
     * 【参数】command 为不可变更新指令对象，承载经过后台表单校验后的全部名片字段。
     */
    ProfileDto updateProfile(UpdateProfileCommand command);

    /**
     * 【作用与原理】按展示排序权重（displayOrder）升序查询全部作品集项目列表。
     * 【主要调用方】管理台项目管理列表页（AdminGatewayService）。
     */
    List<ProjectDto> listProjects();

    /**
     * 【作用与原理】新增一条作品集项目记录；实现类写库成功后会自动清除简历缓存并发布进程内刷新事件。
     * 【参数】command 为不可变新增指令对象，承载项目短标识 slug、标题、技术栈与展示权重等字段。
     */
    ProjectDto createProject(CreateProjectCommand command);

    /**
     * 【作用与原理】按数据库主键 ID 删除指定作品集项目记录；若记录不存在抛出 404 {@link me.eneisyou.ja_lib_common.exception.BusinessException}。
     * 【参数】id 为目标项目主键。
     */
    void deleteProject(Long id);

    /**
     * 【作用与原理】跨模块更新个人档案的不可变指令载体（Java 25 {@code record}，替代旧微服务时代的跨网络 HTTP 请求体 DTO）。
     * 【语法与等效说明】Java {@code record} 由编译器自动生成全部 {@code private final} 字段、全参构造器、无 {@code get} 前缀访问器（如 {@code fullName()}）
     * 以及 {@code equals}/{@code hashCode}/{@code toString}，功能上等效于普通类加 Lombok {@code @Value}，但不依赖任何注解处理器。
     * 【构造方】sp_svc_admin_{vendor,vanilla}/.../service/AdminGatewayService.java 中的 updateProfile()。
     */
    record UpdateProfileCommand(
            // 个人展示姓名
            String fullName,
            // 一句话职业定位标题
            String headline,
            // 个人详细简介文本
            String bio,
            // 所在城市或办公方式
            String location,
            // 公开联系邮箱
            String email,
            // GitHub 主页地址
            String githubUrl,
            // 个人 3D 模型地址（可选）
            String avatarModelUrl,
            // 是否开放求职状态标识
            boolean openToWork
    ) {
    }

    /**
     * 【作用与原理】跨模块新增作品集项目的不可变指令载体（Java 25 {@code record}）。
     * 【构造方】sp_svc_admin_{vendor,vanilla}/.../service/AdminGatewayService.java 中的 createProject()。
     */
    record CreateProjectCommand(
            // 用于前端路由 `/projects/:slug` 的唯一 URL 短标识
            String slug,
            // 项目主标题
            String title,
            // 项目副标题
            String subtitle,
            // 项目领域分类
            String category,
            // 列表页卡片展示的简短摘要
            String summary,
            // 详情页展示的完整说明正文
            String content,
            // 项目封面图 URL（可为空）
            String coverUrl,
            // 技术栈标签列表（实现类写库时会拼成逗号字符串存库）
            List<String> techStack,
            // 源码仓库 URL（可为空）
            String repoUrl,
            // 在线演示 URL（可为空）
            String demoUrl,
            // 是否设为首页精选高亮项目
            boolean highlight,
            // 列表展示排序权重（数值越小越靠前）
            int displayOrder
    ) {
    }
}
