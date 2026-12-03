package me.eneisyou.sp_svc_visitor_mybatis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【L1 文件定位】访客互动与统计微服务启动入口（100% 纯 MyBatis 4.0.1 对照组，默认监听 8182 端口）
 * <p>
 * - 核心定位：本服务是原 {@code sp_svc_visitor} 拆分后的纯 MyBatis 版本，彻底不含 JPA 与 Hibernate 依赖，
 *   但对外暴露的 8 个 HTTP 端点、入参校验、返回信封、防刷限流以及三张数据库表与 {@code sp_svc_visitor_jpa}
 *   （8082 端口）保持 100% 控制变量一致，方便横向对比纯 MyBatis 与纯 JPA 的真实开发与运行体验。
 * - 本模块重点教学主题：
 *   1) 纯 MyBatis 4.0.1 注解式 SQL、自增主键回填、原子 {@code @Update} 防高并发丢赞，以及无代理负担的纯 POJO Lombok 用法；
 *   2) Java 25 虚拟线程搭配正式转正的 {@code ScopedValue} 传递全链路追踪码（见 {@code VisitorTraceContext}）；
 *   3) Spring Framework 7 原生零外部依赖的并发保护 {@code @ConcurrencyLimit(20)}（见 {@code VisitorResilienceConfig}）；
 *   4) Spring {@code @Transactional} 全景实战：在纯 JDBC {@code DataSourceTransactionManager} 下同样完整跑通
 *      只读查询优化、全异常回滚、独立 {@code REQUIRES_NEW} 审计子事务与事务提交后虚拟线程发消息；
 *   5) RabbitMQ 主题交换机配合死信队列 DLQ 兜底（见 {@code VisitorEventConsumer}）。
 */
// 【注解】@SpringBootApplication：Spring Boot 顶层组合启动注解，负责开启自动装配并扫描 me.eneisyou.sp_svc_visitor_mybatis 包下全部组件。
//   程序从下方 main 方法进入后，容器会自动装配虚拟线程版 Tomcat、MyBatis 4 SqlSessionFactory、Spring JDBC 事务管理器、Liquibase 与 RabbitMQ，
//   同时保持启动类纯净，把 @EnableAsync 与 @EnableResilientMethods 隔离在 VisitorResilienceConfig 配置类中。
@SpringBootApplication
public class VisitorMybatisApplication {

    /**
     * 程序从命令行或容器入口启动的主方法，负责创建 Spring 容器并监听 8182（或环境变量 PORT 指定的）HTTP 端口。
     */
    public static void main(String[] args) {
        SpringApplication.run(VisitorMybatisApplication.class, args);
    }
}
