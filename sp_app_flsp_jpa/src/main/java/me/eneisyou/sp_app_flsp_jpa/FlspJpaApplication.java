package me.eneisyou.sp_app_flsp_jpa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/// 【文件定位】JPA 路线模块化单体可执行启动类（sp_app_flsp_jpa/.../FlspJpaApplication.java）
///
/// - 所属层级：后端模块化单体总装入口层（打包输出 `sp-app-flsp-jpa` OCI 镜像，默认部署至阿里云函数计算 FC 3.0）。
/// - 【作用与原理】
///   与 `sp_app_flsp_mybatis` 组成严格对称的对照模块化单体，将 4 个 JPA/Resilience4j/Vanilla 业务域库装配进单一无状态进程：
///   1. `@SpringBootApplication(scanBasePackages = "me.eneisyou")`：
///      扫描静态装入的 `sp_svc_resume_jpa`、`sp_svc_visitor_jpa`、`sp_svc_twin_r4j` 与 `sp_svc_admin_vanilla`；
///   2. `@AutoConfigurationPackage(basePackages = "me.eneisyou")`：
///      扩大自动配置根包范围，让 Spring Data JPA 自动扫描跨模块 `@Entity` 与 Repository 接口；
///   3. 公共 `@Order(1)` API 安全链由 `sp_lib_config` 中的 `MonolithApiSecurityAutoConfiguration` 按配置自动激活。
/// - 【依赖来源】
///   - 静态模块清单：`sp_app_flsp_jpa/build.gradle.kts`；
///   - 运行期配置：`sp_app_flsp_jpa/src/main/resources/application.yaml`；
///   - 生产云编排：`infra/aliyun/services.tf`（阿里云 FC 3.0 函数名与镜像名均为 `sp-app-flsp-jpa`）。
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
@SpringBootApplication(scanBasePackages = "me.eneisyou")
@AutoConfigurationPackage(basePackages = "me.eneisyou")
public class FlspJpaApplication {

    /// 【作用与原理】JVM 进程启动入口：启动内嵌虚拟线程 Tomcat、执行 Liquibase 迁移与 Hibernate Schema 强校验、
    /// 连接托管 PostgreSQL 17 与托管 Redis，并初始化 4 个静态装配的 JPA/Resilience4j/Vanilla 业务域模块。
    /// 【调用链路】生产由 `bootBuildImage` / `docker/Dockerfile.jvm` 启动；本地预览由 `./gradlew :sp_app_flsp_jpa:bootRun` 启动。
    public static void main(String[] args) {
        SpringApplication.run(FlspJpaApplication.class, args);
    }
}
