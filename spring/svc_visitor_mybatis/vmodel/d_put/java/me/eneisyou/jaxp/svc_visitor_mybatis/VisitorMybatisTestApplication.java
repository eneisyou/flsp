// 声明本测试引导类所属根包，使其组件扫描范围覆盖整个 me.eneisyou.jaxp.svc_visitor_mybatis 业务模块
package me.eneisyou.jaxp.svc_visitor_mybatis;

// 引入 Spring Boot 应用启动组合注解（包含 @SpringBootConfiguration、@EnableAutoConfiguration、@ComponentScan）
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【文件定位】纯 MyBatis 访客模块独立测试引导类（{@code spring/svc_visitor_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/svc_visitor_mybatis/VisitorMybatisTestApplication.java}）
 *
 * - 所属层级：测试专用引导锚点（仅存在于 {@code put/java}，绝不打入本模块生产 JAR）。
 * - 【作用与原理】
 *   {@code svc_visitor_mybatis} 是纯 {@code java-library} 业务实现库，生产源码 {@code src/main/java} 不含启动类；
 *   当本模块独立运行单元测试（{@code VisitorControllerTest}、{@code VisitorServiceTest}）和真库集成测试
 *   （{@code VisitorMybatisSystemIT}）时，{@code @SpringBootTest} 自动定位到同包的本类作为 {@code @SpringBootConfiguration} 锚点，
 *   从而完成组件扫描（Controller、Service、Manager、Config、Event 及 3 个 {@code @Mapper}）与 {@code lib_config} 自动装配。
 * - 【生产装配去向】
 *   生产镜像由 {@code spring/app_mybatis/src/main/java/me/eneisyou/jaxp/app_mybatis/JaxpMybatisApplication.java}
 *   统一装配 MyBatis 线的全部 4 个业务域模块。
 */
// 【注解】@SpringBootApplication（来自 Spring Boot）：
//   1. 作用与效果：提供 `@SpringBootConfiguration` 配置锚点并开启自动配置与本包组件扫描。
//   2. 等效替代：同时标注 `@SpringBootConfiguration` + `@EnableAutoConfiguration` + `@ComponentScan`；组合注解写法最简洁。
@SpringBootApplication
public class VisitorMybatisTestApplication {
    // 测试引导类仅用于给 @SpringBootTest 提供配置锚点，不需要编写 main 方法
}
