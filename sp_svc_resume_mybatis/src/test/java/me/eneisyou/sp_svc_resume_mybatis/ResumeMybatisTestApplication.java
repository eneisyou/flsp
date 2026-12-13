package me.eneisyou.sp_svc_resume_mybatis;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/// 【文件定位】纯 MyBatis 简历业务模块独立测试启动类（sp_svc_resume_mybatis/src/test/java/.../ResumeMybatisTestApplication.java）
///
/// - 所属层级：测试专用启动引导类（仅存在于 `src/test/java`，绝不打入生产 JAR）。
/// - 【作用与原理】
///   供本模块独立单元测试与 Testcontainers PostgreSQL 集成测试作为 `@SpringBootConfiguration` 锚点使用，
///   生产环境则由唯一总装应用 `sp_app_flsp` 统一装配本业务模块。
@SpringBootApplication
public class ResumeMybatisTestApplication {
}
