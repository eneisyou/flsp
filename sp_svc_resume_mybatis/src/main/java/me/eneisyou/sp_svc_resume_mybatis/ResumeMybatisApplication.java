package me.eneisyou.sp_svc_resume_mybatis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【L1 文件定位】纯 MyBatis 4.0.1 版简历微服务启动入口（{@code sp_svc_resume_mybatis}，默认监听端口 8181）
 * <p>
 * - 控制变量对照架构说明：
 *   本服务是 {@code sp_svc_resume_jpa}（端口 8081）的 100% 对等实现——对外 REST 路径、JSON 蛇形字段、入参校验、
 *   声明式缓存、RabbitMQ 事件广播、经典平台线程池以及底层数据库表结构全部一模一样，唯一差异在于彻底移除了 Spring Data JPA 与 Hibernate，
 *   全部 4 张业务表改由纯 MyBatis 4.0.1 接口和显式 SQL 操控，让学习者能够在无干扰环境下精准对比两种主流持久化框架。
 * - 独立缓存配置原则：与 JPA 版本保持完全一致的工程习惯，同样将 {@code @EnableCaching} 放在独立的 {@code config/ResumeCacheConfig}
 *   中而非贴在启动类上，避免未来编写局部 Web 切片测试时因缺少缓存管理器而启动失败。
 */
// 【注解】@SpringBootApplication：Spring Boot 三合一核心启动注解，同时开启主配置声明、自动配置加载（包含 MyBatis 自动配置与 sp_lib_config 全局异常处理/审计日志）以及根包 me.eneisyou.sp_svc_resume_mybatis 下全部子包的自动扫描。
@SpringBootApplication
public class ResumeMybatisApplication {

    // =========================================================================
    // 【L2 JVM 进程启动入口】
    // =========================================================================

    public static void main(String[] args) {
        // 启动 Spring Boot 容器、装配 4 个 MyBatis Mapper 动态代理、执行 Liquibase 幂等迁移并监听 8181 端口
        SpringApplication.run(ResumeMybatisApplication.class, args);
    }
}
