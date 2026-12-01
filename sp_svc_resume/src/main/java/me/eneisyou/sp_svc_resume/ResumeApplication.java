package me.eneisyou.sp_svc_resume;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【L1 文件定位】简历与作品集微服务启动入口（{@code sp_svc_resume}，默认端口 8081）
 * <p>
 * - 本服务承载的核心教学组合：
 *   1) 持久化双对照：Spring Data JPA（Profile/Experience/Project）vs MyBatis 4.0.1（Skill 全套 CRUD + 聚合）；
 *   2) 线程模型对照：保持默认平台线程池（与 {@code sp_svc_visitor} / {@code sp_svc_twin} 虚拟线程形成对照）；
 *   3) Redis 用法对照：通过独立配置类 {@code ResumeCacheConfig} 开启 {@code @EnableCaching} + {@code ResumeCacheManager}
 *      演示声明式 Spring Cache（与 {@code sp_svc_twin} 的 {@code @RedisHash} 实体映射形成对照）。
 * - 为什么不把 {@code @EnableCaching} 直接贴在启动类上？
 *   【原理/Spring Boot 切片测试经典避坑】当运行 {@code @DataJpaTest} 持久层切片测试时，Spring 会扫描并加载启动类，
 *   但不会自动装配 {@code CacheManager}；若启动类自带 {@code @EnableCaching}，就会导致切片测试启动报
 *   {@code NoSuchBeanDefinitionException: CacheManager}！拆到独立 {@code config/ResumeCacheConfig} 是官方推荐实践。
 *   【性质】[Spring Boot 最佳实践]
 */
// 【注解】@SpringBootApplication：Spring Boot 三合一组合元注解 = @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan。
// 【原理】启动时触发自动配置 SPI（加载 sp_lib_config 的 AuditAopAutoConfiguration 与 WebCommonAutoConfiguration），并向下扫描本包及全部子包中的 Controller / Service / Repository / Mapper。
// 【性质】[Spring Boot 强制规范] 必须放在模块最顶层根包（me.eneisyou.sp_svc_resume），且不在此叠加 @EnableCaching 以免破坏 @DataJpaTest 切片测试。
@SpringBootApplication
public class ResumeApplication {

    // =========================================================================
    // 【L2 JVM 进程启动入口】
    // =========================================================================

    public static void main(String[] args) {
        // 引导启动 Spring Boot 容器、内嵌 Tomcat（经典平台线程池）以及 Liquibase 数据库迁移
        SpringApplication.run(ResumeApplication.class, args);
    }
}
