package me.eneisyou.sp_svc_resume_jpa;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/// 【文件定位】纯 JPA 简历业务模块独立测试启动类（sp_svc_resume_jpa/src/test/java/.../ResumeJpaTestApplication.java）
///
/// - 所属层级：测试专用启动引导类（仅存在于 `src/test/java`，绝不打入生产 JAR）。
/// - 【作用与原理】
///   模块化单体生产运行时由唯一的 `sp_app_flsp/.../FlspMonolithApplication` 统一装配启动；
///   在独立模块 UT（`@SpringBootTest` / `@DataJpaTest`）与 Testcontainers IT 中，
///   由本测试启动类作为 `@SpringBootConfiguration` 锚点，确保本模块依然能零耦合单独跑全套自动化测试。
@SpringBootApplication
public class ResumeJpaTestApplication {
}
