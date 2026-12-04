package me.eneisyou.sp_svc_resume_jpa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【文件定位】纯 Spring Data JPA 版简历微服务启动主类（sp_svc_resume_jpa/.../ResumeJpaApplication.java）
 * <p>
 * - 所属层级：业务微服务启动入口层（默认监听端口 8081）。
 * - 【作用与原理】
 *   负责引导启动 Spring Boot 4 应用容器，扫描当前包及所有子包中的控制器、业务服务、缓存管理器、
 *   事件发布器与 JPA 仓储接口，加载 Liquibase 数据库迁移脚本并启动内嵌 Tomcat 服务。
 * - 【对比学习】
 *   1. 与同级 {@code sp_svc_resume_mybatis}（默认端口 8181）保持完全一致的 REST 接口路径、JSON 返回结构、
 *      缓存策略与数据库表结构；唯一差异是本服务 100% 使用 Spring Data JPA 操作全部 4 张表（{@code t_profile}、
 *      {@code t_experience}、{@code t_project}、{@code t_skill}），彻底不引入 MyBatis；
 *   2. 在 {@code application.yaml} 中显式关闭 Java 25 虚拟线程，保持经典的 Tomcat 平台线程池，
 *      与开启虚拟线程的访客服务和 AI 数字分身服务形成线程模型对照。
 * - 【避坑提醒】
 *   这里刻意没有把 {@code @EnableCaching} 贴在启动类上，而是拆到了独立的 {@code config/ResumeCacheConfig} 中。
 *   原因是运行 {@code @DataJpaTest} 持久层切片测试时，Spring 一定会加载启动类，但不会创建 {@code CacheManager}；
 *   如果启动类上直接贴了 {@code @EnableCaching}，切片测试启动时会因找不到缓存管理器而直接失败。
 */
// 【注解】@SpringBootApplication（来自 Spring Boot）：三合一启动组合注解，同时启用 `@SpringBootConfiguration`、
//   `@EnableAutoConfiguration`（自动加载 `sp_lib_config` 与 Spring Boot 起步依赖的自动配置类）和 `@ComponentScan`（扫描本包及全部子包）。
// 【规则级别】[框架强制] 启动类必须位于模块顶层根包 `me.eneisyou.sp_svc_resume_jpa`，否则组件扫描和 JPA 实体/仓储自动发现会遗漏同级或上级包。
@SpringBootApplication
public class ResumeJpaApplication {

    // =========================================================================
    // 【分区】JVM 进程启动入口
    // =========================================================================

    /**
     * 【作用与原理】JVM 主入口方法，调用 {@link SpringApplication#run} 初始化 Spring 容器、
     * 连接数据源、执行 Liquibase 迁移并监听 {@code server.port} 指定的 HTTP 端口。
     */
    public static void main(String[] args) {
        // 启动 Spring Boot 应用容器，初始化内嵌 Tomcat 平台线程池并开始对外接收 /api/v1/resume/* 请求
        SpringApplication.run(ResumeJpaApplication.class, args);
    }
}
