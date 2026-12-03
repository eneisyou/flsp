package me.eneisyou.sp_lib_config.aspect;

import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.annotation.AuditLog;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;

/**
 * 【L1 文件定位】统一操作审计 AOP 切面（Spring Boot 4 AspectJ 动态代理实战）
 * <p>
 * - 职责：无侵入拦截所有微服务中标注了 {@link AuditLog} 的方法，在方法执行前后自动计时并输出统一格式的结构化日志。
 * - 上下游引用：
 *   <ul>
 *     <li>契约注解：{@code ja_lib_common/.../AuditLog}；</li>
 *     <li>自动装配：{@link me.eneisyou.sp_lib_config.autoconfigure.AuditAopAutoConfiguration} 按条件注册为 Bean；</li>
 *     <li>拦截目标：{@code ResumeService}、{@code VisitorService}、{@code TwinChatService} 等核心业务方法。</li>
 *   </ul>
 * - 为什么类上没有加 {@code @Component}？
 *   【原理/Starter 最佳实践】公共自动配置库中的组件不应靠 {@code @ComponentScan} 扫描注册，
 *   而应交由 {@code @AutoConfiguration} 中的 {@code @Bean} + {@code @ConditionalOnMissingBean} 精准装配，
 *   这样下游微服务既能用配置开关一键关闭（{@code audit.enabled=false}），也能自行定义同名 Bean 覆盖默认行为！
 *   【性质】[Spring Boot 自动配置规范]
 */
// 【注解】@Slf4j：Lombok 日志门面注入注解，编译期自动生成 `private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);`。
// 【原理】业务代码只调用 SLF4J 统一日志接口，不直接写死具体日志框架（底层默认对接 Logback 实现），方便统一按级别过滤并异步写入文件。
// 【性质】[生产规范] 严禁在服务端代码中使用 System.out.println（全局同步锁阻塞且无法分级采集）。
@Slf4j
// 【注解】@Aspect：AspectJ 切面声明注解，标识本类包含横切关注点的切点（Pointcut）与通知（Advice）。
// 【原理】Spring Boot 自动配置的 AnnotationAwareAspectJAutoProxyCreator 在容器初始化后扫描所有 @Aspect Bean，
//         为匹配切点的目标 Bean 自动生成 CGLIB / JDK 动态代理对象。
// 【性质】[Spring AOP 强制] 依赖 `spring-boot-starter-aspectj`（Spring Boot 4 中已由旧 `-aop` 更名为 `-aspectj`）。
// 【联动】由 AuditAopAutoConfiguration 在类路径存在 Aspect.class 且审计开关开启时条件装配为 Bean。
@Aspect
public class AuditAspect {

    // =========================================================================
    // 【L2 环绕通知：统一采集 @AuditLog 方法耗时与执行状态】
    // =========================================================================

    /**
     * 【作用】环绕通知（Around Advice）：在目标方法执行前记录起点、放行执行、执行后或抛异常时计算耗时并落盘日志。
     * 【原理/直接接收注解对象的技巧】
     *   表达式 {@code @annotation(auditLog)} 中的 {@code auditLog} 精确匹配形参名 {@code AuditLog auditLog}，
     *   Spring AOP 会自动把目标方法上标注的 {@code @AuditLog} 实例注入进来，避免手写繁琐的反射 {@code Method.getAnnotation(...)}！
     * 【注意事项/高频踩坑】
     *   Spring AOP 基于代理实现，同一个类内部 {@code this.otherMethod()} 自调用不会经过代理，因此不会触发本切面。
     * 【性质】[AspectJ 语法规范] 环绕通知必须接收 {@link ProceedingJoinPoint} 并返回 {@code joinPoint.proceed()} 的结果。
     */
    // 【注解】@Around：AspectJ 环绕通知注解，用来在匹配 `@annotation(auditLog)` 的业务方法执行前后自动包一层统一计时和打日志的逻辑。
    // 【原理】只要方法参数名 `auditLog` 和切点表达式里的名字保持一致，Spring AOP 就会直接把业务方法上贴着的 `@AuditLog` 注解实例传进这个参数里，省去手写反射去查注解的麻烦。
    // 【性质】[Spring AOP 最佳实践] 唯一能在同一处统一控制“前置计时 -> 放行执行 -> 正常返回日志 / 异常告警并原样重抛”的通知类型。
    @Around("@annotation(auditLog)")
    public Object logExecution(ProceedingJoinPoint joinPoint, AuditLog auditLog) throws Throwable {
        // 【原理】计时必须用单调递增的 System.nanoTime()，绝不用 System.currentTimeMillis()（后者受 NTP 时钟回拨影响会出现负耗时）
        long startNs = System.nanoTime();
        // 【作用】获取简洁签名如 "ResumeService.getBundle()"，便于日志系统按方法聚合统计
        String method = joinPoint.getSignature().toShortString();
        try {
            // 【核心】显式推进代理链，真正执行目标业务方法（若不调用 proceed()，业务方法会被彻底短路！）
            Object result = joinPoint.proceed();
            // 纳秒转毫秒（1ms = 1_000_000ns）
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
            // 【规范】使用 key=value 结构化日志格式，天然兼容阿里云 SLS / GCP Cloud Logging / Loki 日志索引
            log.info("[AuditLog] module={} action={} method={} elapsed={}ms status=OK",
                    auditLog.module(), auditLog.action(), method, elapsedMs);
            return result;
        } catch (Throwable ex) {
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
            log.warn("[AuditLog] module={} action={} method={} elapsed={}ms status=FAILED error={}",
                    auditLog.module(), auditLog.action(), method, elapsedMs, ex.getMessage());
            // 【性质】[框架强制] 审计切面只负责观测，绝不能吞掉异常！必须原样重新抛出，
            // 否则上层的 @Transactional 回滚与 GlobalExceptionHandler 全部会失效！
            throw ex;
        }
    }
}
