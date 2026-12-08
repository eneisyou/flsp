package me.eneisyou.sp_svc_visitor_mybatis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【文件定位】访客互动与统计微服务启动入口类（sp_svc_visitor_mybatis/.../VisitorMybatisApplication.java）
 * <p>
 * - 所属层级：访客互动领域微服务（纯 MyBatis 4.0.1 对照版本，默认端口 8182）-> 应用启动入口层。
 * - 【作用与原理】
 *   负责引导 Spring Boot 4 启动容器并监听 8182 端口（或环境变量 {@code PORT} 指定的端口），
 *   串联本模块的五大核心实战能力：
 *   <ol>
 *     <li>纯 MyBatis 4.0.1 注解式 SQL 映射、插入后自增主键自动回填、数据库级原子 {@code @Update} 防高并发丢赞；</li>
 *     <li>Java 25 虚拟线程搭配正式特性 {@code ScopedValue}（见 {@code VisitorTraceContext}）安全传递全链路追踪编号；</li>
 *     <li>Spring Framework 7 原生并发保护 {@code @ConcurrencyLimit(20)}（见 {@code VisitorResilienceConfig}），保护数据库连接池；</li>
 *     <li>Spring {@code @Transactional} 全景实战：在纯 JDBC {@code DataSourceTransactionManager} 下完整运行只读查询优化、
 *         全异常回滚、独立 {@code REQUIRES_NEW} 审计子事务以及事务提交后虚拟线程异步发消息；</li>
 *     <li>六边形端口 + CNCF CloudEvents 1.0 Serverless 异步事件发布与 HTTP Push 幂等接收（见 {@code VisitorEventPublisher} 与 {@code VisitorEventPushController}）。</li>
 *   </ol>
 * - 【对比学习】
 *   与 {@code sp_svc_visitor_jpa}（默认端口 8082）相比，本服务彻底移除了 JPA 与 Hibernate 依赖，
 *   但对外提供的 8 个 REST 接口路径、入参校验规则、统一返回格式以及三张物理表完全一致，方便直接横向对比。
 * - 【调用链路】
 *   JVM 执行 {@link #main(String[])} -> Spring Boot 自动装配内嵌虚拟线程 Tomcat、MyBatis 4 {@code SqlSessionFactory}、
 *   {@code DataSourceTransactionManager}、Liquibase 与 {@code sp_lib_config} 公共自动配置 -> 扫描并注册本包下全部业务组件与 {@code @Mapper} 代理 Bean。
 */
// 【注解】@SpringBootApplication（Spring Boot 组合启动注解，等价于 @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan）：
//   触发自动配置并扫描 me.eneisyou.sp_svc_visitor_mybatis 包及其子包下的所有控制器、服务、配置类与 MyBatis 映射器。
// 【规则级别】[工程规范] 启动类保持简洁，不直接堆叠 @EnableAsync 和 @EnableResilientMethods，而是拆到 VisitorResilienceConfig 中，
//   避免局部切片测试误加载无关的后台代理组件。
@SpringBootApplication
public class VisitorMybatisApplication {

    /**
     * 【作用与原理】程序从命令行或容器入口启动的主方法，负责创建 Spring 容器并对外提供 HTTP 服务。
     */
    public static void main(String[] args) {
        SpringApplication.run(VisitorMybatisApplication.class, args);
    }
}
