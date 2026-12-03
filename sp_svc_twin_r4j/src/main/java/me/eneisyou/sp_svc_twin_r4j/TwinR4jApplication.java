package me.eneisyou.sp_svc_twin_r4j;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【L1 文件定位】传统 Resilience4j 路线数字分身微服务启动入口（{@code sp_svc_twin_r4j}，默认端口 8083）
 * <p>
 * - 模块定位：本微服务与姐妹模块 {@code sp_svc_twin_vt}（默认端口 8183）对外提供完全一致的数字分身对话 REST 接口，
 *   但内部刻意采用日本及全球大量存量企业级项目最常见的经典技术组合，方便团队直观对比演进差异：
 *   1) 经典操作系统平台线程池（关闭虚拟线程，依赖 Resilience4j 限流与信号量舱壁保护 Tomcat 线程资源）；
 *   2) Resilience4j 2.4.0 完整容错四件套（{@code @CircuitBreaker} + {@code @Retry} + {@code @RateLimiter} + {@code @Bulkhead}）；
 *   3) 生产主流 Redis 会话管理（{@code StringRedisTemplate} + Jackson 3 {@code JsonMapper} + 显式规范键与 30 分钟续期 TTL）；
 *   4) Spring 7 原生声明式 HTTP 客户端（{@code @HttpExchange} + {@code RestClient}）与 Spring AI 2.0 函数调用工具集（{@code @Tool}）。
 * - 上下游引用：
 *   * 入口调用：由 Spring Boot Gradle 插件打包成可执行 Fat JAR 或 GraalVM 原生镜像后通过本类 {@link #main(String[])} 引导启动；
 *   * 自动装配：启动时扫描 {@code me.eneisyou.sp_svc_twin_r4j} 下全部组件，并叠加公共库 {@code sp_lib_config} 的全局异常处理与审计切面。
 */
// 【注解】@SpringBootApplication：Spring Boot 核心组合启动注解（等价于 @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan），
//   用于告知框架以本类所在包为根路径自动扫描全部控制器、业务层、管理器与配置类，并根据类路径依赖自动装配 Tomcat、Resilience4j 切面、Jackson 3 与 StringRedisTemplate。
@SpringBootApplication
public class TwinR4jApplication {

    /**
     * 【作用】标准 JVM 进程入口方法，负责拉起 Spring IoC 容器、初始化全部 Bean 与 Resilience4j 代理切面并开始监听 8083 端口。
     */
    public static void main(String[] args) {
        SpringApplication.run(TwinR4jApplication.class, args);
    }
}
