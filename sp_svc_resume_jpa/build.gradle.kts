// ==============================================================================
// 【L1 文件定位】纯 Spring Data JPA 版简历微服务构建脚本（sp_svc_resume_jpa，默认监听端口 8081）
// ------------------------------------------------------------------------------
// - 职责：本服务是全站个人简历与作品集内容中枢的「纯 Spring Data JPA 实现版本」，与旁边的
//   sp_svc_resume_mybatis 组成 100% 控制变量的双服务教学对照实验：
//   1) 本模块彻底移除了 mybatis-spring-boot-starter，4 张业务表（t_profile / t_experience /
//      t_project / t_skill）全部由 Spring Data JPA 实体与 Repository 接管；
//   2) 在 ProjectEntity 上使用 @Version 实现 Hibernate 自动乐观锁，与 MyBatis 版本的手写 CAS
//      更新语句形成一对一对照；
//   3) 在 SkillRepository 上使用 JPQL @Query 完成动态条件筛选与 GROUP BY 分类聚合统计报表；
//   4) 保留独立的 ResumeCacheManager 声明式缓存、ResumeEventPublisher 事件广播与平台线程池；
//   5) 配齐四层自动化测试金字塔：业务集成测试 + MockMvc 接口测试 + @DataJpaTest 持久层切片测试
//      + Testcontainers 真实 PostgreSQL 17 容器端到端测试。
// - 上下游引用：
//   * 根目录 build.gradle.kts 已自动按 sp_svc_ 前缀为本模块注入 ja_lib_common、sp_lib_config、
//     Actuator 健康探针、Spring Boot 打包插件以及 GraalVM 原生镜像构建插件；
//   * 对外暴露的 /api/v1/resume/* 接口由前端 fl_app_client、AI 数字分身 sp_svc_twin 以及
//     管理后台 sp_svc_admin 通过标准 REST 契约调用。
// ==============================================================================

dependencies {
    // --------------------------------------------------------------------------
    // 【L2 Web 接口、参数校验与切面审计依赖】
    // --------------------------------------------------------------------------
    // 引入 Spring Boot 4 模块化 WebMVC 启动器，提供内嵌 Tomcat 容器与 REST 路由分发能力
    implementation(libs.spring.boot.starter.webmvc)
    // 引入参数校验启动器，让 Controller 上的 @Valid 能够触发 Hibernate Validator 拦截非法请求
    implementation(libs.spring.boot.starter.validation)
    // 引入 AspectJ 切面启动器，激活 sp_lib_config 自动装配的 @AuditLog 耗时统计与操作日志拦截
    implementation(libs.spring.boot.starter.aspectj)

    // --------------------------------------------------------------------------
    // 【L2 纯 Spring Data JPA 持久层引擎（本模块严禁引入 MyBatis，保持 100% 控制变量）】
    // --------------------------------------------------------------------------
    // 引入 Spring Data JPA 与 Hibernate 核心启动器，统一负责全部 4 张简历表的对象关系映射、
    // 脏检查自动更新、JPQL 面向对象查询以及 @Version 乐观锁并发保护
    implementation(libs.spring.boot.starter.data.jpa)

    // --------------------------------------------------------------------------
    // 【L2 数据库版本迁移、声明式缓存、消息队列与在线接口文档】
    // --------------------------------------------------------------------------
    // 引入 Liquibase 数据库迁移启动器，启动时按 YAML 变更集自动建表、升级列并校验脚本指纹，
    // 生产环境坚决不让 Hibernate 自动改表结构
    implementation(libs.spring.boot.starter.liquibase)

    // 引入声明式缓存与 Redis 数据访问启动器，供 ResumeCacheManager 的 @Cacheable/@CacheEvict
    // 在本地内存缓存（simple）与分布式 Redis 缓存之间通过配置一键切换
    implementation(libs.spring.boot.starter.cache)
    implementation(libs.spring.boot.starter.data.redis)

    // 引入 RabbitMQ 客户端启动器，供 ResumeEventPublisher 在简历数据变更后广播通知下游 AI 服务
    implementation(libs.spring.boot.starter.rabbitmq)

    // 引入 OpenAPI 3 与 Swagger UI 组件，服务启动后可直接打开 http://localhost:8081/swagger-ui.html 调试接口
    implementation(libs.springdoc.openapi.webmvc)

    // --------------------------------------------------------------------------
    // 【L2 数据库 JDBC 驱动（编译期不直接引用具体驱动类，使用 runtimeOnly 隔离耦合）】
    // --------------------------------------------------------------------------
    // 生产与本地 Docker Compose 环境运行期加载 PostgreSQL 17 官方 JDBC 驱动
    runtimeOnly(libs.postgresql)
    // 单元测试与切片测试在运行期加载 H2 内存数据库驱动（开启 PostgreSQL 语法兼容模式）
    testRuntimeOnly(libs.h2)

    // --------------------------------------------------------------------------
    // 【L2 四层自动化测试金字塔依赖（Web 切片 + JPA 切片 + Testcontainers 真库容器）】
    // --------------------------------------------------------------------------
    // 提供 Spring Boot 4 独立拆分出来的 MockMvc 自动配置注解（AutoConfigureMockMvc）
    testImplementation(libs.spring.boot.starter.webmvc.test)
    // 提供 Spring Boot 4 独立拆分出来的 @DataJpaTest 持久层切片测试能力（仅本 JPA 模块引入）
    testImplementation(libs.spring.boot.starter.data.jpa.test)
    // 提供 @ServiceConnection 自动把 Testcontainers 容器动态端口与账号注入数据源，免写样板配置
    testImplementation(libs.spring.boot.testcontainers)
    // 提供 JUnit 5 的 @Testcontainers 与 @Container 容器生命周期管理扩展
    testImplementation(libs.testcontainers.junit.jupiter)
    // 提供真实的 PostgreSQL 17 Docker 容器封装类，用于在端到端集成测试中消除 H2 方言差异
    testImplementation(libs.testcontainers.postgresql)
}
