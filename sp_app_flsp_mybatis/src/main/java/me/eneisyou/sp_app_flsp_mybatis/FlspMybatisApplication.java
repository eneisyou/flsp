package me.eneisyou.sp_app_flsp_mybatis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/// 【文件定位】MyBatis 路线模块化单体可执行启动类（sp_app_flsp_mybatis/.../FlspMybatisApplication.java）
///
/// - 所属层级：后端模块化单体总装入口层（打包输出 `sp-app-flsp-mybatis` OCI 镜像，默认部署至 GCP Cloud Run）。
/// - 【作用与原理】
///   按照日本 SIer 主流模块化单体（モジュラーモノリス）实践，将 4 个 MyBatis/VT/Vendor 业务域库与 2 个公共底座库
///   装配进同一个无状态 JVM 25 进程内运行：
///   1. `@SpringBootApplication(scanBasePackages = "me.eneisyou")`：
///      扫描静态装入的 `sp_svc_resume_mybatis`、`sp_svc_visitor_mybatis`、`sp_svc_twin_vt` 与 `sp_svc_admin_vendor`；
///   2. `@AutoConfigurationPackage(basePackages = "me.eneisyou")`：
///      扩大自动配置根包范围，确保 MyBatis 4.0.1 能够扫描并注册全部业务域 `@Mapper` 接口代理；
///   3. 公共 `@Order(1)` API 安全链由 `sp_lib_config` 中的 `MonolithApiSecurityAutoConfiguration` 按配置自动激活。
/// - 【依赖来源】
///   - 静态模块清单：`sp_app_flsp_mybatis/build.gradle.kts`；
///   - 运行期配置：`sp_app_flsp_mybatis/src/main/resources/application.yaml`；
///   - 生产云编排：`infra/gcp/services.tf`（Cloud Run 服务名与镜像名均为 `sp-app-flsp-mybatis`）。
/*
【调用链路】MyBatis 路线模块化单体内部协作全景（部署于 GCP Cloud Run）
@startuml
skinparam shadowing false
actor "Flutter Web / 访客" as User
actor "管理员浏览器" as Admin
node "单容器 sp-app-flsp-mybatis (JVM 25 + 虚拟线程)" {
  component "MonolithApiSecurityAutoConfiguration\n(@Order(1) /api/**, /internal/events/**)" as ApiSec
  component "AdminSecurityConfig\n(@Order(2) /admin/** + CSRF)" as AdminSec
  package "sp_svc_admin_vendor" {
    component "Thymeleaf SSR + Tailwind/HTMX/Alpine" as AdminMod
  }
  package "sp_svc_twin_vt" {
    component "AI 数字分身 (VT + ScopedValue)" as TwinMod
  }
  package "sp_svc_resume_mybatis" {
    component "简历与作品集 (MyBatis 4.0.1)" as ResumeMod
  }
  package "sp_svc_visitor_mybatis" {
    component "访客留言与邀约 (MyBatis 4.0.1)" as VisitorMod
  }
}
database "GCP Cloud SQL PostgreSQL 17\n(resume / visitor / twin Schema)" as PG
database "GCP Memorystore Redis\n(缓存 / Twin 会话 / Spring Session)" as Redis
cloud "GCP Pub/Sub" as Bus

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
public class FlspMybatisApplication {

    /// 【作用与原理】JVM 进程启动入口：启动内嵌虚拟线程 Tomcat、执行 Liquibase 双 Schema 迁移、
    /// 连接托管 PostgreSQL 17 与托管 Redis，并初始化 4 个静态装配的 MyBatis/VT/Vendor 业务域模块。
    /// 【调用链路】生产由 `bootBuildImage` / `docker/Dockerfile.jvm` 启动；本地预览由 `./gradlew :sp_app_flsp_mybatis:bootRun` 启动。
    public static void main(String[] args) {
        SpringApplication.run(FlspMybatisApplication.class, args);
    }
}
