// 声明本测试引导类所属根包，使其组件扫描范围覆盖整个 me.eneisyou.sp_svc_resume_mybatis 业务模块
package me.eneisyou.sp_svc_resume_mybatis;

// 引入 Spring Boot 应用启动组合注解（包含 @SpringBootConfiguration、@EnableAutoConfiguration、@ComponentScan）
import org.springframework.boot.autoconfigure.SpringBootApplication;

/// 【文件定位】纯 MyBatis 简历模块独立测试引导类（`sp_svc_resume_mybatis/src/test/java/me/eneisyou/sp_svc_resume_mybatis/ResumeMybatisTestApplication.java`）
///
/// - 所属层级：测试专用引导锚点（仅存在于 `src/test/java`，绝不打入本模块生产 JAR）。
/// - 【作用与原理】
///   因为 `sp_svc_resume_mybatis` 是纯 `java-library` 业务实现库，生产源码 `src/main/java` 中刻意不放 `@SpringBootApplication` 启动类；
///   当本模块独立运行单元测试（`ResumeMybatisControllerTest`、`ResumeMybatisServiceTest`）和真实 PostgreSQL 集成测试
///   （`ResumeMybatisSystemIntegrationTest`）时，`@SpringBootTest` 会向上查找本包中的 `@SpringBootConfiguration` 配置锚点，
///   由本类触发组件扫描（发现本模块的 Controller、Service、Manager、Config 与 4 个 `@Mapper`）以及自动装配
///   （加载 `sp_lib_config` 的 `GlobalExceptionHandler`、`AuditAspect` 与 MyBatis/Liquibase）。
/// - 【生产装配去向】
///   真正部署上线的生产引导类位于 `sp_app_flsp_mybatis/src/main/java/me/eneisyou/sp_app_flsp_mybatis/FlspMybatisApplication.java`，
///   它统一扫描并组装 MyBatis 线的 4 个业务模块（简历 + 访客 + 数字分身 + 管理后台）。
// 【注解】@SpringBootApplication（来自 Spring Boot）：
//   1. 作用与效果：组合开启 `@SpringBootConfiguration`、`@EnableAutoConfiguration` 与 `@ComponentScan`（默认扫描当前包 `me.eneisyou.sp_svc_resume_mybatis` 及其全部子包）。
//   2. 等效替代：同时标注 `@SpringBootConfiguration` + `@EnableAutoConfiguration` + `@ComponentScan`；使用 `@SpringBootApplication` 是测试配置锚点的最简标准写法。
@SpringBootApplication
public class ResumeMybatisTestApplication {
    // 测试引导类仅向 @SpringBootTest 提供配置锚点，不需要编写 main 方法
}
