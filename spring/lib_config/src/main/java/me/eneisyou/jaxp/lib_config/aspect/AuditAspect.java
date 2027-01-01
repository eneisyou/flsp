package me.eneisyou.jaxp.lib_config.aspect;

// 导入 Lombok 日志注解，编译期自动生成 SLF4J Logger 字段 log
import lombok.extern.slf4j.Slf4j;
// 导入纯 Java 公共契约库中的自定义审计注解：spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/annotation/AuditLog.java
import me.eneisyou.jaxp.lib_common.annotation.AuditLog;
// 导入 AspectJ 环绕通知连接点与切面注解（来自 spring/lib_config/pom.xml 中声明为 optional=true 的 spring-boot-starter-aspectj）
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;

/**
 * 【文件定位】统一操作审计日志切面（spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aspect/AuditAspect.java）
 *
 * - 所属层级：后端基础设施公共库 -&gt; Spring AOP 横切逻辑执行层。
 * - 【作用与原理】
 *   与纯 Java 契约库里的 {@link AuditLog} 注解配合使用：当业务 Service 方法上标注了 {@code @AuditLog(module = "...", action = "...")} 时，
 *   Spring 容器在启动阶段会为该 Service Bean 创建动态代理；每次外部调用被标注方法时，代理先进入本类的 [#logExecution]，
 *   自动记录开始纳秒时刻、放行原方法执行、计算毫秒耗时并按 {@code key=value} 结构化格式输出审计日志，业务方法本身零样板代码。
 * - 【多对多关联文件】
 *   - 注解定义来源：spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/annotation/AuditLog.java
 *   - 实例创建与条件注册方：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/AuditAopAutoConfiguration.java 中的 auditAspect()
 *     （本类刻意不贴 {@code @Component}，以便通过 {@code me.eneisyou.jaxp.config.audit.enabled=false} 关闭或允许宿主应用用自定义 Bean 覆盖）
 *   - 被本切面拦截的全部业务模块：svc_resume_{mybatis,jpa}、svc_visitor_{mybatis,jpa}、svc_twin_{vt,r4j} 中所有贴有 {@code @AuditLog} 的方法
 */
// 【注解】@Slf4j（来自 Lombok）：
//   - 效果：编译期自动生成 `private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AuditAspect.class);`。
//   - 等效写法：完全等效于手动声明静态 Logger 字段；使用 SLF4J 接口而不是绑定 Logback 实现类，便于日志框架统一管理级别和输出格式。
//   - 禁止用 System.out.println 替代：标准输出带全局同步锁会拖慢高并发请求，且无法按日志级别（INFO/WARN）过滤采集。
@Slf4j
// 【注解】@Aspect（来自 AspectJ org.aspectj.lang.annotation.Aspect）：
//   - 效果：标识本类是一个切面类，Spring AOP 自动代理创建器（AnnotationAwareAspectJAutoProxyCreator）扫描到本 Bean 后，
//     会解析内部带 @Around / @Before / @After 的通知方法，并为匹配的业务 Bean 生成代理对象。
//   - 注意：仅贴 @Aspect 不会自动把类注册为 Spring Bean，必须配合 @Bean（如 AuditAopAutoConfiguration）或 @Component 才生效。
//   - 等效写法：也可通过实现 Spring 低阶接口 MethodInterceptor + Advisor 编程式实现相同拦截效果，但 @Aspect + @Around 声明式更直观简洁。
// 【规则级别】《框架强制》 Spring Boot 4 需引入 spring-boot-starter-aspectj（取代旧版 spring-boot-starter-aop）。
@Aspect
public class AuditAspect {

    // =========================================================================
    // 【分区】环绕通知：统计 @AuditLog 业务方法耗时并记录成功/失败结构化日志
    // =========================================================================

    /**
     * 【作用与原理】在目标业务方法执行前后自动包裹计时与日志逻辑：
     * 成功执行输出 {@code INFO} 日志，抛出异常输出 {@code WARN} 日志并<b>原样重抛异常</b>（严禁吞掉异常，否则外层 {@code @Transactional} 事务回滚和
     * {@code GlobalExceptionHandler} 错误响应都会失效）。
     * 【避坑提醒】Spring AOP 基于外部代理对象生效；若同一个 Service 类内部直接用 {@code this.otherMethod()} 自调用，
     * 调用未经过代理对象，本切面不会被触发。
     */
    // 【注解】@Around("@annotation(auditLog)")（来自 AspectJ）：
    //   - 效果：环绕通知，能同时控制目标方法执行前、执行中（是否放行与捕获异常）、执行后三个时机，是统计耗时的标准通知类型；
    //   - 绑定原理：切点表达式中的 `auditLog` 与下方方法参数 `AuditLog auditLog` 同名，Spring AOP 会把目标方法上的 @AuditLog 注解实例直接注入该参数，
    //     无需在方法体里手动通过反射取 Method 再 getAnnotation(AuditLog.class)。
    //   - 等效写法：若只需在方法前或后各做一次记录，拆成 @Before + @AfterReturning/@AfterThrowing 无法像 @Around 这样在局部变量里直接保存 startNs 算耗时，
    //     因此耗时审计必须使用 @Around。
    // 【规则级别】《框架强制》 @Around 方法第一个参数必须是 ProceedingJoinPoint，且必须显式调用 joinPoint.proceed() 才会执行原业务方法。
    @Around("@annotation(auditLog)")
    public Object logExecution(ProceedingJoinPoint joinPoint, AuditLog auditLog) throws Throwable {
        // 作用：记录单调递增纳秒时钟起点。
        // 原因：必须用 System.nanoTime() 而不是 System.currentTimeMillis()，因为操作系统 NTP 对时可能导致墙上时钟回拨从而算出负数耗时。
        long startNs = System.nanoTime();
        // 作用：提取目标方法的简短签名（例如 "ResumeMybatisService.getBundle()"），作为日志检索维度。
        String method = joinPoint.getSignature().toShortString();
        try {
            // 作用：放行调用链，真正执行被拦截的目标业务方法并接住其返回值；若漏写 proceed()，原业务逻辑不会被执行。
            Object result = joinPoint.proceed();
            // 作用：将纳秒时间差换算为毫秒（1 毫秒 = 1,000,000 纳秒）。
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
            // 作用：输出 key=value 结构化 INFO 日志，供 Cloud Logging / 阿里云 SLS 按 module、action、elapsed、status 字段直接检索。
            log.info("[AuditLog] module={} action={} method={} elapsed={}ms status=OK",
                    auditLog.module(), auditLog.action(), method, elapsedMs);
            // 原样返回业务方法结果给上游调用方
            return result;
        } catch (Throwable ex) {
            // 作用：在业务方法抛出异常（含 BusinessException 或系统异常）时同样计算已消耗毫秒数。
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
            // 作用：以 WARN 级别记录失败审计日志和异常简述（详细堆栈由 GlobalExceptionHandler 或业务层按需记录）。
            log.warn("[AuditLog] module={} action={} method={} elapsed={}ms status=FAILED error={}",
                    auditLog.module(), auditLog.action(), method, elapsedMs, ex.getMessage());
            // 作用：原样重新抛出原异常，确保外层 @Transactional 自动回滚以及 GlobalExceptionHandler 正常转成对应 HTTP 错误码。
            throw ex;
        }
    }
}
