# Spring Boot 4 进阶实战：Thymeleaf SSR、Liquibase 迁移与 Serverless / CI-CD（第 9~11 章）

> **衔接说明**：本文档紧接 [annotation_1.md](./annotation_1.md)、[annotation_2.md](./annotation_2.md)、[annotation_3.md](./annotation_3.md)，聚焦 `flsp` 真实落地中补齐的三大企业级能力：
> 1. **Thymeleaf 服务端渲染（SSR）+ Spring Security 7 表单登录**（对应 `sp_svc_admin` 管理后台）
> 2. **Liquibase YAML 企业级数据库迁移与回滚**（对应 `sp_svc_resume`、`sp_svc_visitor`）
> 3. **Colima + Gradle `bootBuildImage`（GraalVM Native）+ GitHub Actions CI/CD + GCP Cloud Run / 阿里云 Serverless 架构规范**

---

## 第 9 章：Thymeleaf SSR 服务端渲染与后台管理（`sp_svc_admin`）

在 `flsp` 中，C 端对外展示站采用 **Flutter Web** 追求极致视觉与动效，而仅面向个人使用的后台管理端（`sp_svc_admin`，端口 `8084`）采用 **Spring MVC + Thymeleaf SSR**。这样做的核心收益是：**零额外前端打包链路、天然自带 Spring Security CSRF 与表单校验回显、极低内存占用（非常适合 GraalVM Native）**。

### 9.1 SSR 控制器核心源码：`sp_svc_admin/.../controller/ResumeAdminController.java`

> 注意 REST 接口与 SSR 页面的本质区别：REST 用 `@RestController` 返回 JSON；SSR 用 **`@Controller`** 返回逻辑视图名（如 `"resume/form"`），Spring Boot 自动解析到 `classpath:/templates/resume/form.html`。

```java
package me.eneisyou.flsp.admin.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.eneisyou.flsp.admin.client.ResumeAdminClient;
import me.eneisyou.flsp.admin.dto.ProjectForm;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/projects")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class ResumeAdminController {

    private final ResumeAdminClient resumeAdminClient;

    /**
     * 1. 页面级公共属性注入：当前 Controller 下所有视图自动拥有 activeMenu 变量，用于高亮侧边栏菜单
     */
    @ModelAttribute("activeMenu")
    public String activeMenu() {
        return "projects";
    }

    /**
     * 2. 列表页渲染：通过 @HttpExchange 跨服务拉取最新项目列表，塞入 Model 后交由 Thymeleaf 渲染
     */
    @GetMapping
    public String listProjects(Model model) {
        model.addAttribute("projects", resumeAdminClient.listProjects().data());
        return "projects/list"; // 对应 templates/projects/list.html
    }

    /**
     * 3. 打开新增表单页：提前向 Model 放入空表单对象，供 th:object 双向绑定
     */
    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("projectForm", new ProjectForm());
        return "projects/form";
    }

    /**
     * 4. 提交表单（PRG 模式：Post -> Redirect -> Get，防止用户刷新浏览器导致重复提交！）
     * 关键：BindingResult 必须紧跟在 @Valid @ModelAttribute 参数后面！
     */
    @PostMapping
    public String createProject(
            @Valid @ModelAttribute("projectForm") ProjectForm form,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            // 校验失败不重定向，直接返回原表单视图：保留用户输入并由 th:errors 高亮错误字段
            return "projects/form";
        }
        resumeAdminClient.createProject(form);
        // Flash 属性仅在重定向后的下一次请求中存活，用于弹出一次性「保存成功」提示条
        redirectAttributes.addFlashAttribute("successMessage", "项目「" + form.getTitle() + "」已保存并同步刷新缓存");
        return "redirect:/admin/projects";
    }

    @PostMapping("/{id}/delete")
    public String deleteProject(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        resumeAdminClient.deleteProject(id);
        redirectAttributes.addFlashAttribute("successMessage", "项目 #" + id + " 已删除");
        return "redirect:/admin/projects";
    }
}
```

#### 代码注解逐一详解（Spring MVC SSR 生态）

| 注解 / 核心对象 | 所属生态 / 库 | 通俗作用与原理 | 常见踩坑与对比 |
| :--- | :--- | :--- | :--- |
| **`@Controller`** | Spring Web (`spring-web`) | 声明这是一个传统 MVC 视图控制器，方法返回的字符串被 `ViewResolver` 视作模板路径（而非 JSON 字符串）。 | 千万不要错写成 `@RestController`，否则浏览器会直接把 `"projects/list"` 当纯文本打出来。 |
| **`@ModelAttribute`** | Spring Web (`spring-web`) | **两种用法**：<br>1. 贴在**参数**上：将 HTML 表单的 `application/x-www-form-urlencoded` 字段绑定到 Java 对象，并自动放回 `Model`；<br>2. 贴在**方法**上：该 Controller 内每个请求都会先执行它，向 `Model` 注入公共变量（如当前导航菜单）。 | REST JSON 提交用 `@RequestBody`，HTML `<form>` 表单提交用 `@ModelAttribute`。 |
| **`Model` / `BindingResult` / `RedirectAttributes`** | Spring Web MVC | `Model` 传递页面渲染数据；`BindingResult` 捕获 `@Valid` 校验失败错误避免抛出 400 异常；`RedirectAttributes.addFlashAttribute()` 在 `redirect:` 后传递一次性提示消息。 | **铁律**：`BindingResult` 必须紧挨在 `@Valid` 参数右侧，中间插了其他参数会直接报错！ |

---

### 9.2 Thymeleaf 模板与布局复用实战

通过 `thymeleaf-layout-dialect` 实现母版布局（所有后台页面共享导航栏与样式），再在子页面中编写业务表单：

```html
<!-- sp_svc_admin/src/main/resources/templates/layout.html -->
<!DOCTYPE html>
<html lang="zh-CN"
      xmlns:th="http://www.thymeleaf.org"
      xmlns:layout="http://www.ultraq.net.nz/thymeleaf/layout"
      xmlns:sec="http://www.thymeleaf.org/extras/spring-security">
<head>
    <meta charset="UTF-8"/>
    <title layout:title-pattern="$CONTENT_TITLE - flsp 管理后台">flsp 管理后台</title>
    <link rel="stylesheet" th:href="@{/css/admin.css}"/>
</head>
<body>
<nav>
    <a th:href="@{/admin}" th:classappend="${activeMenu == 'dashboard'} ? 'active'">概览</a>
    <a th:href="@{/admin/projects}" th:classappend="${activeMenu == 'projects'} ? 'active'">项目管理</a>
    <a th:href="@{/admin/visitors}" th:classappend="${activeMenu == 'visitors'} ? 'active'">访客与邀约</a>
    <!-- 仅已登录管理员可见注销表单（必须用 POST 防止 CSRF 攻击） -->
    <form sec:authorize="isAuthenticated()" th:action="@{/admin/logout}" method="post">
        <span sec:authentication="name">admin</span>
        <button type="submit">退出</button>
    </form>
</nav>

<main>
    <!-- 一次性 Flash 成功提示条 -->
    <div class="alert-success" th:if="${successMessage}" th:text="${successMessage}"></div>
    <!-- 子页面内容注入插槽 -->
    <section layout:fragment="content"></section>
</main>
</body>
</html>
```

```html
<!-- sp_svc_admin/src/main/resources/templates/projects/form.html -->
<!DOCTYPE html>
<html lang="zh-CN"
      xmlns:th="http://www.thymeleaf.org"
      xmlns:layout="http://www.ultraq.net.nz/thymeleaf/layout"
      layout:decorate="~{layout}">
<head>
    <title>编辑项目</title>
</head>
<body>
<section layout:fragment="content">
    <!-- 使用 th:action 时，Spring Security 会自动在表单内插入隐藏的 _csrf token！ -->
    <form th:action="@{/admin/projects}" th:object="${projectForm}" method="post">
        <div>
            <label for="title">项目名称</label>
            <input id="title" type="text" th:field="*{title}"/>
            <!-- 字段校验失败时自动展示 @NotBlank/@Size 提示信息 -->
            <p class="error" th:if="${#fields.hasErrors('title')}" th:errors="*{title}"></p>
        </div>

        <div>
            <label for="summary">项目简介</label>
            <textarea id="summary" th:field="*{summary}"></textarea>
            <p class="error" th:if="${#fields.hasErrors('summary')}" th:errors="*{summary}"></p>
        </div>

        <button type="submit">保存发布</button>
    </form>
</section>
</body>
</html>
```

#### Thymeleaf 高频语法速查表

| 语法 / 属性 | 作用 | 关键细节 |
| :--- | :--- | :--- |
| **`${...}`** | 变量表达式（OGNL / SpEL） | 从 `Model` 读取数据，如 `${project.title}` |
| **`@{...}`** | URL 链接表达式 | 自动补齐上下文路径与查询参数，如 `@{/admin/projects/{id}(id=${p.id})}`；配合 `th:action` 自动注入 CSRF 隐藏域 |
| **`*{...}`** | 选择变量表达式 | 配合父级 `th:object="${form}"` 使用，简化为 `th:field="*{title}"`（自动生成 `id`、`name`、`value`） |
| **`th:text` / `th:utext`** | 文本渲染 | `th:text` 自动 HTML 转义（防 XSS，默认必用）；`th:utext` 渲染原始 HTML（仅限可信内容） |
| **`th:each` / `th:if` / `th:unless`** | 循环与条件渲染 | `th:each="p, stat : ${projects}"` 中 `stat` 提供 `index`/`count`/`first`/`last` |
| **`th:errors`** | 表单校验错误回显 | 自动读取 `BindingResult` 中对应字段的校验消息 |
| **`layout:decorate` / `layout:fragment`** | 模板母版继承 | 来自 `nz.net.ultraq.thymeleaf:thymeleaf-layout-dialect`，避免每个页面复制粘贴导航栏 |
| **`sec:authorize` / `sec:authentication`** | 页面级安全控制 | 来自 `thymeleaf-extras-springsecurity6`，按角色隐藏按钮或展示当前登录用户名 |

---

### 9.3 Spring Security 7 后台表单登录 + Redis 无状态 Session

为了满足 **Serverless 无状态原则**（多实例或冷启动重建不丢失后台登录态），`sp_svc_admin` 开启表单登录并结合 `spring-session-data-redis` 将 Session 托管到 Redis（本地无 Redis 时可通过配置切回内存 Session）：

```java
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class AdminSecurityConfig {

    @Bean
    public SecurityFilterChain adminSecurityFilterChain(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/css/**", "/js/**", "/actuator/health", "/admin/login").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/admin/login")
                        .loginProcessingUrl("/admin/login")
                        .defaultSuccessUrl("/admin", true)
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/admin/logout")
                        .logoutSuccessUrl("/admin/login?logout")
                )
                // 注意：SSR 表单页面必须保留默认开启的 CSRF 防护，不要随意 csrf.disable()！
                .build();
    }
}
```

---

## 第 10 章：企业级数据库迁移 —— Liquibase YAML 实战

生产环境严禁使用 `spring.jpa.hibernate.ddl-auto=update`（不可审计、无法回滚、极易误删或锁表）。最佳实践是：**JPA 固定 `ddl-auto: validate`（只做实体与表结构一致性校验），所有建表、加字段、建索引与演示数据初始化全部交给 Liquibase 版本化管理**。

### 10.1 主编排文件：`db/changelog/db.changelog-master.yaml`

每个微服务拥有独立 PostgreSQL Schema（`resume` / `visitor`），并在 `src/main/resources/db/changelog/` 维护自己的迁移脚本：

```yaml
# sp_svc_resume/src/main/resources/db/changelog/db.changelog-master.yaml
databaseChangeLog:
  - include:
      file: db/changelog/changes/001-init-resume-schema.yaml
  - include:
      file: db/changelog/changes/002-seed-dev-resume-data.yaml
```

### 10.2 建表 + 前置检查 + 回滚变更集：`001-init-resume-schema.yaml`

```yaml
databaseChangeLog:
  - changeSet:
      id: 001-create-profile-and-project-tables
      author: eneisyou
      comment: 初始化个人档案、技能栈与项目经历表
      preConditions:
        - onFail: MARK_RAN
        - not:
            tableExists:
              tableName: t_profile
      changes:
        - createTable:
            tableName: t_profile
            columns:
              - column:
                  name: id
                  type: BIGINT
                  autoIncrement: true
                  constraints:
                    primaryKey: true
                    nullable: false
              - column:
                  name: full_name
                  type: VARCHAR(64)
                  constraints:
                    nullable: false
              - column:
                  name: headline
                  type: VARCHAR(160)
                  constraints:
                    nullable: false
              - column:
                  name: bio
                  type: TEXT
              - column:
                  name: email
                  type: VARCHAR(120)
              - column:
                  name: github_url
                  type: VARCHAR(255)
              - column:
                  name: updated_at
                  type: TIMESTAMPTZ
                  defaultValueComputed: CURRENT_TIMESTAMP
        - createTable:
            tableName: t_project
            columns:
              - column:
                  name: id
                  type: BIGINT
                  autoIncrement: true
                  constraints:
                    primaryKey: true
                    nullable: false
              - column:
                  name: slug
                  type: VARCHAR(80)
                  constraints:
                    nullable: false
                    unique: true
              - column:
                  name: title
                  type: VARCHAR(120)
                  constraints:
                    nullable: false
              - column:
                  name: summary
                  type: VARCHAR(400)
              - column:
                  name: tech_stack
                  type: VARCHAR(255)
              - column:
                  name: highlight
                  type: BOOLEAN
                  defaultValueBoolean: false
              - column:
                  name: display_order
                  type: INT
                  defaultValueNumeric: 0
              - column:
                  name: created_at
                  type: TIMESTAMPTZ
                  defaultValueComputed: CURRENT_TIMESTAMP
        - createIndex:
            indexName: idx_project_display_order
            tableName: t_project
            columns:
              - column:
                  name: display_order
      rollback:
        - dropTable:
            tableName: t_project
        - dropTable:
            tableName: t_profile
```

### 10.3 环境隔离种子数据：`002-seed-dev-resume-data.yaml`

Liquibase 最受企业欢迎的特性之一是 **`context`**——只在本地/开发环境（`spring.liquibase.contexts: dev`）灌入演示数据，生产库（`contexts: prod`）自动跳过：

```yaml
databaseChangeLog:
  - changeSet:
      id: 002-seed-dev-profile
      author: eneisyou
      context: dev
      comment: 仅在 dev 环境写入演示个人档案与项目数据
      changes:
        - insert:
            tableName: t_profile
            columns:
              - column: { name: full_name, value: "Eneisyou" }
              - column: { name: headline, value: "Full-Stack Engineer · Java 25 / Spring Boot 4 / Flutter" }
              - column: { name: bio, value: "专注云原生微服务与跨端高性能交互体验。" }
      rollback:
        - delete:
            tableName: t_profile
            where: full_name = 'Eneisyou'
```

#### Liquibase 核心机制与 GraalVM Native 注意事项

| 概念 / 配置 | 作用与工程最佳实践 |
| :--- | :--- |
| **`id` + `author` + `filepath`** | 共同组成 ChangeSet 的全局唯一主键，存入 `databasechangelog` 表并计算 MD5 校验和。**铁律：已上线执行过的 ChangeSet 严禁修改内容**，新变更必须追加新的 ChangeSet！ |
| **`databasechangeloglock`** | 分布式迁移锁表。多副本微服务同时启动时，保证同一时刻只有 1 个实例执行建表，其余实例等待锁释放。 |
| **`preConditions`** | 幂等防呆校验（如 `tableExists`），配合 `onFail: MARK_RAN` 防止存量库重复建表报错。 |
| **`context: dev` / `prod`** | 通过 `spring.liquibase.contexts` 精确控制哪些脚本只在开发或测试环境执行。 |
| **`rollback`** | 免费开源版即支持精确回滚（配合 `liquibaseRollback` 或 CI 回退流程）。 |
| **GraalVM Native 注意点** | 在 Native Image 下需确保 `db/changelog/**` YAML 文件被打包进原生镜像资源（在 `sp_lib_config` 的 `RuntimeHintsRegistrar` 中显式注册 `hints.resources().registerPattern("db/changelog/*")` 最稳妥）。 |

---

## 第 11 章：Colima、Gradle `bootBuildImage`、CI/CD 与 Serverless 架构

### 11.1 本地 macOS + Colima + `docker-compose.yml` + Testcontainers

在 macOS 上使用 Colima 运行 Docker 时，让 Testcontainers 正确发现 Colima Socket 只需在 `~/.zshrc` 配置：

```bash
export DOCKER_HOST="unix://${HOME}/.colima/default/docker.sock"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE="/var/run/docker.sock"
```

本地开发分工：
- `docker compose up -d`：仅拉起 **PostgreSQL 17 + Redis 7 + RabbitMQ 4**。
- `./gradlew :sp_svc_resume:bootRun`：直接在本机热开发调试微服务，连上述容器。

### 11.2 根工程 `build.gradle.kts` 统一 GraalVM Native 镜像构建

```kotlin
configure(subprojects.filter { it.name.startsWith("sp_svc_") }) {
    apply(plugin = "org.springframework.boot")
    apply(plugin = "org.graalvm.buildtools.native")

    tasks.named<BootBuildImage>("bootBuildImage") {
        imageName.set("ghcr.io/eneisyou/flsp-${project.name}:${project.version}")
        publish.set(providers.gradleProperty("publishImage").orNull == "true")
        environment.set(
            mapOf(
                "BP_NATIVE_IMAGE" to "true",
                "BP_JVM_VERSION" to "25"
            )
        )
        docker {
            publishRegistry {
                username.set(providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR"))
                password.set(providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN"))
            }
        }
    }
}
```

> **为什么不在 macOS 本机直接 push 生产镜像？**  
> Apple Silicon 本机构建的镜像默认是 `linux/arm64`，而 Google Cloud Run 与阿里云 Serverless（FC / SAE）默认运行 `linux/amd64`。因此生产镜像统一由 **GitHub Actions (`ubuntu-latest`)** 构建并推送到 `ghcr.io`（部署阿里云国内区时，在 CI 中顺带同步一份到阿里云 ACR 免费镜像仓库）。

### 11.3 Serverless（GCP Cloud Run / 阿里云 FC）四大编码铁律

| 铁律 | `flsp` 中的具体实现 |
| :--- | :--- |
| **1. 动态监听端口** | 所有微服务 `application.yaml` 均写 `server.port: ${PORT:808x}`（本地固定 8081~8084，上云自动读取平台注入的 `PORT`）。 |
| **2. 彻底无状态** | 禁止写本地磁盘；`sp_svc_admin` 登录态交由 Redis Session 管理；静态头像/封面图走对象存储或 CDN URL。 |
| **3. 常驻任务与 MQ 可开关** | 通过 `app.mq.enabled` 与 `app.scheduling.enabled` 配合 `@ConditionalOnProperty`：本地教学全开，线上缩容到 0 的低成本 Serverless 模式可优雅降级为进程内异步事件 + 云定时 HTTP 触发器（Cloud Scheduler）。 |
| **4. 外部托管存储** | 本地连 `docker-compose`；上云仅修改环境变量 `SPRING_DATASOURCE_URL` / `SPRING_DATA_REDIS_HOST` 即可无缝切换至 Neon / Cloud SQL / 阿里云 RDS 与 Upstash / 阿里云 Redis，业务代码零改动。 |
