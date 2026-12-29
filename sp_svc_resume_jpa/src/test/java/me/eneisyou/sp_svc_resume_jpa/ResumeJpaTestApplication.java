// 声明本测试引导类所属根包，使其组件与实体扫描范围覆盖整个 me.eneisyou.sp_svc_resume_jpa 业务模块
package me.eneisyou.sp_svc_resume_jpa;

// 引入 Spring Boot 应用启动组合注解（组合了 @SpringBootConfiguration、@EnableAutoConfiguration、@ComponentScan）
import org.springframework.boot.autoconfigure.SpringBootApplication;

/// 【文件定位】纯 JPA 简历模块独立测试引导类（`sp_svc_resume_jpa/src/test/java/me/eneisyou/sp_svc_resume_jpa/ResumeJpaTestApplication.java`）
///
/// - 所属层级：测试专用引导锚点（仅存在于 `src/test/java`，绝不打入本模块生产 JAR）。
/// - 【作用与原理】
///   `sp_svc_resume_jpa` 是纯 `java-library` 业务实现库，生产源码 `src/main/java` 不放 `@SpringBootApplication` 启动类；
///   当本模块独立运行 `@SpringBootTest`（`ResumeJpaControllerTest`、`ResumeJpaServiceTest`、`ResumeJpaSystemIntegrationTest`）
///   或 `@DataJpaTest`（`ResumeJpaRepositorySliceTest`）时，Spring Test 框架自动定位到本包内的本引导类作为
///   `@SpringBootConfiguration` 配置锚点，从而完成 `@Entity` 扫描、`JpaRepository` 扫描、Liquibase 与自动装配。
/// - 【避坑提醒】
///   本类上刻意不贴 `@EnableCaching`（已拆入独立的 `config/ResumeCacheConfig.java`），
///   防止 `@DataJpaTest` 持久层切片测试因为不装配 `CacheManager` 而报错。
/// - 【生产装配去向】
///   真正构建上线镜像的生产引导类位于 `sp_app_flsp_jpa/src/main/java/me/eneisyou/sp_app_flsp_jpa/FlspJpaApplication.java`，
///   它统一扫描并装配 JPA 线的 4 个业务模块（简历 + 访客 + 数字分身 + 管理后台）。
// 【注解】@SpringBootApplication（来自 Spring Boot）：
//   1. 作用与效果：提供 `@SpringBootConfiguration` 锚点并开启自动配置与本包下的组件/实体/仓储扫描。
//   2. 等效替代：同时写 `@SpringBootConfiguration` + `@EnableAutoConfiguration` + `@ComponentScan`；使用组合注解最简洁规范。
@SpringBootApplication
public class ResumeJpaTestApplication {
    // 测试引导类仅用于给 @SpringBootTest 和 @DataJpaTest 提供配置锚点，无需编写 main 方法
}
