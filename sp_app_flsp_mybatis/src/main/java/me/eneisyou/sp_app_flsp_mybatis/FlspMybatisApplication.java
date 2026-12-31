// 声明 MyBatis 路线模块化单体可执行启动类所属包路径
package me.eneisyou.sp_app_flsp_mybatis;

// 导入 SpringApplication 启动引导器，用于初始化应用上下文并启动内嵌 Tomcat 容器
import org.springframework.boot.SpringApplication;
// 导入 @AutoConfigurationPackage 注解，显式扩展自动配置根扫描包，使 MyBatis 能跨子模块发现所有 @Mapper 接口
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
// 导入 @SpringBootApplication 组合注解，开启 Spring Boot 自动装配与跨模块组件扫描
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【文件定位】MyBatis 路线模块化单体可执行启动类（{@code sp_app_flsp_mybatis/src/main/java/me/eneisyou/sp_app_flsp_mybatis/FlspMybatisApplication.java}）
 *
 * - 所属层级：后端模块化单体总装入口层（打包输出无状态 OCI 镜像 {@code sp-app-flsp-mybatis}，部署至 GCP Cloud Run）。
 * - 【作用与原理】
 *   按照日本 SIer 主流模块化单体（モジュラーモノリス）工程架构，把 4 个 MyBatis / VT / Vendor 业务域库
 *   与 2 个公共底座库（{@code ja_lib_common}、{@code sp_lib_config}）静态装配进同一个无状态 JVM 25 进程运行：
 *   1. {@code @SpringBootApplication(scanBasePackages = "me.eneisyou")}：
 *      扫描类路径中静态装入的 {@code sp_svc_resume_mybatis}、{@code sp_svc_visitor_mybatis}、{@code sp_svc_twin_vt}、
 *      {@code sp_svc_admin_vendor} 以及 {@code sp_lib_config} 下的全部 Spring 组件；
 *   2. {@code @AutoConfigurationPackage(basePackages = "me.eneisyou")}：
 *      把 Spring Boot 自动配置默认扫描根包从 {@code me.eneisyou.sp_app_flsp_mybatis} 扩大到整个 {@code me.eneisyou}，
 *      确保 MyBatis Spring Boot Starter 4.0.1 的自动扫描器能够跨子模块发现并代理全部 {@code @Mapper} 接口；
 *   3. 公共 {@code @Order(1)} REST API 安全链由 {@code sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java}
 *      读取 {@code sp_app_flsp_mybatis/src/main/resources/application.yml} 的开关后自动装配，与管理台 {@code @Order(2)} 安全链互补。
 * - 【依赖来源】
 *   - 静态模块装配清单：{@code sp_app_flsp_mybatis/pom.xml}；
 *   - 运行期主配置：{@code sp_app_flsp_mybatis/src/main/resources/application.yml}；
 *   - 数据库迁移清单：{@code sp_app_flsp_mybatis/src/main/resources/db/changelog/db.changelog-master.yml}；
 *   - 生产云编排：{@code infra/gcp/services.tf}（Cloud Run 服务名与容器镜像名统一为 {@code sp-app-flsp-mybatis}）。
 */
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
// 【注解】@SpringBootApplication(scanBasePackages = "me.eneisyou")（来自 Spring Boot）：
//   - 实际效果：组合开启 @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan("me.eneisyou")，
//     由于本启动类位于 me.eneisyou.sp_app_flsp_mybatis 子包下，若不显式指定 scanBasePackages = "me.eneisyou"，
//     Spring 默认只扫描当前子包而漏掉同级的 4 个 sp_svc_* 业务域包。
//   - 等效写法：分别标注 @SpringBootConfiguration、@EnableAutoConfiguration 与 @ComponentScan(basePackages = "me.eneisyou")。
//   - 选择原因：一行组合注解即可声明单体总装扫描根路径，与兄弟总装入口 FlspJpaApplication 保持严格对称。
@SpringBootApplication(scanBasePackages = "me.eneisyou")
// 【注解】@AutoConfigurationPackage(basePackages = "me.eneisyou")（来自 Spring Boot）：
//   - 实际效果：覆写 Spring Boot 自动配置默认记录的包路径列表（AutoConfigurationPackages），让 MyBatis AutoConfiguration
//     在跨模块包名下自动扫描注册 sp_svc_resume_mybatis/mapper/* 与 sp_svc_visitor_mybatis/mapper/* 的全部 @Mapper 代理。
//   - 等效写法：在启动类上显式使用 MyBatis 专有注解 @MapperScan({"me.eneisyou.sp_svc_resume_mybatis.mapper", "me.eneisyou.sp_svc_visitor_mybatis.mapper"})。
//   - 选择原因：@AutoConfigurationPackage 不与具体 ORM 框架注解耦合，且同时兼容未来任意依赖 AutoConfigurationPackages 的 Starter。
@AutoConfigurationPackage(basePackages = "me.eneisyou")
public class FlspMybatisApplication {

    /**
     * 【作用与原理】JVM 进程标准启动入口：拉起 Spring Boot 4.2 应用上下文、启用 Java 25 虚拟线程 Tomcat、
     * 执行 Liquibase 双 Schema 迁移、建立云托管 PostgreSQL 17 与 Redis 连接，并对外暴露 REST API 与 Vendor SSR 管理台。
     * 【调用链路】生产镜像由 {@code spring-boot:build-image}（{@code .github/workflows/sit.yml}）或备选 {@code docker/Dockerfile.jvm} 启动；
     * 本地按需预览可执行 {@code ./mvnw -pl sp_app_flsp_mybatis -am test-compile spring-boot:run -DskipTests}。
     *
     * @param args 由容器入口命令或 {@code ./mvnw -pl sp_app_flsp_mybatis -am test-compile spring-boot:run -DskipTests -Dspring-boot.run.arguments=...} 传入的命令行启动参数数组
     *             （例如 {@code --spring.profiles.active=...}），将原样转交 {@code SpringApplication.run(...)} 解析。
     */
    public static void main(
            // 形参 args：由 JVM 进程命令行传入的启动参数数组，交由 SpringApplication 解析命令行属性覆盖
            String[] args) {
        // 引导并启动 MyBatis 路线模块化单体 Spring 容器
        SpringApplication.run(FlspMybatisApplication.class, args);
    }
}
