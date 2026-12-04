// ==============================================================================
// 【文件定位】纯 Spring Data JPA 版简历微服务构建脚本（sp_svc_resume_jpa/build.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：业务微服务层（默认监听端口 8081）。
// - 【作用与原理】
//   本模块是全站个人简历与作品集内容服务的「纯 Spring Data JPA 版本」，与同级的
//   `sp_svc_resume_mybatis`（纯 MyBatis 版本）组成严格控制变量的对照实验：
//   1. 本模块完全不引入 `mybatis-spring-boot-starter`，4 张业务表（`t_profile`、`t_experience`、
//      `t_project`、`t_skill`）全部交给 Spring Data JPA 实体与 Repository 读写；
//   2. 在 `ProjectEntity` 上通过 `@Version` 实现 Hibernate 自动乐观锁，与 MyBatis 版本手写 CAS
//      条件更新 SQL 形成直接对比；
//   3. 在 `SkillRepository` 上通过 JPQL `@Query` 完成可选多条件筛选与 `GROUP BY` 分类统计报表；
//   4. 保留独立的 `ResumeCacheManager` 声明式缓存、`ResumeEventPublisher` 事件发布器与经典平台线程池；
//   5. 配套四层自动化测试：Service 业务集成测试 + MockMvc 接口测试 + `@DataJpaTest` 持久层切片测试
//      + Testcontainers 真实 PostgreSQL 17 容器端到端测试。
// - 【调用链路】
//   * 依赖上游：根目录 `build.gradle.kts` 已按 `sp_svc_` 前缀自动为本模块加入 `ja_lib_common`、
//     `sp_lib_config`、Actuator 健康检查、Spring Boot 打包插件和 GraalVM 原生构建插件；
//   * 下游调用方：对外暴露的 `/api/v1/resume/*` 接口由 Flutter 客户端 `fl_app_client`、
//     AI 数字分身服务 `sp_svc_twin` 和管理后台 `sp_svc_admin` 通过标准 REST 接口调用。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 【分区】Web 接口、入参校验与切面审计依赖
    // --------------------------------------------------------------------------
    // 【作用与原理】引入 Spring Boot 4 模块化 WebMVC 起步依赖，提供内嵌 Tomcat 服务器和 REST 路由分发能力。
    implementation(libs.spring.boot.starter.webmvc)
    // 【作用与原理】引入参数校验起步依赖，让 Controller 入参上的 `@Valid` 触发 Hibernate Validator 拦截非法字段。
    implementation(libs.spring.boot.starter.validation)
    // 【作用与原理】引入 AspectJ 切面起步依赖，让 `sp_lib_config` 自动注册的 `AuditAspect` 生效，拦截 `@AuditLog` 并打印方法耗时。
    implementation(libs.spring.boot.starter.aspectj)

    // --------------------------------------------------------------------------
    // 【分区】纯 Spring Data JPA 持久层引擎
    // --------------------------------------------------------------------------
    // 【作用与原理】引入 Spring Data JPA 与 Hibernate 起步依赖，负责全部 4 张简历表的实体映射、
    //   脏检查自动生成 UPDATE、JPQL 面向对象查询以及 `@Version` 自动乐观锁。
    // 【对比学习】本模块严禁引入 MyBatis 依赖，确保与 `sp_svc_resume_mybatis` 的对照实验没有任何混用干扰。
    implementation(libs.spring.boot.starter.data.jpa)

    // --------------------------------------------------------------------------
    // 【分区】数据库版本迁移、声明式缓存、消息队列与在线接口文档
    // --------------------------------------------------------------------------
    // 【作用与原理】引入 Liquibase 数据库迁移起步依赖，应用启动时按 YAML 变更集自动建表、加列并校验脚本指纹。
    // 【规则级别】[工程规范] 生产库表结构变更一律交给 Liquibase 管理，不允许 Hibernate 自动改表。
    implementation(libs.spring.boot.starter.liquibase)

    // 【作用与原理】引入声明式缓存与 Redis 起步依赖，供 `ResumeCacheManager` 的 `@Cacheable`/`@CacheEvict`
    //   通过配置在本地内存缓存（`simple`）与分布式 Redis 缓存之间直接切换。
    implementation(libs.spring.boot.starter.cache)
    implementation(libs.spring.boot.starter.data.redis)

    // 【作用与原理】引入 RabbitMQ 客户端起步依赖，供 `ResumeEventPublisher` 在简历数据修改后广播通知下游 AI 服务刷新缓存。
    implementation(libs.spring.boot.starter.rabbitmq)

    // 【作用与原理】引入 OpenAPI 3 与 Swagger UI，服务启动后可直接打开 `http://localhost:8081/swagger-ui.html` 在线调试接口。
    implementation(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 【分区】数据库 JDBC 驱动（使用 runtimeOnly 隔离编译期依赖）
    // --------------------------------------------------------------------------
    // 【作用与原理】业务代码只面向 JDBC 和 JPA 标准接口编程，不直接导入具体数据库驱动类，
    //   因此生产驱动 PostgreSQL 17 声明为 `runtimeOnly`，测试内存库驱动 H2 声明为 `testRuntimeOnly`。
    runtimeOnly(libs.postgresql)
    testRuntimeOnly(libs.h2)

    // --------------------------------------------------------------------------
    // 【分区】四层自动化测试依赖（MockMvc + JPA 切片 + Testcontainers 真实数据库）
    // --------------------------------------------------------------------------
    // 【作用与原理】引入 Spring Boot 4 独立拆分的 WebMVC 测试起步依赖，提供 `@AutoConfigureMockMvc`。
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // 【作用与原理】引入 Spring Boot 4 独立拆分的 JPA 持久层切片测试起步依赖，提供 `@DataJpaTest`（仅 JPA 模块需要）。
    testImplementation(libs.spring.boot.starter.data.jpa.test)
    // 【作用与原理】引入 Spring Boot Testcontainers 集成依赖，通过 `@ServiceConnection` 自动把容器地址和账号注入数据源。
    testImplementation(libs.spring.boot.testcontainers)
    // 【作用与原理】引入 Testcontainers 的 JUnit 5 扩展，支持 `@Testcontainers` 和 `@Container` 管理容器生命周期。
    testImplementation(libs.testcontainers.junit.jupiter)
    // 【作用与原理】引入 PostgreSQL 容器封装类，在端到端集成测试中拉起真实 PostgreSQL 17 实例，消除 H2 与真库的方言差异。
    testImplementation(libs.testcontainers.postgresql)
}
