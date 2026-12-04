package me.eneisyou.sp_svc_twin_r4j;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【文件定位】传统 Resilience4j 路线 AI 数字分身微服务启动主类（{@code sp_svc_twin_r4j}，默认端口 8083）
 * <p>
 * - 所属层级：后端微服务程序入口。
 * - 【作用与原理】
 *   负责拉起 Spring Boot 4 容器，扫描并注册 {@code me.eneisyou.sp_svc_twin_r4j} 包下的全部控制器、服务、客户端代理、
 *   会话管理器与消息监听器，同时自动加载公共库 {@code sp_lib_config} 提供的全局异常处理、跨域规则与审计切面。
 * - 【对比学习】
 *   本服务代表大量现有企业生产项目仍在使用的成熟方案：关闭虚拟线程沿用 Tomcat 平台线程池，使用 Resilience4j 完整容错四件套
 *   （{@code @CircuitBreaker} + {@code @Retry} + {@code @RateLimiter} + {@code @Bulkhead}），并使用
 *   {@code StringRedisTemplate} + Jackson 3 {@code JsonMapper} 读写可读 JSON 会话。
 *   可与姐妹服务 {@code sp_svc_twin_vt}（8183 端口）左右分屏对比。
 * - 【调用链路】
 *   JVM 启动 → 执行 {@link #main(String[])} → {@code SpringApplication.run(...)} 初始化全部 Bean 与 AOP 代理 →
 *   Tomcat 开始监听 8083 端口并接收发往 {@code /api/v1/twin/**} 的请求。
 */
// 【注解】@SpringBootApplication（来自 Spring Boot）：组合启动注解（整合了 `@SpringBootConfiguration`、`@EnableAutoConfiguration` 与 `@ComponentScan`），
//   告诉 Spring 以当前类所在包为起点扫描业务组件，并按类路径依赖自动装配 Tomcat、Resilience4j 切面、Jackson 3 与 `StringRedisTemplate`。
@SpringBootApplication
public class TwinR4jApplication {

    /**
     * 【作用与原理】Java 进程标准入口方法，启动 Spring 容器并让微服务开始对外提供服务。
     */
    public static void main(String[] args) {
        SpringApplication.run(TwinR4jApplication.class, args);
    }
}
