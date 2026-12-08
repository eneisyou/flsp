package me.eneisyou.sp_svc_visitor_jpa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【文件定位】访客互动与统计微服务启动入口类（sp_svc_visitor_jpa/.../VisitorJpaApplication.java）
 * <p>
 * - 所属层级：后端微服务启动引导层（纯 Spring Data JPA 对照组，默认监听 8082 端口）。
 * - 【作用与原理】
 *   负责引导创建 Spring Boot 4 应用容器并启动内嵌 Tomcat 服务器。本模块围绕访客留言墙、面试邀约与作品点赞统计，
 *   完整落地了五项核心工程实践：
 *   1. 纯 Spring Data JPA + Hibernate 实体映射、数据库级原子 UPDATE 防止并发丢赞，以及 JPA 实体避开 Lombok {@code @Data}；
 *   2. Java 25 虚拟线程配合正式特性 {@code ScopedValue} 传递请求追踪编号（见 {@code VisitorTraceContext}）；
 *   3. Spring Framework 7 原生自带的并发上限控制 {@code @ConcurrencyLimit(20)}（见 {@code VisitorResilienceConfig}）；
 *   4. Spring {@code @Transactional} 完整事务策略：只读查询优化、全异常回滚、独立 Bean 的 {@code REQUIRES_NEW} 审计子事务
 *      （见 {@code VisitorAuditManager}），以及事务提交后再切到虚拟线程发布 CloudEvents（见 {@code VisitorEventPublisher}）；
 *   5. Serverless HTTP Push 事件消费与幂等防重（见 {@code VisitorEventPushController}，兼容 GCP Pub/Sub Push 与阿里云 EventBridge）。
 * - 【对比学习】
 *   与 {@code sp_svc_visitor_mybatis}（监听 8182 端口）对外提供完全一致的 HTTP 接口路径、请求参数和响应数据结构，
 *   只在持久层把 MyBatis SQL 映射替换为纯 Spring Data JPA，方便横向对比两种数据库访问框架的真实差异。
 * - 【避坑提醒】
 *   不要把 {@code @EnableAsync} 和 {@code @EnableResilientMethods} 直接堆在主启动类上，而是单独放到 {@code VisitorResilienceConfig} 中。
 *   如果把全局功能开关写在启动类上，以后编写只加载数据库的 {@code @DataJpaTest} 或只加载控制器的 {@code @WebMvcTest} 切片测试时，
 *   测试容器也会被迫扫描并开启这些代理增强，容易引发额外依赖缺失或测试变慢。
 */
// 【注解】@SpringBootApplication（来自 Spring Boot）：组合了配置类声明、自动配置开关与组件扫描三项能力。
// 【作用与原理】程序从下方 main 方法启动后，Spring 会以 `me.eneisyou.sp_svc_visitor_jpa` 为根包扫描所有控制器、业务层、
//   管理器、仓储接口和事件组件，并按类路径下的自动配置清单依次装配虚拟线程版 Tomcat、Hibernate JPA、Liquibase 与双云事件适配器。
// 【规则级别】[框架强制] Spring Boot 应用必须有一个标有 `@SpringBootApplication` 的启动引导类位于根包下。
@SpringBootApplication
public class VisitorJpaApplication {

    /**
     * 【作用与原理】Java 进程从命令行或容器启动时的唯一入口方法，负责初始化 Spring 容器并监听 8082 端口对外提供 HTTP 服务。
     */
    public static void main(String[] args) {
        SpringApplication.run(VisitorJpaApplication.class, args);
    }
}
