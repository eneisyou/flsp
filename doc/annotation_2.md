---

## 第 3 章：请求入站 —— 安全防线（Spring Security 7）、Controller 层、OpenAPI 与全局异常

当一个外部 HTTP 请求（例如 `POST /api/v1/orders`）打到 `svc_order` 的 Tomcat 虚拟线程后，它会严格按以下顺序穿过三道关卡：
1. **Spring Security 过滤链**（先验明身份 JWT/Session，再放行进入 DispatcherServlet）；
2. **Controller 层**（路由分发、解析路径/查询/JSON 参数、执行校验、触发方法级权限检查）；
3. **全局异常处理**（如果校验失败、权限不足或业务抛错，统一拦截并封装成标准 `ApiResponse` 返回给前端）。

### 3.1 安全配置源码：`svc_order/.../config/SecurityConfig.java`

```java
package com.example.api.order.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security 7 安全配置类：无状态 API 过滤链 + 开启方法级细粒度鉴权
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true, jsr250Enabled = true)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 放行健康检查与 OpenAPI Swagger 文档
                        .requestMatchers("/actuator/health", "/v3/api-docs/**", "/swagger-ui/**").permitAll()
                        // 其余业务接口必须认证
                        .anyRequest().authenticated()
                )
                .httpBasic(Customizer.withDefaults()) // 演示用 Basic，生产环境替换为 .oauth2ResourceServer(jwt)
                .build();
    }
}
```

#### 代码注解逐一详解（Spring Security 7 生态）

| 注解 | 所属生态 / 库 | 通俗作用与原理 | 同类可替换注解 / 避坑指南 |
| :--- | :--- | :--- | :--- |
| **`@EnableWebSecurity`** | Spring Security (`spring-security-config`) | 启用 Spring Security 的 Web 过滤链装配机制，允许你通过自定义 `SecurityFilterChain` Bean 接管登录认证、白名单放行、CSRF 与 CORS 规则。 | 响应式架构（WebFlux）下对应注解为 **`@EnableWebFluxSecurity`**。注意：Spring Security 6/7 已彻底移除旧版继承 `WebSecurityConfigurerAdapter` 的写法。 |
| **`@EnableMethodSecurity`** | Spring Security (`spring-security-config`) | 开启方法级安全切面，让你可以直接在 Controller 或 Service 方法上贴 `@PreAuthorize`、`@PostAuthorize` 等注解。默认 `prePostEnabled = true`；开启 `jsr250Enabled = true` 后还能用 Jakarta 标准注解 `@RolesAllowed`。 | 正式取代已废弃的旧版 `@EnableGlobalMethodSecurity`。 |

---

### 3.2 下单入参 DTO 源码：`svc_order/.../controller/CreateOrderRequest.java`

```java
package com.example.api.order.controller;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Schema(description = "创建订单请求参数")
public record CreateOrderRequest(
        @Schema(description = "下单用户 ID", example = "1001")
        @NotNull(message = "用户 ID 不能为空")
        Long userId,

        @Schema(description = "商品 SKU 编码", example = "SKU-9527")
        @NotBlank(message = "商品 SKU 不能为空")
        String skuCode,

        @Schema(description = "订单总金额（元）", example = "199.90")
        @NotNull(message = "金额不能为空")
        @DecimalMin(value = "0.01", message = "订单金额必须大于 0")
        BigDecimal amount
) {
}
```

---

### 3.3 订单控制器源码：`svc_order/.../controller/OrderController.java`

```java
package com.example.api.order.controller;

import com.example.api.common.annotation.AuditLog;
import com.example.api.common.model.ApiResponse;
import com.example.api.order.entity.OrderEntity;
import com.example.api.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "订单管理 API", description = "提供订单创建、查询、状态变更与删除接口")
@Validated
@RestController
@RequestMapping("/api/v1/orders")
@CrossOrigin(origins = "[https://shop.example.com](https://shop.example.com)")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @Operation(summary = "创建新订单", description = "校验用户有效性并落库，成功后发布领域事件")
    @AuditLog(action = "创建订单")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ApiResponse<Long> createOrder(
            @RequestBody @Valid CreateOrderRequest request,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId,
            @AuthenticationPrincipal UserDetails currentUser
    ) {
        Long orderId = orderService.createOrder(request, currentUser.getUsername(), traceId);
        return ApiResponse.ok(orderId);
    }

    @Operation(summary = "按 ID 查询订单详情")
    @GetMapping("/{id}")
    // 方法执行后校验返回值：仅管理员或订单本人可查看，防止越权水平越界（IDOR）
    @PostAuthorize("hasRole('ADMIN') or returnObject.data.createdBy == authentication.name")
    public ApiResponse<OrderEntity> getOrder(
            @Parameter(description = "订单主键 ID") @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean includeItems,
            @CookieValue(name = "region", defaultValue = "JP") String region
    ) {
        return ApiResponse.ok(orderService.getOrderById(id));
    }

    @Operation(summary = "全量更新订单")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> replaceOrder(@PathVariable Long id, @RequestBody @Valid CreateOrderRequest req) {
        orderService.updateOrderAmount(id, req.amount());
        return ApiResponse.ok(null);
    }

    @Operation(summary = "局部更新订单状态")
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> patchStatus(@PathVariable Long id, @RequestParam String status) {
        orderService.updateOrderStatus(id, status);
        return ApiResponse.ok(null);
    }

    @Operation(summary = "取消并删除订单")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void deleteOrder(@PathVariable Long id) {
        orderService.deleteOrder(id);
    }
}
```

#### 代码注解逐一详解（Spring Web MVC + Security 方法鉴权 + OpenAPI + Lombok）

| 注解 | 所属生态 / 库 | 通俗作用与原理 | 同类可替换注解 / 选型说明 |
| :--- | :--- | :--- | :--- |
| **`@RestController`** | Spring Web (`spring-web`) | 组合了 `@Controller` + `@ResponseBody`。声明这是一个 REST 接口控制器，所有方法的返回值直接由 Jackson 序列化为 JSON 写入 HTTP 响应体。 | 如果返回服务端渲染页面（如 Thymeleaf HTML 模板），请使用 **`@Controller`**，并在个别需要返回 JSON 的方法上单独加 `@ResponseBody`。 |
| **`@RequestMapping`** | Spring Web (`spring-web`) | 定义公共 URL 路径前缀（如 `/api/v1/orders`），也可指定 `produces`/`consumes` 媒体类型。 | 贴在方法上时，优先使用下方语义化映射注解，代码更清晰。 |
| **`@GetMapping` / `@PostMapping` / `@PutMapping` / `@PatchMapping` / `@DeleteMapping`** | Spring Web (`spring-web`) | RESTful 语义化路由快捷注解，分别对应查询、新建、全量替换、局部修改、删除 5 种 HTTP 动词。 | 均为 `@RequestMapping(method = RequestMethod.XXX)` 的语法糖。 |
| **`@PathVariable`** | Spring Web (`spring-web`) | 提取 URL 路径模板中的变量（如 `/api/v1/orders/{id}` 中的 `id`）。编译开启 `-parameters` 且参数名与占位符一致时，可省略括号里的名字。 | 无替代，路径参数唯一写法。 |
| **`@RequestParam`** | Spring Web (`spring-web`) | 提取 URL 查询串（如 `?includeItems=true`）或 `x-www-form-urlencoded` 表单字段。支持 `required` 与 `defaultValue`。 | 如果查询参数有 5~6 个，不要写一长串 `@RequestParam`，直接封装成一个对象（如 `PageQuery`），Spring 会自动绑定（或显式加 **`@ModelAttribute`**）。 |
| **`@RequestBody`** | Spring Web (`spring-web`) | 读取 HTTP 请求体中的 JSON 原始流，经由 Jackson 反序列化为 Java 对象或 `record`。一个方法最多只能有一个 `@RequestBody`。 | 文件上传（`multipart/form-data`）场景换用 **`@RequestPart`**。 |
| **`@RequestHeader`** & **`@CookieValue`** | Spring Web (`spring-web`) | 分别提取指定 HTTP 请求头（如 `X-Trace-Id`、`Authorization`）和浏览器 Cookie 中的键值。 | 也可以通过注入 `HttpServletRequest` 手动获取，但注解方式更声明式且易读。 |
| **`@ResponseStatus`** | Spring Web (`spring-web`) | 显式指定接口成功（或自定义异常）返回给前端的 HTTP 状态码（如创建资源返回 `201 CREATED`，删除返回 `204 NO_CONTENT`）。 | 当需要根据业务逻辑动态返回不同状态码或自定义响应头时，直接将方法返回值改为 **`ResponseEntity<T>`** 替代。 |
| **`@CrossOrigin`** | Spring Web (`spring-web`) | 在单个 Controller 或方法上精细开启浏览器跨域（CORS）许可。 | 生产环境通常在 `WebMvcConfigurer` 或 API 网关统一配置全局 CORS，避免散落在每个 Controller 里。 |
| **`@Valid`** | Jakarta Validation (`jakarta.validation`) | 触发对 `@RequestBody` 对象内部所有 `@NotNull`、`@NotBlank`、`@DecimalMin` 等约束的校验；支持嵌套对象级联校验。 | 若需要**分组校验**（例如新建时 `id` 必须为空、修改时 `id` 必须非空），改用 Spring 的 **`@Validated(UpdateGroup.class)`**。 |
| **`@PreAuthorize`** & **`@PostAuthorize`** | Spring Security (`spring-security-core`) | 方法级细粒度权限守门员（支持完整 SpEL 表达式）。`@PreAuthorize` 在方法执行**前**拦截（最常用）；`@PostAuthorize` 在方法执行**后**检查返回值 `returnObject` 是否属于当前用户（防越权读取）。 | 简单角色校验可用 Jakarta 标准的 **`@RolesAllowed("ADMIN")`** 或 Spring Security 的 **`@Secured("ROLE_ADMIN")`**（但这两者不支持 SpEL 表达式）。 |
| **`@AuthenticationPrincipal`** | Spring Security (`spring-security-core`) | 在 Controller 参数中直接注入当前已登录用户的身份对象（`UserDetails`、`Jwt` 或自定义 Principal），免去手写 `SecurityContextHolder.getContext().getAuthentication()` 的样板代码。 | 也可注入标准的 `java.security.Principal` 接口（但只能拿到用户名，拿不到扩展字段）。 |
| **`@RequiredArgsConstructor`** | Lombok (`org.projectlombok`) | **2026 依赖注入最佳拍档**：自动为所有 `private final` 字段生成构造器。Spring 发现类只有一个构造器时会自动完成依赖注入，彻底省去手写构造器和 `@Autowired`。 | 手写标准构造器即可完全替代。 |
| **`@Tag` / `@Operation` / `@Parameter` / `@Schema`** | SpringDoc OpenAPI (`swagger-annotations-jakarta`) | 自动生成符合 OpenAPI 3.1 标准的 Swagger 在线接口文档与前端 TypeScript SDK 契约：`@Tag` 分组接口、`@Operation` 描述单个接口、`@Parameter` 说明参数、`@Schema` 标注 DTO 字段与示例值。 | 老旧项目用 Swagger 2（`@Api`/`@ApiModel`），Spring Boot 3/4 已全面切换至 OpenAPI 3 的 `io.swagger.v3` 体系。 |

---

### 3.4 公共异常与全局异常拦截：`lib_common/.../exception/`

如果上述 `@Valid` 校验没通过，或者业务层抛出异常，请求不会把难看的堆栈直接暴露给前端，而是立刻进入 `lib_common` 提供的统一异常处理器。

```java
// lib_common/src/main/java/com/example/api/common/exception/BusinessException.java
package com.example.api.common.exception;

import lombok.Getter;

@Getter
public class BusinessException extends RuntimeException {
    private final int code;

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }
}
```

```java
// lib_common/src/main/java/com/example/api/common/exception/GlobalExceptionHandler.java
package com.example.api.common.exception;

import com.example.api.common.model.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * 跨微服务复用的全局异常处理切面：只要微服务扫描到 com.example.api 即可自动生效
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleValidationError(MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return ApiResponse.error(400, "参数校验失败: " + msg);
    }

    @ExceptionHandler(BusinessException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    public ApiResponse<Void> handleBusinessError(BusinessException ex) {
        log.warn("业务异常 [{}]: {}", ex.getCode(), ex.getMessage());
        return ApiResponse.error(ex.getCode(), ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiResponse<Void> handleUnexpectedError(Exception ex) {
        log.error("系统未知异常", ex);
        return ApiResponse.error(500, "服务器内部繁忙，请稍后重试");
    }
}
```

#### 代码注解逐一详解（全局异常增强）

| 注解 | 所属生态 / 库 | 通俗作用与原理 | 同类可替换注解 / 现代标准 |
| :--- | :--- | :--- | :--- |
| **`@RestControllerAdvice`** | Spring Web (`spring-web`) | 组合了 `@ControllerAdvice` + `@ResponseBody`。像一张大网罩在所有 Controller 上空，专门统一拦截异常（也可搭配 `@InitBinder` 做全局参数预处理）。 | 若返回 HTML 错误页，用 **`@ControllerAdvice`**；若遵循 RFC 9457 标准错误格式，Spring 6/7 还内置了 **`ProblemDetail`** 返回体与 `ResponseEntityExceptionHandler` 基类。 |
| **`@ExceptionHandler`** | Spring Web (`spring-web`) | 声明该方法专门兜底哪种异常类型，匹配规则遵循「最精确子类优先」。 | 也可贴在单个 Controller 内部，仅处理该控制器自己的局部异常。 |

---

### 3.5 被调用方微服务示例：`svc_user`（端口 `8081`）

为了确保整个多模块工程可以真实跑通微服务间 RPC 调用，这里补全 `svc_user` 模块的 3 个核心文件：

```yaml
# svc_user/src/main/resources/application.yml
server:
  port: 8081
spring:
  application:
    name: svc-user
  threads:
    virtual:
      enabled: true
  cloud:
    consul:
      host: localhost
      port: 8500
```

```java
// svc_user/src/main/java/com/example/api/user/UserApplication.java
package com.example.api.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication(scanBasePackages = "com.example.api")
@EnableDiscoveryClient
public class UserApplication {
    public static void main(String[] args) {
        SpringApplication.run(UserApplication.class, args);
    }
}
```

```java
// svc_user/src/main/java/com/example/api/user/dto/UserSummaryDto.java
package com.example.api.user.dto;

public record UserSummaryDto(Long id, String username, String tier, boolean active) {}
```

```java
// svc_user/src/main/java/com/example/api/user/controller/UserController.java
package com.example.api.user.controller;

import com.example.api.common.model.ApiResponse;
import com.example.api.user.dto.UserSummaryDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    @GetMapping("/{id}")
    public ApiResponse<UserSummaryDto> getUserSummary(@PathVariable Long id) {
        return ApiResponse.ok(new UserSummaryDto(id, "zhangsan", "VIP", true));
    }
}
```

---

## 第 4 章：横切拦截与模块解耦 —— AOP 切面、Micrometer 可观测性与事务事件

请求刚踏进 `OrderController.createOrder()` 之前，会先穿过 **AOP 切面代理**（记录审计日志、统计耗时、写入 OpenTelemetry 分布式链路追踪 Span）；当后续数据库事务成功提交后，**事务绑定事件监听器**才会被精准唤醒，保证「数据库和下游通知绝对一致」。

### 4.1 审计切面与可观测性源码：`svc_order/.../aspect/AuditAspect.java`

```java
package com.example.api.order.aspect;

import com.example.api.common.annotation.AuditLog;
import io.micrometer.observation.annotation.Observed;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.After;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * AOP 审计切面：拦截所有贴了 @AuditLog 的方法，演示全部 5 种通知类型与切面优先级
 */
@Slf4j
@Aspect
@Component
@Order(10)
public class AuditAspect {

    /**
     * 抽取可复用的切入点：匹配任意贴了 @AuditLog 注解的方法
     */
    @Pointcut("@annotation(auditLog)")
    public void auditPointcut(AuditLog auditLog) {
    }

    /**
     * 1. 环绕通知（能力最强）：既能改入参、也能算耗时、还能决定是否放行或吞掉异常
     */
    @Around("auditPointcut(auditLog)")
    @Observed(name = "order.audit.around", contextualName = "audit-log-wrapper")
    public Object aroundAudit(ProceedingJoinPoint pjp, AuditLog auditLog) throws Throwable {
        long startNs = System.nanoTime();
        try {
            Object result = pjp.proceed(); // 放行执行真实目标方法
            long costMs = (System.nanoTime() - startNs) / 1_000_000;
            log.info("[AOP-Around] 操作 [{}] 完成 | 方法: {} | 耗时: {}ms",
                    auditLog.action(), pjp.getSignature().toShortString(), costMs);
            return result;
        } catch (Throwable ex) {
            long costMs = (System.nanoTime() - startNs) / 1_000_000;
            log.error("[AOP-Around] 操作 [{}] 失败 | 耗时: {}ms | 原因: {}",
                    auditLog.action(), costMs, ex.getMessage());
            throw ex; // 务必重新抛出，避免破坏事务回滚和全局异常处理！
        }
    }

    /**
     * 2. 前置通知：目标方法执行前触发
     */
    @Before("auditPointcut(auditLog)")
    public void beforeAudit(JoinPoint jp, AuditLog auditLog) {
        if (auditLog.logArgs()) {
            log.debug("[AOP-Before] 开始执行 [{}], 入参: {}", auditLog.action(), Arrays.toString(jp.getArgs()));
        }
    }

    /**
     * 3. 返回通知：仅当方法正常返回后触发，可拿到返回值
     */
    @AfterReturning(pointcut = "auditPointcut(auditLog)", returning = "retVal")
    public void afterReturningAudit(AuditLog auditLog, Object retVal) {
        log.debug("[AOP-AfterReturning] 操作 [{}] 返回结果: {}", auditLog.action(), retVal);
    }

    /**
     * 4. 异常通知：仅当方法抛出异常时触发
     */
    @AfterThrowing(pointcut = "auditPointcut(auditLog)", throwing = "ex")
    public void afterThrowingAudit(AuditLog auditLog, Exception ex) {
        log.warn("[AOP-AfterThrowing] 操作 [{}] 捕获异常类型: {}", auditLog.action(), ex.getClass().getSimpleName());
    }

    /**
     * 5. 最终后置通知：无论成功还是异常都会执行（相当于 Java 的 finally 块）
     */
    @After("auditPointcut(auditLog)")
    public void afterFinallyAudit(AuditLog auditLog) {
        log.debug("[AOP-After] 操作 [{}] 切面清理收尾", auditLog.action());
    }
}
```

#### 代码注解逐一详解（AspectJ / Spring AOP + Micrometer 可观测性）

| 注解 | 所属生态 / 库 | 通俗作用与原理 | 同类可替换注解 / 避坑指南 |
| :--- | :--- | :--- | :--- |
| **`@Aspect`** | AspectJ (`org.aspectj:aspectjweaver`) + Spring AOP 驱动 | 声明当前类是一个切面类。**注意**：`@Aspect` 不会自动注册 Bean，必须同时贴上 `@Component` 交给 Spring 托管。 | 底层 Spring AOP 基于运行时动态代理（JDK/CGLIB），因此**同一个类内部 `this.method()` 自调用不会触发 AOP**（`@Transactional`、`@Async`、`@Cacheable` 同理！）。 |
| **`@Pointcut`** | AspectJ (`org.aspectj`) | 定义可复用的切入点规则，常用表达式有 `@annotation(...)`（按注解拦截）、`execution(* com.example..service.*.*(..))`（按包和方法签名拦截）。 | 规则简单时可直接写在 `@Around("...")` 括号里，无需单独抽 `@Pointcut`。 |
| **`@Around` / `@Before` / `@After` / `@AfterReturning` / `@AfterThrowing`** | AspectJ (`org.aspectj`) | AOP 五大通知织入点。实战中 **`@Around` 覆盖了 80% 以上的场景**（统计耗时、分布式锁、限流、幂等防重）；若只做纯记录不干预执行流，用 `@Before`/`@AfterReturning` 更轻量。 | 拦截 Web 请求（如鉴权、TraceId 注入）时，往往比 AOP 更合适的是 Spring MVC 的 `HandlerInterceptor` 或 Servlet `Filter`。 |
| **`@Order`** | Spring Framework (`spring-core`) | 控制多个切面（或同类型 Bean 列表）的执行顺序，**数字越小优先级越高（越靠近外层洋葱皮）**。例如：把分布式锁切面的 `@Order` 设为比事务切面更小，确保「先加锁 → 开事务 → 提交事务 → 再释放锁」。 | 接口替代方案：实现 `Ordered` 接口。 |
| **`@Observed`** | Micrometer (`io.micrometer:micrometer-observation`) | **Spring Boot 3/4 可观测性一等公民**：贴上它后，Micrometer 会同时自动产生 **Prometheus 指标（Metrics）** 和 **OpenTelemetry 分布式追踪链路（Tracing Span）**，一次标注双重观测。 | 仅需记录方法耗时指标、不需要链路追踪时，可用旧版 **`@Timed`**（`io.micrometer.core.annotation.Timed`）。 |

---

### 4.2 应用内事务事件监听器源码：`svc_order/.../aspect/OrderEventListener.java`

```java
package com.example.api.order.aspect;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;

/**
 * 领域事件模型与监听器：彻底解耦「核心落库」与「周边动作（发 MQ、发通知、统计更新）」
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventListener {

    private final RabbitTemplate rabbitTemplate;

    /**
     * 订单创建领域事件（不可变 record）
     */
    public record OrderCreatedEvent(Long orderId, Long userId, String skuCode, BigDecimal amount) {}

    /**
     * 普通同步事件监听：只要 publishEvent 被调用就立刻在同一线程执行（不关心事务是否最终提交）
     */
    @EventListener(condition = "#event.amount().compareTo(new java.math.BigDecimal('1000')) >= 0")
    public void onHighValueOrder(OrderCreatedEvent event) {
        log.info("[普通事件] 监测到大额事件 orderId={}, 金额={}, 触发风控打标", event.orderId(), event.amount());
    }

    /**
     * 【生产环境黄金组合】@Async + @TransactionalEventListener(AFTER_COMMIT)：
     * 1. 严格等到数据库事务真正 COMMIT 成功后才触发，彻底杜绝「数据库回滚了但 RabbitMQ 消息却发出去了」的幽灵数据事故；
     * 2. 叠加 @Async 在虚拟线程中异步投递 RabbitMQ，不拖慢主接口响应时间。
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderCommittedPublishMq(OrderCreatedEvent event) {
        log.info("[事务提交后事件] 业务单 {} 已安全落库，开始向 RabbitMQ 发送消息...", event.orderId());
        rabbitTemplate.convertAndSend("flsp.events.exchange", "order.created",
                "ORDER_CREATED:" + event.orderId() + ":" + event.skuCode());
    }
}
```

#### 代码注解逐一详解（Spring 事件驱动）

| 注解 | 所属生态 / 库 | 通俗作用与原理 | 同类可替换方案 / 关键细节 |
| :--- | :--- | :--- | :--- |
| **`@EventListener`** | Spring Framework (`spring-context`) | 监听通过 `ApplicationEventPublisher.publishEvent(...)` 发布的任意 Java 对象事件，支持 `condition` 写 SpEL 条件过滤。适合**单体/单个微服务内部**模块解耦。 | 传统写法是实现 `ApplicationListener<E>` 接口（较繁琐，已被注解取代）。 |
| **`@TransactionalEventListener`** | Spring Framework (`spring-tx`) | `@EventListener` 的事务增强版，可精确绑定到事务生命周期的 4 个节点：`BEFORE_COMMIT`、`AFTER_COMMIT`（默认，最常用）、`AFTER_ROLLBACK`（失败补偿清理）、`AFTER_COMPLETION`。 | **避坑提示**：如果在 `AFTER_COMMIT` 回调里还要执行新的数据库写操作，原事务已经结束了，必须额外标注 `@Transactional(propagation = Propagation.REQUIRES_NEW)` 才会提交！ |

---

## 第 5 章：业务编排与微服务通信 —— Service 层、声明式 HTTP、熔断治理、RabbitMQ 与 Spring AI 2.0

现在请求正式进入业务心脏 `OrderService`。在真实微服务中，一个业务流程通常会同时涉及：
- 调用兄弟微服务校验数据或聚合上下文（**Spring 7 声明式 HTTP + 熔断降级**）；
- 本地数据库写入 + 缓存更新 + 事务控制（**Spring Transaction + Cache**）；
- 定时任务 + 虚拟线程异步任务（**Spring Scheduling / Async**）；
- 异步消费业务通知与变更事件（**Spring AMQP / RabbitMQ + 死信队列**）；
- 供大模型数字分身调用的 AI 工具暴露（**Spring AI 2.0 Tool Calling**）。

### 5.1 声明式微服务客户端源码：`svc_order/.../client/UserServiceClient.java`

```java
package com.example.api.order.client;

import com.example.api.common.model.ApiResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * Spring 6/7 原生声明式 HTTP 客户端（结合第 2 章启动类的 @ImportHttpServices 自动注册为 Bean）
 * 结合 @LoadBalanced RestClient.Builder，http://svc-user 会自动经由 Consul 解析到 svc_user 实例
 */
@HttpExchange(url = "http://svc-user/api/v1/users", accept = "application/json")
public interface UserServiceClient {

    record UserSummary(Long id, String username, String tier, boolean active) {}

    @GetExchange("/{id}")
    ApiResponse<UserSummary> getUserSummary(@PathVariable Long id);
}
```

#### 代码注解逐一详解（Spring 7 HTTP Interface Client）

| 注解 | 所属生态 / 库 | 通俗作用与原理 | 同类可替换注解 / 2026 趋势 |
| :--- | :--- | :--- | :--- |
| **`@HttpExchange`** | Spring Web (`spring-web`) | 声明这是一个 HTTP 服务调用接口，定义公共基础路径、请求头与媒体类型。底层由 Spring 7 自动绑定 `RestClient`（同步+虚拟线程）或 `WebClient`（响应式）生成动态代理。 | 正式成为 **Spring Cloud OpenFeign（`@FeignClient`）** 的官方继任者。不仅零第三方重依赖，而且原生兼容 GraalVM Native Image 编译。 |
| **`@GetExchange` / `@PostExchange` / `@PutExchange` / `@DeleteExchange` / `@PatchExchange`** | Spring Web (`spring-web`) | 对应发送不同 HTTP 方法的客户端请求，方法参数可直接复用熟悉的 `@PathVariable`、`@RequestParam`、`@RequestBody`、`@RequestHeader`。 | 对应 OpenFeign 里的 `@GetMapping` 复用写法，但在 Spring 原生规范中清晰区分了服务端（`*Mapping`）与客户端（`*Exchange`），不会再被误扫成 Controller 暴露出去。 |

---

### 5.2 核心业务服务源码：`svc_order/.../service/OrderService.java`

```java
package com.example.api.order.service;

import com.example.api.common.exception.BusinessException;
import com.example.api.order.aspect.OrderEventListener.OrderCreatedEvent;
import com.example.api.order.client.UserServiceClient;
import com.example.api.order.controller.CreateOrderRequest;
import com.example.api.order.entity.OrderEntity;
import com.example.api.order.manager.OrderCacheManager;
import com.example.api.order.repository.OrderJpaRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Slf4j
@Service
@RefreshScope
@RequiredArgsConstructor
public class OrderService {

    private final OrderJpaRepository orderRepository;
    private final OrderCacheManager orderCacheManager;
    private final UserServiceClient userServiceClient;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${app.order.max-timeout-minutes:30}")
    private int maxTimeoutMinutes;

    /**
     * 核心下单流程：跨微服务校验用户（带熔断重试） -> 事务落库 -> 发布事务提交后事件
     */
    @Transactional(rollbackFor = Exception.class)
    @CircuitBreaker(name = "svcUser", fallbackMethod = "createOrderFallback")
    @Retry(name = "svcUser")
    public Long createOrder(CreateOrderRequest req, String operator, String traceId) {
        // 1. 远程 RPC 调用 svc_user 校验用户状态
        var userResp = userServiceClient.getUserSummary(req.userId());
        if (userResp == null || userResp.data() == null || !userResp.data().active()) {
            throw new BusinessException(4001, "用户不存在或账号已冻结");
        }

        // 2. 构造实体并持久化到 PostgreSQL
        OrderEntity entity = new OrderEntity();
        entity.setUserId(req.userId());
        entity.setSkuCode(req.skuCode());
        entity.setAmount(req.amount());
        entity.setStatus("PENDING_PAYMENT");
        entity.setCreatedBy(operator);
        OrderEntity saved = orderRepository.save(entity);

        // 3. 发布领域事件（事务真正 commit 后才会触发投递 RabbitMQ）
        eventPublisher.publishEvent(new OrderCreatedEvent(
                saved.getId(), saved.getUserId(), saved.getSkuCode(), saved.getAmount()));

        log.info("下单成功 orderId={}, traceId={}", saved.getId(), traceId);
        return saved.getId();
    }

    /**
     * 当 svc_user 宕机或响应超时触发熔断时的优雅降级方法（签名需与原方法一致，末尾多一个 Throwable）
     */
    public Long createOrderFallback(CreateOrderRequest req, String operator, String traceId, Throwable ex) {
        log.error("调用 svc_user 触发熔断降级, traceId={}, 原因={}", traceId, ex.getMessage());
        throw new BusinessException(5030, "用户校验服务暂时不可用，请稍后再试");
    }

    /**
     * 只读事务优化：Hibernate 会跳过脏检查，且主从分离架构下可自动路由到从库
     */
    @Transactional(readOnly = true)
    public OrderEntity getOrderById(Long id) {
        return orderCacheManager.getOrLoadOrder(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateOrderAmount(Long id, BigDecimal newAmount) {
        OrderEntity entity = orderRepository.findById(id)
                .orElseThrow(() -> new BusinessException(4040, "订单不存在"));
        entity.setAmount(newAmount);
        OrderEntity updated = orderRepository.save(entity);
        orderCacheManager.refreshOrderCache(updated);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateOrderStatus(Long id, String status) {
        int rows = orderRepository.updateStatusById(id, status);
        if (rows == 0) {
            throw new BusinessException(4040, "订单不存在");
        }
        orderCacheManager.evictOrderCache(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteOrder(Long id) {
        orderRepository.deleteById(id);
        orderCacheManager.evictOrderCache(id);
    }

    /**
     * 异步发送邮件/短信通知（在虚拟线程中运行，不阻塞主链路）
     */
    @Async
    public void sendPaymentSuccessNotice(Long orderId) {
        log.info("[异步通知] 订单 {} 支付成功，发送站内信（虚拟线程={}）",
                orderId, Thread.currentThread().isVirtual());
    }

    /**
     * 定时任务：每 5 分钟自动扫描关闭超时未支付订单
     */
    @Scheduled(cron = "0 */5 * * * ?")
    @Transactional(rollbackFor = Exception.class)
    public void closeTimeoutOrders() {
        Instant deadline = Instant.now().minus(maxTimeoutMinutes, ChronoUnit.MINUTES);
        int closed = orderRepository.closeExpiredOrders("PENDING_PAYMENT", "CANCELLED", deadline);
        if (closed > 0) {
            log.info("[定时关单] 自动关闭超时订单数量: {}", closed);
        }
    }
}
```

#### 代码注解逐一详解（Service 层、事务、定时、Spring Cloud 治理与容错）

| 注解 | 所属生态 / 库 | 通俗作用与原理 | 同类可替换注解 / 2026 新动态 |
| :--- | :--- | :--- | :--- |
| **`@Service`** | Spring Framework (`spring-context`) | 标记业务逻辑组件并注册为 Spring Bean。功能上与 `@Component` 完全一致，但从架构语义上明确「这里是业务层」。 | 通用组件用 `@Component`；持久层用 `@Repository`（额外带异常翻译）；缓存/三方聚合层常用 `@Component` 或自定义 `@Manager`。 |
| **`@Transactional`** | Spring Framework (`spring-tx`) | 声明式数据库事务控制。**两大必知细节**：<br>1. 默认只对 `RuntimeException` 和 `Error` 回滚，生产环境务必写 `rollbackFor = Exception.class` 覆盖受检异常；<br>2. 查询方法加 `readOnly = true` 能显著降低 Hibernate 内存开销并支持读写分离。 | Jakarta EE 规范也有同名 `@jakarta.transaction.Transactional`（Spring 也支持它），但 Spring 原生版本支持 `readOnly`、`isolation`、`timeout` 等更丰富属性，因此首选 `org.springframework.transaction.annotation.Transactional`。 |
| **`@RefreshScope`** | Spring Cloud (`spring-cloud-context`) | 配置热更新神器。当你在 Consul / Nacos / Spring Cloud Config 修改了 `app.order.max-timeout-minutes` 并触发刷新事件后，Spring 会懒重建该 Bean 代理，**无需重启微服务**即可生效新配置。 | 如果配置写在 `@ConfigurationProperties` 类上，在 Spring Cloud 环境下本身就支持自动热重绑定，甚至不需要 `@RefreshScope`。 |
| **`@CircuitBreaker`** & **`@Retry`** | Resilience4j (`io.github.resilience4j`) | 微服务高可用容错双子星：`@CircuitBreaker` 像电路保险丝，当 `svc_user` 错误率飙升时自动「跳闸」直接走 `fallbackMethod` 防止雪崩；`@Retry` 针对瞬时网络抖动自动重试。同族还有 **`@RateLimiter`**（限流）和 **`@Bulkhead`**（舱壁隔离）。 | **Spring Framework 7 原生新特性**：Spring 7 已在核心库内置了轻量级原生容错注解 **`@Retryable`** 与 **`@ConcurrencyLimit`**（`org.springframework.resilience.annotation.*`，由 `@EnableResilientMethods` 开启）。若只需简单重试与限流可免引入第三方库；但完整熔断器状态机仍由 Resilience4j 承担。 |
| **`@Async`** | Spring Framework (`spring-context`) | 让方法异步运行在后台执行器中（Spring Boot 4 开启虚拟线程后自动跑在虚拟线程上）。切记：方法返回类型应为 `void` 或 `CompletableFuture<T>`，且不能被同类内部直接调用。 | 若有多个不同用途线程池，可通过 `@Async("mailExecutor")` 指定 Bean 名称。 |
| **`@Scheduled`** | Spring Framework (`spring-context`) | 声明单机定时任务，支持 `cron`（日历表达式）、`fixedRate`（固定频率触发）、`fixedDelay`（上次执行完再隔多久触发）。 | 多副本集群环境建议搭配 ShedLock 的 **`@SchedulerLock`** 防重跑，或迁移至独立分布式调度平台。 |

---

### 5.3 RabbitMQ 消息队列消费与死信队列源码：`sp_svc_visitor/.../mq/VisitorEventConsumer.java`

微服务间强一致/即时查询走 `@HttpExchange`，而异步解耦、通知投递与失败重试（例如面试官提交面试邀约后异步发送通知、简历更新后通知数字分身刷新缓存）则由轻量级 **RabbitMQ（Spring AMQP）** 承担。同时配合 `@ConditionalOnProperty` 开关，方便在 Serverless 缩容到 0 的环境下按需降级为进程内异步事件。

```java
package me.eneisyou.flsp.visitor.mq;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Argument;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.mq", name = "enabled", havingValue = "true", matchIfMissing = true)
public class VisitorEventConsumer {

    /**
     * 消费面试邀约事件：
     * 1. 通过 @QueueBinding 声明式自动创建队列、Topic 交换机并绑定死信交换机（DLX）；
     * 2. 配合 application.yml 中 spring.rabbitmq.listener.simple.retry 自动指数退避重试 3 次；
     * 3. 超过最大重试次数后拒绝重新入队（default-requeue-rejected=false），自动路由进死信队列（DLQ）。
     */
    @RabbitListener(
            bindings = @QueueBinding(
                    value = @Queue(
                            name = "flsp.visitor.invite.queue",
                            durable = "true",
                            arguments = {
                                    @Argument(name = "x-dead-letter-exchange", value = "flsp.dlx.exchange"),
                                    @Argument(name = "x-dead-letter-routing-key", value = "visitor.invite.dlq")
                            }
                    ),
                    exchange = @Exchange(name = "flsp.events.exchange", type = ExchangeTypes.TOPIC, durable = "true"),
                    key = "visitor.invite.created"
            )
    )
    public void onInterviewInvited(
            @Payload String invitePayload,
            @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey,
            @Header(name = AmqpHeaders.DELIVERY_TAG, required = false) Long deliveryTag
    ) {
        log.info("[RabbitMQ 消费] 收到面试邀约消息 routingKey={}, deliveryTag={}, payload={}",
                routingKey, deliveryTag, invitePayload);
        // 执行邮件/Webhook 异步通知逻辑；若抛出异常将触发自动重试，最终进入死信队列
    }

    /**
     * 死信队列（Dead Letter Queue, DLQ）兜底处理器：3 次重试全部失败后的告警与人工介入入口
     */
    @RabbitListener(
            bindings = @QueueBinding(
                    value = @Queue(name = "flsp.visitor.invite.dlq", durable = "true"),
                    exchange = @Exchange(name = "flsp.dlx.exchange", type = ExchangeTypes.DIRECT, durable = "true"),
                    key = "visitor.invite.dlq"
            )
    )
    public void handleDeadLetter(
            @Payload String payload,
            @Header(name = "x-death", required = false) Object xDeathHeader
    ) {
        log.error("[RabbitMQ 死信告警] 面试邀约通知多次消费失败，已进入死信队列等待排查, xDeath={}, payload={}",
                xDeathHeader, payload);
    }
}
```

#### 代码注解逐一详解（Spring AMQP / RabbitMQ）

| 注解 | 所属生态 / 库 | 通俗作用与原理 | 同类可替换方式 |
| :--- | :--- | :--- | :--- |
| **`@RabbitListener`** | Spring AMQP (`spring-rabbit`) | 将普通方法注册为 RabbitMQ 消费者监听器。在 Spring Boot 4 开启虚拟线程后，监听容器可无缝运行在虚拟线程上，自动反序列化 JSON 消息体。 | 若同一个队列会收到多种不同 Java 类型的消息，可在类上贴 `@RabbitListener`，在多个方法上分别贴 **`@RabbitHandler`** 按参数类型分发。 |
| **`@QueueBinding` / `@Queue` / `@Exchange` / `@Argument`** | Spring AMQP (`spring-rabbit`) | **注解声明式拓扑绑定**：服务启动时自动在 RabbitMQ 中创建持久化队列、Topic/Direct 交换机与 Routing Key 绑定，并通过 `x-dead-letter-exchange` 参数声明死信路由，无需手动去管理台点按钮建队列。 | 也可在 `@Configuration` 类中用 `@Bean` 编程式声明 `Queue`、`TopicExchange` 和 `Binding`（更利于复杂拓扑复用）。 |
| **`@ConditionalOnProperty`** | Spring Boot (`spring-boot-autoconfigure`) | **Serverless 友好关键开关**：当部署到缩容至 0 的无服务器环境且未购买常驻 MQ 时，设 `app.mq.enabled=false` 即可优雅关闭消费者 Bean，降级为进程内异步事件。 | 也可配合 `@Profile("!serverless")` 做环境级隔离。 |
| **`@Payload`** & **`@Header`** | Spring Messaging (`spring-messaging`) | 跨 MQ / WebSocket 通用的消息解剖注解：`@Payload` 提取消息正文并自动反序列化；`@Header` 提取 `routingKey`、`deliveryTag`、`x-death`（死信原因头）等元数据。 | 与 HTTP 世界的 `@RequestBody` / `@RequestHeader` 是一对镜像概念。 |

---

### 5.4 Spring AI 2.0 工具调用源码：`svc_order/.../ai/InventoryAiTools.java`

2026 年企业级业务微服务普遍内置 AI 智能客服或 Copilot 助手。借助 Spring AI 2.0，只需给普通 Java 方法贴两个注解，大模型（OpenAI / Gemini / Claude 等）就能自主决定何时查订单状态或实时库存。

```java
package com.example.api.order.ai;

import com.example.api.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * Spring AI 2.0 Tool Calling 工具集：
 * 调用 ChatClient 时通过 .tools(inventoryAiTools) 挂载，大模型即可按需自动触发下列方法
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InventoryAiTools {

    private final OrderService orderService;

    @Tool(
            name = "checkOrderStatus",
            description = "根据订单号查询用户订单当前的最新履约状态与金额，当用户询问订单进度或是否发货时调用",
            returnDirect = false
    )
    public String checkOrderStatus(
            @ToolParam(description = "数字类型的订单主键 ID，例如 10001", required = true)
            Long orderId
    ) {
        log.info("[Spring AI Tool] 大模型主动调用查单工具, orderId={}", orderId);
        var order = orderService.getOrderById(orderId);
        return "订单 %d 当前状态为 %s，金额 %s 元".formatted(order.getId(), order.getStatus(), order.getAmount());
    }

    @Tool(
            description = "查询指定商品 SKU 的实时仓库可用库存数量，结果直接返回给用户",
            returnDirect = true
    )
    public int checkRealtimeStock(
            @ToolParam(description = "商品唯一 SKU 编码，如 SKU-9527")
            String skuCode
    ) {
        log.info("[Spring AI Tool] 大模型主动调用库存查询, skuCode={}", skuCode);
        return 42;
    }
}
```

#### 代码注解逐一详解（Spring AI 2.0 生态）

| 注解 | 所属生态 / 库 | 通俗作用与原理 | 同类可替换方案 / 关键参数 |
| :--- | :--- | :--- | :--- |
| **`@Tool`** | Spring AI 2.0 (`spring-ai-model`) | 把一个普通 Java 方法暴露为大模型可调用的工具（Function Calling / MCP 桥接）。`description` 就是写给大模型看的「使用说明书」（越清晰大模型调得越准）；`returnDirect = true` 表示拿到返回值后直接输出给用户，省去再发回大模型二次润色的 Token 费用与延迟。 | 编程式替代方案为 `FunctionToolCallback.builder(...)`（适合运行时动态生成工具）；Spring AI 早期里程碑版曾通过 `@Bean` + `@Description` 注册 `Function`，2026 年已全面统一为 `@Tool`。 |
| **`@ToolParam`** | Spring AI 2.0 (`spring-ai-model`) | 解释每个工具参数的业务含义、示例格式与是否必填，Spring AI 会在底层自动将其渲染成标准 JSON Schema 喂给大模型，大幅降低大模型传错参数格式的概率。 | 未标注时 Spring AI 会退回使用 Java 参数名和类型推断（依赖 `-parameters` 编译参数），但显式写清 `description` 准确率高得多。 |