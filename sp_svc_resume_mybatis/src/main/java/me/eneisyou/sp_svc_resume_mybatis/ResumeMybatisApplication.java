package me.eneisyou.sp_svc_resume_mybatis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【文件定位】纯 MyBatis 4.0.1 版简历微服务启动入口（sp_svc_resume_mybatis/.../ResumeMybatisApplication.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现，默认监听 8181 端口） -> 应用启动层。
 * - 【作用与原理】
 *   负责拉起 Spring Boot 4 容器，依次触发 MyBatis 自动配置（扫描并注册 4 个 {@code @Mapper} 接口的动态代理 Bean）、
 *   Liquibase 幂等建表迁移、Spring Cache 声明式缓存以及内嵌 Tomcat（监听 8181 端口）。
 * - 【对比学习】
 *   本服务与同级的 {@code sp_svc_resume_jpa}（默认端口 8081）对外提供完全一致的 REST 路径、JSON 字段、参数校验、
 *   缓存策略、CloudEvents 异步事件通知和平台线程池，唯一核心差异是移除了 Spring Data JPA 与 Hibernate，全部 4 张表改由纯 MyBatis 4.0.1 手写 SQL 操作。
 * - 【规则级别】[工程规范] 与 JPA 版一致，{@code @EnableCaching} 拆放在独立的 {@code config/ResumeCacheConfig} 中，
 *   不要直接贴在本启动类上，避免局部 Web 切片测试因容器缺少 {@code CacheManager} 而无法启动。
 */
// 【注解】@SpringBootApplication（来自 Spring Boot）：三合一启动注解，同时开启配置类声明、自动配置加载
//   （包含 `MybatisAutoConfiguration` 与 `sp_lib_config` 提供的全局异常处理和 `@AuditLog` 切面），
//   以及根包 `me.eneisyou.sp_svc_resume_mybatis` 下所有子包的组件扫描。
@SpringBootApplication
public class ResumeMybatisApplication {

    // =========================================================================
    // 【分区】JVM 进程启动入口
    // =========================================================================

    /**
     * 【作用与原理】启动 Spring Boot 应用上下文，完成 4 个 MyBatis Mapper 动态代理注册、Liquibase 迁移并开始监听 8181 端口。
     */
    public static void main(String[] args) {
        // 启动 Spring Boot 容器并接收命令行参数
        SpringApplication.run(ResumeMybatisApplication.class, args);
    }
}
