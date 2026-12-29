// 声明 JPA 路线模块化单体可执行启动类所属包路径
package me.eneisyou.sp_app_flsp_jpa;

// 导入 SpringApplication 启动引导器，用于初始化应用上下文并启动内嵌 Tomcat 容器
import org.springframework.boot.SpringApplication;
// 导入 @AutoConfigurationPackage 注解，显式扩展自动配置根扫描包，使 Spring Data JPA 能跨模块发现 @Entity 与 Repository
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
// 导入 @SpringBootApplication 组合注解，开启 Spring Boot 自动装配与跨模块组件扫描
import org.springframework.boot.autoconfigure.SpringBootApplication;

/// 【文件定位】JPA 路线模块化单体可执行启动类（`sp_app_flsp_jpa/src/main/java/me/eneisyou/sp_app_flsp_jpa/FlspJpaApplication.java`）
///
/// - 所属层级：后端模块化单体总装入口层（打包输出无状态 OCI 镜像 `sp-app-flsp-jpa`，部署至阿里云函数计算 FC 3.0）。
/// - 【作用与原理】
///   与 `sp_app_flsp_mybatis/src/main/java/me/eneisyou/sp_app_flsp_mybatis/FlspMybatisApplication.java`
///   组成 1:1 严格对称的平行模块化单体，把 4 个 JPA / Resilience4j / Vanilla 业务域库与 2 个公共底座库
///   静态装配进同一个无状态 JVM 25 进程运行：
///   1. `@SpringBootApplication(scanBasePackages = "me.eneisyou")`：
///      扫描类路径中静态装入的 `sp_svc_resume_jpa`、`sp_svc_visitor_jpa`、`sp_svc_twin_r4j`、
///      `sp_svc_admin_vanilla` 以及 `sp_lib_config` 下的全部 Spring 组件；
///   2. `@AutoConfigurationPackage(basePackages = "me.eneisyou")`：
///      将自动配置根扫描包从 `me.eneisyou.sp_app_flsp_jpa` 扩大至整个 `me.eneisyou`，
///      让 Spring Data JPA 与 Hibernate 7 自动发现跨模块的 `@Entity` 实体类与 `JpaRepository` 接口；
///   3. 公共 `@Order(1)` REST API 安全链由 `sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java`
///      读取 `sp_app_flsp_jpa/src/main/resources/application.yaml` 的开关后自动装配，与 Vanilla 管理台 `@Order(2)` 安全链互补。
/// - 【依赖来源】
///   - 静态模块装配清单：`sp_app_flsp_jpa/build.gradle.kts`；
///   - 运行期主配置：`sp_app_flsp_jpa/src/main/resources/application.yaml`；
///   - 数据库迁移清单：`sp_app_flsp_jpa/src/main/resources/db/changelog/db.changelog-master.yaml`；
///   - 生产云编排：`infra/aliyun/services.tf`（阿里云 FC 3.0 函数名与镜像名统一为 `sp-app-flsp-jpa`）。
/*
【调用链路】JPA 路线模块化单体内部协作全景（部署于阿里云 FC 3.0）
@startuml
skinparam shadowing false
actor "Flutter Web / 访客" as User
actor "管理员浏览器" as Admin
node "单容器 sp-app-flsp-jpa (JVM 25 + 虚拟线程)" {
  component "MonolithApiSecurityAutoConfiguration\n(@Order(1) /api/**, /internal/events/**)" as ApiSec
  component "AdminSecurityConfig\n(@Order(2) /admin/** + CSRF)" as AdminSec
  package "sp_svc_admin_vanilla" {
    component "Thymeleaf SSR + 原生 CSS/ES JS" as AdminMod
  }
  package "sp_svc_twin_r4j" {
    component "AI 数字分身 (Resilience4j 四件套)" as TwinMod
  }
  package "sp_svc_resume_jpa" {
    component "简历与作品集 (Spring Data JPA)" as ResumeMod
  }
  package "sp_svc_visitor_jpa" {
    component "访客留言与邀约 (Spring Data JPA)" as VisitorMod
  }
}
database "阿里云 RDS PostgreSQL 17\n(resume / visitor / twin Schema)" as PG
database "阿里云 Tair Redis\n(缓存 / Twin 会话 / Spring Session)" as Redis
cloud "阿里云 EventBridge" as Bus

User --> ApiSec : REST /api/v1/**
Admin --> AdminSec : SSR /admin/**
ApiSec --> ResumeMod
ApiSec --> VisitorMod
ApiSec --> TwinMod
AdminSec --> AdminMod
AdminMod --> ResumeMod : 进程内 ResumeModuleApi
AdminMod --> VisitorMod : 进程内 VisitorModuleApi
TwinMod --> ResumeMod : 进程内 ResumeModuleApi
TwinMod --> VisitorMod : 进程内 VisitorModuleApi
ResumeMod ..> TwinMod : 进程内 ResumeUpdatedLocalEvent
ResumeMod --> PG
VisitorMod --> PG
ResumeMod --> Redis
TwinMod --> Redis
AdminSec --> Redis : Spring Session
VisitorMod --> Bus : visitor.invite.created
Bus --> ApiSec : HTTP Push /internal/events/visitor-invite
@enduml
*/
// 【注解】@SpringBootApplication(scanBasePackages = "me.eneisyou")（来自 Spring Boot）：
//   - 实际效果：组合开启 @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan("me.eneisyou")，
//     由于本启动类位于 me.eneisyou.sp_app_flsp_jpa 子包下，显式扩大扫描范围才能装配同级的 4 个 sp_svc_* 业务库。
//   - 等效写法：分别声明 @SpringBootConfiguration、@EnableAutoConfiguration 与 @ComponentScan("me.eneisyou")。
//   - 选择原因：复合注解简洁明了，与兄弟总装入口 FlspMybatisApplication 保持 1:1 对称。
@SpringBootApplication(scanBasePackages = "me.eneisyou")
// 【注解】@AutoConfigurationPackage(basePackages = "me.eneisyou")（来自 Spring Boot）：
//   - 实际效果：将 Spring Boot 自动配置默认基包扩大为 me.eneisyou，让 Hibernate 7 实体扫描与 Spring Data JPA
//     Repository 自动装配同时覆盖 sp_svc_resume_jpa 与 sp_svc_visitor_jpa 两个子模块的包路径。
//   - 等效写法：分别使用 JPA 专有注解 @EntityScan("me.eneisyou") 与 @EnableJpaRepositories("me.eneisyou")。
//   - 选择原因：@AutoConfigurationPackage 一次性对实体扫描、Repository 扫描及其他所有依赖基包的 Starter 生效，且与 MyBatis 启动类保持同款声明。
@AutoConfigurationPackage(basePackages = "me.eneisyou")
public class FlspJpaApplication {

    /// 【作用与原理】JVM 进程标准启动入口：拉起 Spring Boot 4.2 应用上下文、启用 Java 25 虚拟线程 Tomcat、
    /// 执行 Liquibase 三 Schema 迁移、触发 Hibernate `ddl-auto: validate` 强校验、连接托管 PostgreSQL 17 与托管 Redis，
    /// 并对外暴露 REST API 与纯原生 Vanilla SSR 管理台。
    /// 【调用链路】生产镜像由 `bootBuildImage`（`.github/workflows/sit.yaml`）或备选 `docker/Dockerfile.jvm` 启动；
    /// 本地按需预览可执行 `./gradlew :sp_app_flsp_jpa:bootRun`。
    ///
    /// @param args 由容器启动命令或 `./gradlew :sp_app_flsp_jpa:bootRun --args=...` 传入的命令行参数数组，
    ///             将原样转交 `SpringApplication.run(...)` 解析。
    public static void main(
            // 形参 args：由 JVM 启动命令行传入的参数数组，交由 SpringApplication 解析命令行属性覆盖
            String[] args) {
        // 引导并启动 JPA 路线模块化单体 Spring 容器
        SpringApplication.run(FlspJpaApplication.class, args);
    }
}
