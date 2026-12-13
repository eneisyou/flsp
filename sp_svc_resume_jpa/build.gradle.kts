// ==============================================================================
// 【文件定位】纯 Spring Data JPA 版简历业务域模块构建脚本（sp_svc_resume_jpa/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：后端简历业务域实现库（静态装入 `sp_app_flsp_jpa`，不单独产出 Docker 镜像）。
// - 【作用与原理】
//   本模块是全站个人简历与作品集内容域的「纯 Spring Data JPA 版本」，与 `sp_svc_resume_mybatis` 组成严格控制变量的对照实现：
//   1. 完全不引入 MyBatis，4 张业务表全部交给 Spring Data JPA 实体与 Repository 读写；
//   2. 通过 `@Version` 实现 Hibernate 自动乐观锁，通过 JPQL `@Query` 实现多条件筛选与 `GROUP BY` 聚合报表；
//   3. 实现公共契约 `ResumeModuleApi`，配套 Spring Cache 抽象（生产 Redis 客户端由 `sp_app_flsp_jpa` 提供）与进程内刷新事件；
//   4. 配套四层自动化测试：Service 单元测试 + MockMvc 切片 + `@DataJpaTest` 持久层切片 + Testcontainers 真实 PostgreSQL 17 ITa。
// - 【调用链路】
//   * 顶部显式领取 `me.eneisyou.put-tool`、`me.eneisyou.put-lint` 与 `me.eneisyou.sit-test`；
//   * 由 `sp_app_flsp_jpa/build.gradle.kts` 静态装入 JPA 路线单体镜像（部署至阿里云 FC 3.0）。
// ==============================================================================

plugins {
    id("me.eneisyou.put-tool")
    id("me.eneisyou.put-lint")
    id("me.eneisyou.sit-test")
}

dependencies {
    // ==========================================================================
    // 【分区】一、Web 接口、入参校验与切面审计依赖
    // ==========================================================================
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.aspectj)

    // ==========================================================================
    // 【分区】二、纯 Spring Data JPA 持久层与 Liquibase 迁移（严禁引入 MyBatis）
    // ==========================================================================
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.spring.boot.starter.liquibase)

    // ==========================================================================
    // 【分区】三、声明式缓存抽象与轻量 OpenAPI 注解
    // ==========================================================================
    // 仅依赖 Spring Cache 抽象；底层 Redis 实现由总装应用 `sp_app_flsp_jpa` 统一装配
    implementation(libs.spring.boot.starter.cache)
    // 仅依赖轻量 `@Tag` / `@Operation` 纯注解包；完整 Swagger UI 由总装应用（`me.eneisyou.sit-build`）统一暴露
    implementation(libs.swagger.annotations.jakarta)

    // ==========================================================================
    // 【分区】四、分层测试数据库驱动与真容器集成测试依赖
    // ==========================================================================
    testRuntimeOnly(libs.h2)
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testImplementation(libs.spring.boot.starter.data.jpa.test)

    // `src/integrationTest` 真库 ITa 才加载 PostgreSQL 17 驱动与 Testcontainers（生产驱动由 `sp_app_flsp_jpa` 统一声明）
    "integrationTestRuntimeOnly"(libs.postgresql)
    "integrationTestImplementation"(libs.spring.boot.testcontainers)
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
}
