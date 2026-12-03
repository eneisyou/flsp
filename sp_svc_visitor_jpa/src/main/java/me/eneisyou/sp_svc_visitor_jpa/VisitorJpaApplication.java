package me.eneisyou.sp_svc_visitor_jpa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【L1 文件定位】访客互动与统计微服务启动入口（纯 Spring Data JPA 对照组，默认监听 8082 端口）
 * <p>
 * - 核心定位：本服务是原 {@code sp_svc_visitor} 拆分后的纯 JPA 版本，与 {@code sp_svc_visitor_mybatis}
 *   （8182 端口）对外提供完全一致的 HTTP 接口契约和业务能力，只把数据库访问层控制为纯 Spring Data JPA。
 * - 本模块重点教学主题：
 *   1) 纯 Spring Data JPA + Hibernate 实体映射、原子 UPDATE 防高并发丢赞以及 Lombok 实体防踩坑；
 *   2) Java 25 虚拟线程搭配正式转正的 {@code ScopedValue} 传递全链路追踪码（见 {@code VisitorTraceContext}）；
 *   3) Spring Framework 7 原生零外部依赖的并发保护 {@code @ConcurrencyLimit(20)}（见 {@code VisitorResilienceConfig}）；
 *   4) Spring {@code @Transactional} 全景实战：只读查询优化、全异常回滚、独立 {@code REQUIRES_NEW} 审计子事务
 *      （见 {@code VisitorAuditManager}），以及事务提交后异步发事件（见 {@code VisitorEventPublisher}）；
 *   5) RabbitMQ 主题交换机配合死信队列 DLQ 兜底（见 {@code VisitorEventConsumer}）。
 * - 为什么不在主启动类上直接堆砌 {@code @EnableAsync} 和 {@code @EnableResilientMethods}？
 *   因为保持主启动类干净只做应用引导，未来编写只加载数据库层的 {@code @DataJpaTest} 或只加载接口层的
 *   {@code @WebMvcTest} 切片测试时，才不会被这些全局代理开关误伤拖慢甚至报错。
 */
// 【注解】@SpringBootApplication：这是 Spring Boot 最顶层的组合启动注解，相当于把配置类声明、自动装配开关和包扫描合三为一。
//   程序从下方的 main 方法启动后，Spring 会以 me.eneisyou.sp_svc_visitor_jpa 为根包扫描全部控制器、业务层和仓储接口，
//   并按类路径下的自动配置清单依次装配虚拟线程版 Tomcat、Hibernate JPA、Liquibase 迁移引擎与 RabbitMQ 客户端。
@SpringBootApplication
public class VisitorJpaApplication {

    /**
     * 程序从操作系统命令行或容器镜像启动时的唯一入口，负责创建 Spring 容器并拉起内嵌 Web 服务器（默认监听 8082 端口）。
     */
    public static void main(String[] args) {
        SpringApplication.run(VisitorJpaApplication.class, args);
    }
}
