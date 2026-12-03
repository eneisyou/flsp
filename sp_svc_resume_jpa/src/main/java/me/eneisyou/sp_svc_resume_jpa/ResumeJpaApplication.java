package me.eneisyou.sp_svc_resume_jpa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【L1 文件定位】纯 Spring Data JPA 版简历微服务启动入口（{@code sp_svc_resume_jpa}，默认监听端口 8081）
 * <p>
 * - 本模块与同级的 {@code sp_svc_resume_mybatis} 保持 100% 相同的对外 REST 接口路径、JSON 契约、缓存策略与数据库表结构，
 *   唯一变量在于持久层：本服务 100% 使用 Spring Data JPA 管理全部 4 张表（{@code t_profile}、{@code t_experience}、
 *   {@code t_project}、{@code t_skill}），彻底不包含 MyBatis 依赖，便于学习者在完全公平的条件下对比两种数据访问技术。
 * - 本服务同时展示以下架构对照要点：
 *   1) 线程模型对照：在 {@code application.yaml} 中显式关闭虚拟线程，使用经典的 Tomcat 平台线程池，与开启虚拟线程的访客服务和分身服务形成对照；
 *   2) 缓存架构对照：把 {@code @EnableCaching} 抽离到独立配置类 {@code ResumeCacheConfig} 中，避免在运行 {@code @DataJpaTest} 持久层切片测试时因容器里没有 {@code CacheManager} 而直接启动报错。
 */
// 【注解】@SpringBootApplication：这是 Spring Boot 最核心的三合一启动组合注解，同时启用配置类声明、自动配置加载与当前包及子包的组件扫描。
//        本类必须放在模块最顶层根包 me.eneisyou.sp_svc_resume_jpa 下，这样 Spring 才能一次性发现 controller、service、manager、mq、repository、config 等所有子包里的组件，并且自动加载 sp_lib_config 提供的全局异常处理和审计日志功能。
//        注意这里刻意没有把 @EnableCaching 贴在启动类上，因为 @DataJpaTest 切片测试一定会加载启动类却不会装配缓存管理器，拆到独立的 ResumeCacheConfig 可以让切片测试稳定通过。
@SpringBootApplication
public class ResumeJpaApplication {

    // =========================================================================
    // 【L2 JVM 进程启动入口】
    // =========================================================================

    public static void main(String[] args) {
        // 引导启动 Spring Boot 应用容器、初始化内嵌 Tomcat 平台线程池、执行 Liquibase 数据库迁移脚本并对外开放 8081 端口
        SpringApplication.run(ResumeJpaApplication.class, args);
    }
}
