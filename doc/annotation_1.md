# Spring Boot 4 + Java 25 微服务全生态注解实战手册（2026 版）

> **阅读指南**：本文档以多模块微服务工程为骨架，严格按照 **「工程搭建 → 应用启动 → 请求入站 → 切面拦截 → 业务编排与微服务通信 → 缓存层 → 数据库读写 → 自动化测试」** 的真实请求生命周期展开。每一章均采用 **「先看完整源码，再逐个拆解注解（所属生态/库 + 通俗作用 + 同类可替换注解）」** 的方式编写。
>
> **与本仓库 `flsp` 真实模块的对照关系**：
> - `ja_lib_common`（纯 Java 公共契约）+ `sp_lib_config`（Spring 多 `@AutoConfiguration` 公共配置与 AOP 审计）↔ 手册第 1、3.4、4.1 章
> - `sp_svc_resume`（简历与作品集服务，8081）↔ 第 2、6、7 章（JPA + Liquibase + Redis 缓存 + RabbitMQ 变更广播）
> - `sp_svc_visitor`（访客留言/邀约/统计服务，8082）↔ 第 3、4、5.3、7.3 章（Validation + 限流 + 虚拟线程 + RabbitMQ 死信通知 + MyBatis 统计）
> - `sp_svc_twin`（数字分身服务，8083）↔ 第 5.1、5.2、5.4 章（Spring AI 2.0 `@Tool` + `@HttpExchange` 跨服务调用 + 熔断降级）
> - `sp_svc_admin`（管理后台，8084）↔ 详见新增的 **`doc/annotation_4.md`**（Thymeleaf SSR + Spring Security 7 表单登录 + Liquibase YAML + Serverless/CI-CD）

## 2026 现代 Java 微服务生态版图

在正式看代码之前，先厘清企业级 Spring 开发中各个注解背后的「娘家」（所属生态与依赖库），避免把所有注解混为一谈：

| 生态 / 依赖库                                   | 核心定位                                                                   | 代表注解（示例）                                                                                                                                                                                        |
| :---------------------------------------------- | :------------------------------------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Spring Framework 7 (Core / Web / AOP / AOT)** | 底层基石：IoC 容器、Web MVC、AOP 代理、声明式 HTTP 客户端、Native AOT 提示 | `@Component`, `@RestController`, `@Controller`, `@Transactional`, `@Aspect`, `@HttpExchange`, `@RegisterReflectionForBinding`                                                                           |
| **Spring Boot 4**                               | 自动装配与开箱即用底座：启动器、条件装配、配置绑定、测试与 Buildpacks      | `@SpringBootApplication`, `@AutoConfiguration`, `@ConfigurationProperties`, `@ConditionalOnMissingBean`, `@SpringBootTest`, `@ServiceConnection`                                                        |
| **Spring Data (JPA / Redis)**                   | 统一数据访问抽象层（关系型 ORM 与 NoSQL）                                  | `@Query`, `@Modifying`, `@RedisHash`, `@TimeToLive`                                                                                                                                                     |
| **Spring Security 7**                           | 身份认证与细粒度接口/方法级鉴权（支持 REST JWT 与 Thymeleaf 表单登录）     | `@EnableWebSecurity`, `@EnableMethodSecurity`, `@PreAuthorize`, `@AuthenticationPrincipal`                                                                                                              |
| **Spring Cloud (2025.x / 2026.x)**              | 微服务治理：服务发现、客户端负载均衡、动态配置刷新                         | `@LoadBalanced`, `@RefreshScope`, `@EnableDiscoveryClient`                                                                                                                                              |
| **Spring AI 2.0**                               | 企业级大模型接入、Tool Calling 工具调用、RAG 与记忆管理                    | `@Tool`, `@ToolParam`                                                                                                                                                                                   |
| **Spring AMQP (RabbitMQ)**                      | 轻量化异步消息队列消费、死信队列（DLX/DLQ）与事件驱动解耦                  | `@RabbitListener`, `@RabbitHandler`, `@Payload`, `@Header`                                                                                                                                              |
| **Thymeleaf + Liquibase**                       | 服务端 HTML 模板渲染（SSR）与企业级版本化数据库变更/回滚管理               | `@Controller`, `@ModelAttribute`（以及 YAML Changeset / `context` 环境隔离）                                                                                                                            |
| **Jakarta EE 11 标准规范**                      | Java 官方/行业标准接口（非 Spring 独有，由 Hibernate / Tomcat 等实现）     | `@Entity`, `@Id`, `@Valid`, `@NotBlank`, `@PostConstruct`, `@Resource`                                                                                                                                  |
| **第三方工程标配库**                            | 减负、序列化、容错、文档、可观测性、ORM 替代方案、测试                     | **Lombok**(`@Slf4j`), **Jackson**(`@JsonProperty`), **Resilience4j**(`@CircuitBreaker`), **Micrometer**(`@Observed`), **SpringDoc**(`@Operation`), **MyBatis**(`@Mapper`), **JUnit 5 / Testcontainers** |

---

## 全景项目目录树

本项目完全对齐微服务分层规范：根工程 `api` 为空壳编排工程，通过 `gradle/libs.versions.toml` 统一锁定所有依赖版本；`lib_common` 作为公共类库向各微服务提供统一响应体、通用注解、异常基座与算法工具；`svc_user`（端口 `8081`）与 `svc_order`（端口 `8082`）为独立部署的业务微服务。

```text
api/
├── .gitattributes
├── .gitignore
├── HELP.md
├── gradlew
├── gradlew.bat
├── settings.gradle.kts                                   # 注册子模块与仓库镜像
├── build.gradle.kts                                      # 根工程公共插件声明与子模块统一规则
├── Dockerfile                                            # 多阶段 Docker 构建（支持 JVM / Native 切换）
├── gradle/
│   ├── wrapper/
│   │   ├── gradle-wrapper.jar
│   │   └── gradle-wrapper.properties
│   └── libs.versions.toml                                # 全项目唯一版本真相源 (Version Catalog)
│
├── lib_common/                                           # 【公共基础类库模块】非可执行 Jar (java-library)
│   ├── build.gradle.kts
│   └── src/
│       └── main/java/com/example/api/common/
│           ├── model/
│           │   ├── ApiResponse.java                      # 统一 JSON 响应体 (Java 25 Record + Jackson)
│           │   └── PageQuery.java                        # 通用分页入参 (Lombok + Jakarta Validation)
│           ├── annotation/
│           │   └── AuditLog.java                         # 自定义审计日志注解 (Java 元注解)
│           └── exception/
│               ├── BusinessException.java                # 统一业务异常基类
│               └── GlobalExceptionHandler.java           # 全局异常捕获 (@RestControllerAdvice)
│
├── svc_user/                                             # 【用户微服务】端口 8081（被调用方示例）
│   ├── build.gradle.kts
│   └── src/
│       └── main/
│           ├── resources/
│           │   └── application.yml
│           └── java/com/example/api/user/
│               ├── UserApplication.java                  # 用户服务启动类
│               ├── dto/
│               │   └── UserSummaryDto.java               # 对外暴露的用户摘要 DTO
│               └── controller/
│                   └── UserController.java               # 提供内部 RPC 与外部 REST 查询接口
│
└── svc_order/                                            # 【订单微服务】端口 8082（全注解核心演示模块）
    ├── build.gradle.kts
    └── src/
        ├── main/
        │   ├── resources/
        │   │   └── application.yml                       # 虚拟线程/DB/Liquibase/Redis/RabbitMQ/Spring AI 配置
        │   └── java/com/example/api/order/
        │       ├── OrderApplication.java                 # 【第2章】启动类 + 定时/异步/缓存/HTTP客户端开关
        │       ├── config/
        │       │   ├── StorageProperties.java            # 【第2章】类型安全配置绑定 (@ConfigurationProperties)
        │       │   ├── OrderAppConfig.java               # 【第2章】IoC Bean 装配、条件加载、生命周期
        │       │   ├── NativeReflectionConfig.java       # 【第2章】GraalVM Native AOT 反射白名单注册
        │       │   └── SecurityConfig.java               # 【第3章】Spring Security 7 过滤链与方法鉴权
        │       ├── controller/
        │       │   ├── OrderController.java              # 【第3章】REST 路由、参数校验、OpenAPI、权限校验
        │       │   └── CreateOrderRequest.java           # 【第3章】下单请求 DTO
        │       ├── aspect/
        │       │   ├── AuditAspect.java                  # 【第4章】AOP 切面与 Micrometer 可观测性
        │       │   └── OrderEventListener.java           # 【第4章】应用内事件与事务提交后监听
        │       ├── client/
        │       │   └── UserServiceClient.java            # 【第5章】Spring 7 声明式 HTTP 客户端 (@HttpExchange)
        │       ├── mq/
        │       │   └── OrderMessageConsumer.java         # 【第5章】RabbitMQ 消息队列异步消费者与死信队列
        │       ├── ai/
        │       │   └── InventoryAiTools.java             # 【第5章】Spring AI 2.0 大模型工具调用 (@Tool)
        │       ├── service/
        │       │   ├── OrderService.java                 # 【第5章】事务、异步虚拟线程、定时任务、熔断降级
        │       │   └── VirtualThreadDemoService.java     # 【第2章】Java 25 虚拟线程与结构化并发演示
        │       ├── manager/
        │       │   ├── OrderCacheManager.java            # 【第6章】Manager/Redis 缓存层 (Spring Cache)
        │       │   └── OrderSessionRedisEntity.java      # 【第6章】Spring Data Redis 实体映射
        │       ├── entity/
        │       │   └── OrderEntity.java                  # 【第7章】JPA 数据库实体映射
        │       └── repository/
        │           ├── OrderJpaRepository.java           # 【第7章】Spring Data JPA 仓库接口
        │           └── OrderMyBatisMapper.java           # 【第7章】MyBatis Mapper 对照示例
        └── test/java/com/example/api/order/
            ├── unit/
            │   └── OrderServiceUnitTest.java             # 【第8章】纯单元测试 (JUnit 5 + Mockito)
            ├── slice/
            │   ├── OrderControllerSliceTest.java         # 【第8章】Web 切片测试 (@WebMvcTest + @MockitoBean)
            │   └── OrderRepositorySliceTest.java         # 【第8章】持久层切片测试 (@DataJpaTest)
            └── integration/
                └── OrderSystemIntegrationTest.java       # 【第8章】端到端系统测试 (@SpringBootTest + Testcontainers)
```

---

## 第 0 章：工程骨架、Gradle Kotlin DSL 与 Native / Docker 构建

在写第一行 Java 代码前，先用 Gradle Version Catalog（`libs.versions.toml`）把整个微服务集群的依赖、Java 25 工具链、GraalVM Native 编译插件以及 Docker 镜像打包方式统一起来。

### 0.1 版本统一管理：`gradle/libs.versions.toml`

> 注：以下版本号基于 2026 年 Spring Boot 4 / Java 25 主线基线，实际新建项目时建议在 `start.spring.io` 或 Maven Central 核对最新补丁小版本号。

```toml
[versions]
java = "25"
spring-boot = "4.0.0"
spring-cloud = "2025.1.0"
spring-ai = "2.0.0"
graalvm-native = "0.11.1"
lombok = "1.18.40"
resilience4j = "2.3.0"
springdoc = "3.0.0"
mybatis-spring-boot = "4.0.0"
testcontainers = "1.21.0"

[libraries]
# 平台 BOM（只管版本号，不直接引入 Jar）
spring-boot-bom = { module = "org.springframework.boot:spring-boot-dependencies", version.ref = "spring-boot" }
spring-cloud-bom = { module = "org.springframework.cloud:spring-cloud-dependencies", version.ref = "spring-cloud" }
spring-ai-bom = { module = "org.springframework.ai:spring-ai-bom", version.ref = "spring-ai" }

# Spring Boot 4 核心 Starter
spring-boot-starter-web = { module = "org.springframework.boot:spring-boot-starter-web" }
spring-boot-starter-validation = { module = "org.springframework.boot:spring-boot-starter-validation" }
spring-boot-starter-security = { module = "org.springframework.boot:spring-boot-starter-security" }
spring-boot-starter-aop = { module = "org.springframework.boot:spring-boot-starter-aop" }
spring-boot-starter-actuator = { module = "org.springframework.boot:spring-boot-starter-actuator" }
spring-boot-starter-data-jpa = { module = "org.springframework.boot:spring-boot-starter-data-jpa" }
spring-boot-starter-data-redis = { module = "org.springframework.boot:spring-boot-starter-data-redis" }
spring-boot-starter-cache = { module = "org.springframework.boot:spring-boot-starter-cache" }
spring-boot-starter-amqp = { module = "org.springframework.boot:spring-boot-starter-amqp" }
spring-boot-starter-thymeleaf = { module = "org.springframework.boot:spring-boot-starter-thymeleaf" }
liquibase-core = { module = "org.liquibase:liquibase-core" }

# Spring Cloud 微服务治理（注册发现 + 负载均衡 + 熔断）
spring-cloud-starter-loadbalancer = { module = "org.springframework.cloud:spring-cloud-starter-loadbalancer" }
spring-cloud-starter-consul-discovery = { module = "org.springframework.cloud:spring-cloud-starter-consul-discovery" }
spring-cloud-starter-circuitbreaker-resilience4j = { module = "org.springframework.cloud:spring-cloud-starter-circuitbreaker-resilience4j" }

# Spring AI 2.0
spring-ai-starter-model-openai = { module = "org.springframework.ai:spring-ai-starter-model-openai" }

# 数据库驱动与第三方高频库
postgresql = { module = "org.postgresql:postgresql" }
lombok = { module = "org.projectlombok:lombok", version.ref = "lombok" }
springdoc-openapi-webmvc = { module = "org.springdoc:springdoc-openapi-starter-webmvc-ui", version.ref = "springdoc" }
mybatis-spring-boot-starter = { module = "org.mybatis.spring.boot:mybatis-spring-boot-starter", version.ref = "mybatis-spring-boot" }
micrometer-tracing-bridge-otel = { module = "io.micrometer:micrometer-tracing-bridge-otel" }

# 测试全家桶
spring-boot-starter-test = { module = "org.springframework.boot:spring-boot-starter-test" }
spring-boot-testcontainers = { module = "org.springframework.boot:spring-boot-testcontainers" }
spring-security-test = { module = "org.springframework.security:spring-security-test" }
testcontainers-junit-jupiter = { module = "org.testcontainers:junit-jupiter", version.ref = "testcontainers" }
testcontainers-postgresql = { module = "org.testcontainers:postgresql", version.ref = "testcontainers" }

[plugins]
spring-boot = { id = "org.springframework.boot", version.ref = "spring-boot" }
graalvm-native = { id = "org.graalvm.buildtools.native", version.ref = "graalvm-native" }
```

### 0.2 根工程配置：`settings.gradle.kts` 与 `build.gradle.kts`

```kotlin
// settings.gradle.kts
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
}

rootProject.name = "api"
include("lib_common", "svc_user", "svc_order")
```

```kotlin
// build.gradle.kts（根工程保持空壳，只做子模块统一约定）
plugins {
    java
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.graalvm.native) apply false
}

subprojects {
    apply(plugin = "java")

    group = "com.example.api"
    version = "1.0.0-SNAPSHOT"

    java {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(25))
        }
    }

    dependencies {
        // 所有子模块统一引入三大 BOM，子模块声明依赖时无需手写版本号
        "implementation"(platform(rootProject.libs.spring.boot.bom))
        "implementation"(platform(rootProject.libs.spring.cloud.bom))
        "implementation"(platform(rootProject.libs.spring.ai.bom))

        // Lombok 编译期处理器（所有模块可用）
        "compileOnly"(rootProject.libs.lombok)
        "annotationProcessor"(rootProject.libs.lombok)
        "testCompileOnly"(rootProject.libs.lombok)
        "testAnnotationProcessor"(rootProject.libs.lombok)
    }

    tasks.withType<JavaCompile> {
        options.encoding = "UTF-8"
        // 保留方法参数名，供 Spring MVC @PathVariable/@RequestParam 和 SpEL 直接反射识别
        options.compilerArgs.add("-parameters")
    }

    tasks.withType<Test> {
        useJUnitPlatform()
    }
}
```

### 0.3 子模块构建脚本：`lib_common`、`svc_user`、`svc_order`

```kotlin
// lib_common/build.gradle.kts
// 注意：公共类库绝对不引入 spring-boot 可执行打包插件，而是使用 java-library
plugins {
    `java-library`
}

dependencies {
    // 使用 api() 暴露给依赖 lib_common 的微服务模块（传递可见）
    api(libs.spring.boot.starter.web)
    api(libs.spring.boot.starter.validation)
}
```

```kotlin
// svc_user/build.gradle.kts
plugins {
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.graalvm.native)
}

dependencies {
    implementation(project(":lib_common"))
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.spring.cloud.starter.consul.discovery)
    testImplementation(libs.spring.boot.starter.test)
}
```

```kotlin
// svc_order/build.gradle.kts
plugins {
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.graalvm.native)
}

dependencies {
    implementation(project(":lib_common"))

    // Web、安全、AOP、可观测性、文档
    implementation(libs.spring.boot.starter.security)
    implementation(libs.spring.boot.starter.aop)
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.micrometer.tracing.bridge.otel)
    implementation(libs.springdoc.openapi.webmvc)

    // 持久层与缓存层
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.spring.boot.starter.data.redis)
    implementation(libs.spring.boot.starter.cache)
    implementation(libs.mybatis.spring.boot.starter)
    runtimeOnly(libs.postgresql)

    // 微服务通信、治理、MQ、AI 2.0
    implementation(libs.spring.cloud.starter.loadbalancer)
    implementation(libs.spring.cloud.starter.consul.discovery)
    implementation(libs.spring.cloud.starter.circuitbreaker.resilience4j)
    implementation(libs.spring.boot.starter.amqp)
    implementation(libs.liquibase.core)
    implementation(libs.spring.ai.starter.model.openai)

    // 测试金字塔依赖
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.security.test)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.testcontainers.junit.jupiter)
    testImplementation(libs.testcontainers.postgresql)
}

// 配置 Spring Boot 4 内置 Buildpacks：一行命令直接打成 GraalVM Native Docker 镜像！
// 运行命令：./gradlew :svc_order:bootBuildImage
tasks.named<org.springframework.boot.gradle.tasks.bundling.BootBuildImage>("bootBuildImage") {
    imageName.set("ghcr.io/example/svc-order:${project.version}")
    environment.set(
        mapOf(
            "BP_NATIVE_IMAGE" to "true",
            "BP_JVM_VERSION" to "25"
        )
    )
}
```

### 0.4 容器化部署：`Dockerfile`（自定义多阶段 GraalVM Native 构建）

除了使用 `./gradlew :svc_order:bootBuildImage` 零 Dockerfile 构建外，如果需要精细控制镜像层或内网私有源，可使用如下多阶段 `Dockerfile`：

```dockerfile
# 阶段 1：使用含 GraalVM JDK 25 的构建镜像编译原生可执行文件
FROM ghcr.io/graalvm/native-image-community:25 AS builder
WORKDIR /workspace

COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
COPY lib_common ./lib_common
COPY svc_order ./svc_order

# 执行 Spring AOT 处理 + GraalVM nativeCompile，产物位于 build/native/nativeCompile/svc_order
RUN chmod +x gradlew && ./gradlew :svc_order:nativeCompile --no-daemon

# 阶段 2：极简 Distroless 运行时镜像（无 JVM、无 Shell、体积仅 ~80MB、毫秒级冷启动）
FROM gcr.io/distroless/base-debian12:nonroot
WORKDIR /app
COPY --from=builder /workspace/svc_order/build/native/nativeCompile/svc_order /app/svc_order

EXPOSE 8082
ENTRYPOINT ["/app/svc_order"]
```

---

## 第 1 章：公共类库 `lib_common`（契约、Lombok、Jackson、校验与元注解）

所有微服务共享的数据契约、通用校验模型与自定义标记注解都沉淀在 `lib_common`。这里最先遇到的是 **Java 元注解、Jackson 序列化注解、Lombok 代码生成注解、Jakarta Validation 校验注解**。

### 1.1 统一响应体源码：`ApiResponse.java`

```java
package com.example.api.common.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

/**
 * 统一 REST 响应包装体
 * 2026 现代 Java 规范：不可变 DTO 优先使用 Java record，无需 Lombok @Data
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        @JsonProperty("code") int code,
        @JsonProperty("message") String message,
        @JsonProperty("data") T data,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant timestamp
) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(200, "success", data, Instant.now());
    }

    public static <T> ApiResponse<T> error(int code, String message) {
        return new ApiResponse<>(code, message, null, Instant.now());
    }

    @JsonIgnore
    public boolean isSuccess() {
        return this.code == 200;
    }
}
```

#### 代码注解逐一详解（Jackson 生态）

> **2026 版本重要提示**：Spring Boot 4 底层已升级至 **Jackson 3**（核心类包名变为 `tools.jackson.databind.*`），但为了照顾全行业兼容性，**注解模块 `jackson-annotations` 刻意保留了原来的 `com.fasterxml.jackson.annotation.*` 包名**，因此在代码中导入路径不变。

| 注解                | 所属生态 / 库                   | 通俗作用与原理                                                                                                                                                              | 同类可替换注解 / 选型说明                                                                                                                                                |
| :------------------ | :------------------------------ | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`@JsonInclude`**  | Jackson (`jackson-annotations`) | 控制哪些字段参与 JSON 输出。设为 `NON_NULL` 时，如果 `data` 为 `null`（例如报错响应），生成的 JSON 里直接省去 `"data": null`，让报文更干净。                                | 可在 `application.yml` 全局配置 `spring.jackson.default-property-inclusion: non_null`，避免每个类重复写。                                                                |
| **`@JsonProperty`** | Jackson (`jackson-annotations`) | 指定 Java 字段与 JSON 键名的映射关系（例如把 Java 驼峰 `userId` 映射为下划线 `user_id`），也可通过 `access = READ_ONLY / WRITE_ONLY` 控制只读或只写（如密码字段只进不出）。 | 若全项目统一蛇形命名，可用类级注解 **`@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)`** 替代逐个字段标注。                                                |
| **`@JsonFormat`**   | Jackson (`jackson-annotations`) | 规定日期时间或数字序列化成 JSON 时的具体格式和时区，避免把 `Instant` 或 `LocalDateTime` 序列化成一串难以阅读的时间戳数组。                                                  | 搭配表单/URL 参数解析时需用 Spring 的 **`@DateTimeFormat`**（注意：`@JsonFormat` 只管 JSON 请求体/响应体，`@DateTimeFormat` 管 URL 查询参数）。                          |
| **`@JsonIgnore`**   | Jackson (`jackson-annotations`) | 让 Jackson 彻底忽略某个字段或 `isXxx()`/`getXxx()` 方法。上面的 `isSuccess()` 如果不加它，Jackson 会误以为它是一个叫 `"success"` 的 JSON 属性一并输出给前端。               | 类级批量忽略可用 **`@JsonIgnoreProperties({"secret", "internalFlag"})`**；敏感字段只允许入参反序列化、禁止响应输出，建议用 `@JsonProperty(access = Access.WRITE_ONLY)`。 |

---

### 1.2 分页参数模型源码：`PageQuery.java`（Lombok + Jakarta Validation）

```java
package com.example.api.common.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 可变查询参数示例：当需要默认值、链式构造或给表单绑定可变字段时，使用 Lombok 依然非常顺手
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PageQuery {

    @Builder.Default
    @Min(value = 1, message = "页码最小为 1")
    private int page = 1;

    @Builder.Default
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 100, message = "单页最多查询 100 条，防止慢查询拖垮数据库")
    private int size = 20;

    @Size(max = 50, message = "搜索关键字不能超过 50 个字符")
    private String keyword;
}
```

#### 代码注解逐一详解（Lombok + Jakarta Validation）

| 注解                                                 | 所属生态 / 库                             | 通俗作用与原理                                                                                                                                                                            | 同类可替换注解 / 避坑指南                                                                                                                                                                                                                                                                                 |
| :--------------------------------------------------- | :---------------------------------------- | :---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`@Data`**                                          | Lombok (`org.projectlombok`)              | 编译期「一键代码生成器」，自动生成所有字段的 `getter`、`setter`、`toString()`、`equals()`、`hashCode()` 和必需参数构造器。                                                                | **避坑①**：纯数据载体（DTO/VO/配置只读对象）在 Java 25 中应优先用原生 `record` 替代 `@Data`。<br>**避坑②**：**切忌在 JPA `@Entity` 实体类上盲目用 `@Data`**，因为其自动生成的 `equals`/`hashCode`/`toString` 会触发懒加载死循环或 `LazyInitializationException`，JPA 实体推荐只用 `@Getter` + `@Setter`。 |
| **`@Builder`** & **`@Builder.Default`**              | Lombok (`org.projectlombok`)              | 生成流畅的链式建造者模式 `PageQuery.builder().page(1).size(10).build()`。加上 `@Builder.Default` 后，如果调用方没传 `page`，会保留字段初始化的默认值 `1`，否则 Builder 会把它清零为 `0`。 | 复杂对象构造也可用静态工厂方法，或配合 `@With` 实现不可变对象拷贝修改。                                                                                                                                                                                                                                   |
| **`@NoArgsConstructor`** & **`@AllArgsConstructor`** | Lombok (`org.projectlombok`)              | 分别生成无参构造器和全参构造器。当类上同时贴了 `@Builder` 时，Lombok 默认只生成包私有的全参构造器，导致 Jackson 反序列化找不到无参构造器报错，因此常成对补上。                            | Service/Controller 层的构造器依赖注入请用 **`@RequiredArgsConstructor`**（只为 `private final` 字段生成构造器），不要用 `@AllArgsConstructor`。                                                                                                                                                           |
| **`@Min`** / **`@Max`**                              | Jakarta Validation (`jakarta.validation`) | 校验数值型字段的下限与上限。属于 Jakarta EE 规范接口，Spring Boot 中默认由 **Hibernate Validator** 实现并在进入 Controller 方法前拦截校验。                                               | 精确控制闭区间/开区间（如金额必须大于 `0.00`）可用 **`@DecimalMin(value = "0.0", inclusive = false)`**、**`@Positive`**、**`@PositiveOrZero`**。                                                                                                                                                          |
| **`@Size`**                                          | Jakarta Validation (`jakarta.validation`) | 校验字符串长度、集合元素个数或数组长度是否在 `[min, max]` 范围内。注意：字段为 `null` 时 `@Size` 视为合法，若不允许为空需搭配 `@NotBlank` 或 `@NotEmpty`。                                | 常用搭档：**`@NotNull`**（不能为 null，允许空串）、**`@NotEmpty`**（不能为 null 且长度/集合大小 > 0）、**`@NotBlank`**（专为字符串设计，去空格后必须有内容）、**`@Email`**、**`@Pattern(regexp = "...")`**。                                                                                              |

---

### 1.3 自定义审计注解源码：`AuditLog.java`（Java 元注解）

```java
package com.example.api.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 自定义业务审计注解：贴在任意 Service 或 Controller 方法上，由第 4 章的 AOP 切面拦截记录耗时与操作人
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface AuditLog {

    /**
     * 操作模块描述，例如 "创建订单"
     */
    String action();

    /**
     * 是否记录请求入参（含密码等敏感接口应设为 false）
     */
    boolean logArgs() default true;
}
```

#### 代码注解逐一详解（JDK 元注解）

| 注解              | 所属生态 / 库                        | 通俗作用与原理                                                                                                                                     | 同类可替换注解 / 关键说明                                                                                                                |
| :---------------- | :----------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------- | :--------------------------------------------------------------------------------------------------------------------------------------- |
| **`@Target`**     | Java 标准库 (`java.lang.annotation`) | 规定这个注解能贴在什么位置。`ElementType.METHOD` 表示只能贴在方法上；若要贴在类上则用 `ElementType.TYPE`，字段上用 `FIELD`，参数上用 `PARAMETER`。 | 无替代，定义自定义注解必写。                                                                                                             |
| **`@Retention`**  | Java 标准库 (`java.lang.annotation`) | 决定注解的「存活周期」。Spring AOP 和 IoC 需要在程序运行时读取注解，因此**必须是 `RetentionPolicy.RUNTIME`**。                                     | 另外两种策略：`SOURCE`（仅源码期有效，如 `@Override`、Lombok 注解，编译进 `.class` 就丢弃）、`CLASS`（保留到字节码但运行时反射读不到）。 |
| **`@Documented`** | Java 标准库 (`java.lang.annotation`) | 声明该注解会被提取并显示在 Javadoc API 文档中。                                                                                                    | 可选元注解；另外还有 **`@Inherited`**（允许子类继承父类上的类级注解，但不适用于接口或方法）。                                            |

---

## 第 2 章：请求生命周期第一站 —— 应用启动、IoC 容器、配置、虚拟线程与 Native 白名单

在第一个 HTTP 请求到达之前，Spring Boot 4 必须先完成启动：扫描 Bean、绑定 `application.yml` 外部配置、初始化虚拟线程执行器、并根据条件装配好整个依赖图。如果打包成 GraalVM Native 二进制镜像，还必须在编译期（AOT）提前告诉编译器哪些类会被反射调用。

### 2.1 应用配置全景：`svc_order/src/main/resources/application.yml`

```yaml
server:
  port: 8082

spring:
  application:
    name: svc-order
  # 【Java 25 + Spring Boot 4 核心开关】一键开启全链路虚拟线程！
  # 开启后：Tomcat 请求线程、@Async 异步任务、@Scheduled 定时任务、RabbitMQ 监听器全部自动切换至虚拟线程
  threads:
    virtual:
      enabled: true

  datasource:
    url: jdbc:postgresql://localhost:5432/order_db
    username: postgres
    password: secret
  liquibase:
    change-log: classpath:db/changelog/db.changelog-master.yaml
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false # 生产环境务必关闭 OSIV，防止 View 层隐式查库拖垮连接池

  data:
    redis:
      host: localhost
      port: 6379
  cache:
    type: redis
    redis:
      time-to-live: 10m

  rabbitmq:
    host: ${RABBITMQ_HOST:localhost}
    port: ${RABBITMQ_PORT:5672}
    username: ${RABBITMQ_USER:guest}
    password: ${RABBITMQ_PASSWORD:guest}
    listener:
      simple:
        retry:
          enabled: true
          max-attempts: 3
          initial-interval: 2s
          multiplier: 2.0
        default-requeue-rejected: false # 超过最大重试次数后拒绝重新入队，自动路由进死信队列 (DLQ)

  cloud:
    consul:
      host: localhost
      port: 8500
      discovery:
        prefer-ip-address: true

  ai:
    openai:
      api-key: ${OPENAI_API_KEY:demo-key}
      chat:
        options:
          model: gpt-4o-mini

# 自定义外部业务配置（绑定到 StorageProperties）
app:
  storage:
    endpoint: [https://oss.example.com](https://oss.example.com)
    bucket: order-invoices
    max-retries: 3
  feature:
    ai-assistant-enabled: true
```

---

### 2.2 微服务启动类源码：`OrderApplication.java`

```java
package com.example.api.order;

import com.example.api.order.client.UserServiceClient;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.service.registry.ImportHttpServices;

/**
 * 订单微服务启动入口
 * 注意 scanBasePackages 扩大到父包 com.example.api，确保 lib_common 中的全局异常处理器等组件自动被扫描
 */
@SpringBootApplication(scanBasePackages = "com.example.api")
@ConfigurationPropertiesScan
@EnableDiscoveryClient
@EnableAsync
@EnableScheduling
@EnableCaching
@MapperScan("com.example.api.order.repository")
@ImportHttpServices(types = UserServiceClient.class)
public class OrderApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderApplication.class, args);
    }
}
```

#### 代码注解逐一详解（启动与生态总开关）

| 注解                               | 所属生态 / 库                             | 通俗作用与原理                                                                                                                                                                  | 同类可替换注解 / 2026 演进说明                                                                                                                                                                                                                                      |
| :--------------------------------- | :---------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **`@SpringBootApplication`**       | Spring Boot (`spring-boot-autoconfigure`) | 三合一启动核弹，等价于 `@SpringBootConfiguration`（声明配置类）+ `@EnableAutoConfiguration`（按类路径自动装配上百个默认组件）+ `@ComponentScan`（扫描当前包及子包下所有组件）。 | 当 `lib_common` 位于兄弟包时，除了显式写 `scanBasePackages`，更优雅的跨团队做法是在 `lib_common` 中编写 Spring Boot 自动配置类（`@AutoConfiguration` + `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`），调用方零配置即可生效。 |
| **`@ConfigurationPropertiesScan`** | Spring Boot (`spring-boot`)               | 自动扫描并注册所有贴了 `@ConfigurationProperties` 的配置类（特别是 Java `record` 配置类），无需手动一个个导入。                                                                 | 若只想精准启用某几个配置类，可用 **`@EnableConfigurationProperties({StorageProperties.class})`** 替代。                                                                                                                                                             |
| **`@EnableDiscoveryClient`**       | Spring Cloud (`spring-cloud-commons`)     | 开启微服务注册与发现客户端，将本服务注册到 Consul / Nacos / Eureka 等注册中心，并拉取其他服务（如 `svc-user`）的实例列表。                                                      | 在现代 Spring Cloud 中，只要引入了注册中心 Starter 且未关闭配置，**省略该注解也会自动开启**；显式保留它主要是为了让架构意图一目了然。                                                                                                                               |
| **`@EnableAsync`**                 | Spring Framework (`spring-context`)       | 打开异步方法执行开关，让业务代码中贴了 `@Async` 的方法提交到后台线程池（开启虚拟线程后即为虚拟线程执行器）异步运行。                                                            | 建议放在专门的配置类（如 `AsyncConfig`）而非启动类上，避免 `@WebMvcTest` 等切片测试意外触发异步初始化。                                                                                                                                                             |
| **`@EnableScheduling`**            | Spring Framework (`spring-context`)       | 打开定时任务调度器开关，使 `@Scheduled` 注解生效。                                                                                                                              | 分布式集群部署下，若需防止多台实例重复执行同一任务，通常搭配 **ShedLock**（`@SchedulerLock`）或专业调度中心（XXL-JOB / Quartz）。                                                                                                                                   |
| **`@EnableCaching`**               | Spring Framework (`spring-context`)       | 开启基于 AOP 代理的声明式缓存拦截器，使 `@Cacheable` / `@CachePut` / `@CacheEvict` 生效。                                                                                       | 同上，也可下沉到专门的 `CacheConfig` 配置类中，让测试更纯净。                                                                                                                                                                                                       |
| **`@MapperScan`**                  | MyBatis-Spring (`mybatis-spring`)         | 批量扫描指定包下的 MyBatis Mapper 接口，为其生成动态代理并注册为 Spring Bean。                                                                                                  | 可在每个接口上单独贴 **`@Mapper`** 替代，但接口多时 `@MapperScan` 更清爽。                                                                                                                                                                                          |
| **`@ImportHttpServices`**          | Spring Framework 7 (`spring-web`)         | **Spring 7 / Boot 4 重磅新特性**：一键将 `@HttpExchange` 声明式 HTTP 客户端接口注册为 Spring Bean，彻底告别 Spring 6 时代手写 `HttpServiceProxyFactory` 样板代码的繁琐！        | 过去微服务间调用常用 Spring Cloud 的 **`@EnableFeignClients`**（OpenFeign），但 OpenFeign 已进入维护模式，2026 年新项目官方首推原生 `@HttpExchange` + `@ImportHttpServices`。                                                                                       |

---

### 2.3 类型安全配置绑定源码：`StorageProperties.java`

```java
package com.example.api.order.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * 将 application.yml 中 app.storage.* 批量绑定为不可变 record
 *
 * 【极其重要的避坑纠正】：
 * 千万不要在 Java record 上加 @Configuration！
 * 因为 @Configuration 默认会使用 CGLIB 生成子类代理，而 record 是 final 类无法被继承，启动会直接报错！
 * 正确做法：仅贴 @ConfigurationProperties，配合启动类的 @ConfigurationPropertiesScan 自动注册。
 */
@Validated
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        @NotBlank(message = "对象存储 endpoint 不能为空")
        String endpoint,

        @NotBlank(message = "bucket 名称不能为空")
        String bucket,

        @Min(1) @Max(10)
        int maxRetries
) {
}
```

#### 代码注解逐一详解（配置绑定与校验）

| 注解                           | 所属生态 / 库                       | 通俗作用与原理                                                                                                                                                                                             | 同类可替换注解 / 选型对比                                                                                                                                                       |
| :----------------------------- | :---------------------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **`@ConfigurationProperties`** | Spring Boot (`spring-boot`)         | 将配置文件中同一前缀（如 `app.storage`）的一组属性自动映射为强类型 Java 对象或 `record`，支持宽松绑定（如 YAML 里的 `max-retries` 自动映射为 `maxRetries`）和 IDE 自动补全。                               | **`@Value("${app.storage.bucket:default}")`**：适合零星读取 1~2 个简单属性或计算 SpEL 表达式；但成组配置、需要校验或有嵌套结构时，生产环境一律首选 `@ConfigurationProperties`。 |
| **`@Validated`**               | Spring Framework (`spring-context`) | 贴在配置类或 Service/Controller 类上，开启基于 Spring AOP 或配置绑定器的参数校验。放在此处能实现**启动即校验（Fail-Fast）**：如果运维忘了配 `endpoint`，应用启动瞬间直接报错阻断，不会等到线上报错才发现。 | Jakarta 标准的 **`@Valid`** 用于方法参数/嵌套字段递归触发校验，但不支持分组校验（`groups`），也无法贴在类级别开启方法参数校验。                                                 |

---

### 2.4 IoC 容器装配、条件加载与生命周期源码：`OrderAppConfig.java`

```java
package com.example.api.order.config;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.Scope;
import org.springframework.web.client.RestClient;

@Slf4j
@Configuration
@Import(NativeReflectionConfig.class)
public class OrderAppConfig {

    @Value("${spring.application.name:svc-order}")
    private String appName;

    /**
     * 演示 @Bean + @LoadBalanced：为微服务间 HTTP 调用注入支持服务名寻址（如 http://svc-user）的客户端构建器
     */
    @Bean
    @LoadBalanced
    @Primary
    public RestClient.Builder loadBalancedRestClientBuilder() {
        return RestClient.builder();
    }

    /**
     * 演示 @Profile + @ConditionalOnMissingBean + @ConditionalOnClass：
     * 仅在 prod 环境、类路径存在 RestClient、且容器里没有自定义同名 Bean 时才装配外部对象存储客户端
     */
    @Bean("storageRestClient")
    @Profile("prod")
    @ConditionalOnClass(RestClient.class)
    @ConditionalOnMissingBean(name = "storageRestClient")
    public RestClient storageRestClient(StorageProperties props) {
        return RestClient.builder()
                .baseUrl(props.endpoint())
                .build();
    }

    /**
     * 演示 @ConditionalOnProperty + @Lazy + @Scope：
     * 仅当配置 app.feature.ai-assistant-enabled=true 时生效；且延迟到首次使用时才创建
     */
    @Bean
    @Lazy
    @Scope("singleton")
    @ConditionalOnProperty(prefix = "app.feature", name = "ai-assistant-enabled", havingValue = "true")
    public String aiFeatureBanner(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder) {
        return "AI 订单助手已就绪，应用：" + appName;
    }

    @PostConstruct
    public void onInit() {
        log.info("[生命周期] OrderAppConfig 初始化完成，当前服务：{}", appName);
    }

    @PreDestroy
    public void onDestroy() {
        log.info("[生命周期] 收到停机信号，释放 {} 资源...", appName);
    }
}
```

#### 代码注解逐一详解（IoC、依赖注入、条件装配、生命周期）

| 注解                                                   | 所属生态 / 库                                        | 通俗作用与原理                                                                                                                                                                                                                                        | 同类可替换注解 / 深度对比                                                                                                                                                                                                                                                                                                                                            |
| :----------------------------------------------------- | :--------------------------------------------------- | :---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`@Slf4j`**                                           | Lombok (`org.projectlombok`)                         | 编译期自动在类里生成 `private static final Logger log = LoggerFactory.getLogger(当前类.class);`，直接用 `log.info(...)` 打日志，彻底告别手写模板代码。                                                                                                | 其他日志门面变体如 `@Log4j2`、`@CommonsLog`；Spring 生态标准统一使用 SLF4J + Logback，因此 `@Slf4j` 是唯一主流。                                                                                                                                                                                                                                                     |
| **`@Configuration`**                                   | Spring Framework (`spring-context`)                  | 声明这是一个配置类（替代古老的 `applicationContext.xml`）。默认 `proxyBeanMethods = true`，通过代理保证在配置类内部互相调用 `@Bean` 方法时拿到的是同一个单例对象。                                                                                    | 若配置类里的 `@Bean` 互不调用，设为 `@Configuration(proxyBeanMethods = false)` 可跳过 CGLIB 代理，加快启动速度且更友好于 Native 编译；编写公共 Starter 时使用 Spring Boot 的 **`@AutoConfiguration`**。                                                                                                                                                              |
| **`@Bean`**                                            | Spring Framework (`spring-context`)                  | 贴在方法上，把方法返回的对象交给 Spring 容器托管。主要用来装配**你无法修改源码的第三方类**（如 `RestClient`、`ObjectMapper`、数据源等）。                                                                                                             | 自己写的业务类直接贴 **`@Component` / `@Service` / `@Repository` / `@Controller`** 即可，无需用 `@Bean`。                                                                                                                                                                                                                                                            |
| **`@Import`**                                          | Spring Framework (`spring-context`)                  | 显式把其他配置类、普通类或 `ImportSelector` 导入当前 Spring 容器（即便对方不在包扫描路径下）。                                                                                                                                                        | 常用于模块化组装，也用于导入独立功能配置（如本例导入 Native 反射注册配置）。                                                                                                                                                                                                                                                                                         |
| **`@LoadBalanced`**                                    | Spring Cloud (`spring-cloud-commons`)                | 赋予 `RestClient.Builder` / `WebClient.Builder` **客户端负载均衡能力**。贴上它之后，代码里请求 `http://svc-user/api/v1/users/1` 时，会自动从注册中心把 `svc-user` 翻译成真实的 `IP:Port` 并轮询分发。                                                 | 底层由 Spring Cloud LoadBalancer 拦截器实现（已全面取代十年前的 Netflix Ribbon）。                                                                                                                                                                                                                                                                                   |
| **`@Primary`** & **`@Qualifier`**                      | Spring Framework (`spring-context` / `spring-beans`) | 解决「同一个接口/类型有多个 Bean」时的注入冲突：`@Primary` 给某个 Bean 贴上「默认首选」标签；`@Qualifier("beanName")` 则在注入点精确点名要哪一个。                                                                                                    | **依赖注入三剑客对比**：<br>1. **构造器注入（2026 首推）**：类只有一个构造器时可省略 `@Autowired`，默认按类型（`byType`）注入，天然不可变且便于单元测试。<br>2. **`@Autowired`**（Spring）：按类型（`byType`）注入，多实现冲突时配合 `@Qualifier`。<br>3. **`@Resource`**（Jakarta 标准 `jakarta.annotation`）：默认按名称（`byName`）注入，找不到再退回按类型注入。 |
| **`@Value`**                                           | Spring Framework (`spring-beans`)                    | 从环境变量、配置文件读取单个值（支持 `:默认值`），也支持强大的 SpEL 表达式（如 `#{T(java.lang.Math).random()}`）。                                                                                                                                    | 成组配置请换用 **`@ConfigurationProperties`**。                                                                                                                                                                                                                                                                                                                      |
| **`@Profile`**                                         | Spring Framework (`spring-context`)                  | 环境隔离开关。如 `@Profile("prod")` 仅在 `spring.profiles.active=prod` 时激活该 Bean；支持逻辑运算如 `@Profile("!prod")`（非生产环境生效）。                                                                                                          | 更细粒度的功能开关建议用 `@ConditionalOnProperty`。                                                                                                                                                                                                                                                                                                                  |
| **`@ConditionalOnProperty` / `MissingBean` / `Class`** | Spring Boot (`spring-boot-autoconfigure`)            | **Spring Boot 自动装配的灵魂**。<br>- `ConditionalOnProperty`：配置文件中某个开关等于指定值才装配。<br>- `ConditionalOnMissingBean`：用户没自己定义时才用默认实现（方便业务方覆盖）。<br>- `ConditionalOnClass`：Classpath 里引入了某个依赖库才生效。 | 底层都是 Spring Framework 通用元注解 **`@Conditional`** 的派生特化版；还有 `ConditionalOnBean`、`ConditionalOnWebApplication` 等。                                                                                                                                                                                                                                   |
| **`@Lazy`**                                            | Spring Framework (`spring-context`)                  | 延迟初始化：Spring 启动时不创建该 Bean，直到第一次被调用时才实例化。既能加快冷启动，也能在迫不得已时打破构造器循环依赖。                                                                                                                              | 尽量从架构设计上拆分公共模块来消除循环依赖，`@Lazy` 仅作应急或重量级冷门组件优化。                                                                                                                                                                                                                                                                                   |
| **`@Scope`**                                           | Spring Framework (`spring-context`)                  | 定义 Bean 的生命周期作用域：默认 `singleton`（全容器唯一单例），可选 `prototype`（每次注入都新建实例）、`request`（每次 HTTP 请求一个）、`session`。                                                                                                  | Web 作用域有语义化简写：**`@RequestScope`**、**`@SessionScope`**、**`@ApplicationScope`**。                                                                                                                                                                                                                                                                          |
| **`@PostConstruct`** & **`@PreDestroy`**               | Jakarta Annotations (`jakarta.annotation`)           | Bean 生命周期钩子：`@PostConstruct` 在依赖注入完成后立刻执行一次（做缓存预热、校验）；`@PreDestroy` 在应用优雅停机、容器销毁前执行（关闭连接、落盘缓冲）。                                                                                            | Spring 接口替代方案：实现 `InitializingBean` / `DisposableBean`，或在 `@Bean(initMethod = "...", destroyMethod = "...")` 中指定。                                                                                                                                                                                                                                    |

---

### 2.5 GraalVM Native Image 反射白名单源码：`NativeReflectionConfig.java`

传统 JVM 可以在运行时随意通过 `Class.forName` 反射创建对象、读取私有字段或加载资源文件。但编译成 **GraalVM Native 原生机器码** 时，编译器会执行封闭世界静态分析（Closed-World Assumption），把扫描不到的类、构造器和字段全部「摇树裁剪（Tree-Shaking）」掉。如果不提前注册白名单，线上一旦触发动态反射或 JSON 序列化就会抛出 `ClassNotFoundException` 或序列化出空对象 `{}`！

```java
package com.example.api.order.config;

import com.example.api.common.model.ApiResponse;
import com.example.api.order.controller.CreateOrderRequest;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.ImportRuntimeHints;

/**
 * GraalVM Native Image 反射与资源白名单注册中心
 */
@Configuration(proxyBeanMethods = false)
// 方式一（最常用，极简声明式）：直接把动态反序列化/绑定的 DTO 列表加入反射白名单
@RegisterReflectionForBinding({
        ApiResponse.class,
        CreateOrderRequest.class
})
// 方式二（精细编程式）：导入自定义 RuntimeHintsRegistrar，可精细控制反射、资源文件、动态代理、序列化
@ImportRuntimeHints(NativeReflectionConfig.OrderRuntimeHints.class)
public class NativeReflectionConfig {

    static class OrderRuntimeHints implements RuntimeHintsRegistrar {
        @Override
        public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
            // 1. 注册反射白名单：例如某算法工具类通过 Class.forName 动态实例化
            hints.reflection().registerType(
                    ApiResponse.class,
                    MemberCategory.INVOKE_DECLARED_CONSTRUCTORS,
                    MemberCategory.INVOKE_DECLARED_METHODS
            );

            // 2. 注册静态资源白名单：确保 templates/ 下的邮件模板或 MyBatis XML 打包进原生二进制
            hints.resources().registerPattern("templates/*.html");
            hints.resources().registerPattern("mapper/*.xml");

            // 3. 如需 JDK 动态代理白名单，可调用 hints.proxies().registerJdkProxy(...)
        }
    }
}
```

#### 代码注解逐一详解（Spring AOT / GraalVM Native）

| 注解                                | 所属生态 / 库                           | 通俗作用与原理                                                                                                                                                                                                         | 同类可替换方案                                                                                                                                     |
| :---------------------------------- | :-------------------------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`@RegisterReflectionForBinding`** | Spring Framework AOT (`spring-core`)    | **Native 镜像最常用的偷懒神器**。贴在配置类或方法上，自动为指定的类及其嵌套字段注册构造器、getter/setter 反射权限（专为 Jackson 序列化、数据绑定、SpEL 动态取值保驾护航）。                                            | 当只需对类本身注册特定成员反射（非数据绑定）时，可用更通用的 **`@Reflective`**（贴在目标类/方法上，Spring AOT 会自动感知）。                       |
| **`@ImportRuntimeHints`**           | Spring Framework AOT (`spring-context`) | 挂载一个实现了 `RuntimeHintsRegistrar` 接口的编程式注册器。在 `./gradlew nativeCompile` 执行 Spring AOT 阶段时，会自动将其翻译成 GraalVM 识别的 `reflect-config.json`、`resource-config.json` 和 `proxy-config.json`。 | 也可完全脱离 Spring 注解，直接在 `src/main/resources/META-INF/native-image/` 下手写 GraalVM 原生 JSON 配置文件（维护成本高，易写错类名，不推荐）。 |

---

### 2.6 Java 25 虚拟线程与 Spring Boot 4 协作源码：`VirtualThreadDemoService.java`

> **关键防幻觉澄清**：Spring Framework 7 / Spring Boot 4 **并没有** 叫 `@VirtualThread` 的注解！在 2026 年的现代 Java 开发中，启用虚拟线程依靠的是 **「`application.yml` 全局开关 `spring.threads.virtual.enabled=true` + 原生 `@Async` / Java 25 标准并发 API」**。并且 Java 24/25 已通过 JEP 491 彻底解决了 `synchronized` 锁钉住载体线程（Pinning）的历史痛点，虚拟线程已成为高并发 IO 服务的绝对标配。

```java
package com.example.api.order.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

/**
 * 演示 Java 25 虚拟线程在 Spring Boot 4 中的两种核心用法：
 * 1. 通过 @Async 结合 spring.threads.virtual.enabled=true 零改造无缝享受虚拟线程
 * 2. 在方法内手动利用 Java 25 虚拟线程执行器并发聚合多个下游 IO 请求
 */
@Slf4j
@Service
public class VirtualThreadDemoService {

    /**
     * 当 spring.threads.virtual.enabled=true 时，
     * Spring Boot 会自动将默认的异步执行器替换为基于虚拟线程的 SimpleAsyncTaskExecutor。
     * 无需任何额外注解，这里打印的 isVirtual() 即为 true！
     */
    @Async
    public CompletableFuture<String> asyncAuditOnVirtualThread(Long orderId) {
        log.info("执行异步审计，当前线程: {} | 是否为虚拟线程: {}",
                Thread.currentThread(), Thread.currentThread().isVirtual());
        return CompletableFuture.completedFuture("AUDIT_OK_" + orderId);
    }

    /**
     * 场景：并发调用库存查询和风控检查，使用 try-with-resources 确保所有虚拟线程执行完毕后自动关闭回收
     */
    public String parallelAggregate(Long userId) throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var riskFuture = executor.submit(() -> "风控通过(user=" + userId + ")");
            var couponFuture = executor.submit(() -> "可用优惠券: 2张");

            // 虚拟线程阻塞在 .get() 时会自动卸载释放底层 OS 线程，吞吐量极高
            return riskFuture.get() + " | " + couponFuture.get();
        }
    }
}
```
