package me.eneisyou.sp_lib_config.aspect;

import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.annotation.AuditLog;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;

/**
 * 【文件定位】统一操作审计日志切面（sp_lib_config/.../aspect/AuditAspect.java）
 * <p>
 * - 所属层级：后端基础设施公共库 -> Spring AOP 横切逻辑层。
 * - 【作用与原理】
 *   本类配合纯 Java 公共库里的 {@link AuditLog} 注解一起工作：只要某个微服务的业务方法上方贴了
 *   {@code @AuditLog(module = "...", action = "...")}，Spring 容器在启动时就会为该业务类生成动态代理；
 *   每次外部调用那个方法时，请求都会先经过这里的 {@link #logExecution}，自动完成“开始计时 → 执行原业务方法 →
 *   计算毫秒耗时并输出结构化日志”的全过程，业务方法本身完全不用掺杂计时和日志代码。
 * - 【依赖来源】
 *   本类上面刻意**没有**写 {@code @Component}。它的类型定义在本文件，而它的唯一容器实例是在
 *   {@link me.eneisyou.sp_lib_config.autoconfigure.AuditAopAutoConfiguration#auditAspect()} 方法里通过 {@code @Bean} 创建并注册进 Spring 容器的。
 *   这样做的好处是：下游微服务既可以在 {@code application.yaml} 里配置 {@code me.eneisyou.sp-lib-config.audit.enabled=false} 一键关闭它，
 *   也可以自己注册一个自定义 {@code AuditAspect} Bean 来替换默认实现。
 * - 【调用链路】
 *   <ul>
 *     <li>自动注册方：{@code AutoConfiguration.imports} → {@code AuditAopAutoConfiguration#auditAspect()}；</li>
 *     <li>被拦截的业务方法：简历、访客、AI 分身、管理后台中所有贴有 {@code @AuditLog} 的 Service 方法。</li>
 *   </ul>
 */
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成 `private static final org.slf4j.Logger log = LoggerFactory.getLogger(AuditAspect.class);`。
// 【作用与原理】业务代码只面向 SLF4J 日志接口编程，底层由 Spring Boot 默认接管给 Logback 实现，方便统一按级别过滤、轮转文件和采集到云端日志平台。
// 【避坑提醒】服务端代码严禁使用 `System.out.println`，因为它带全局同步锁会拖慢高并发吞吐，而且无法分级别管理。
@Slf4j
// 【注解】@Aspect（来自 AspectJ）：告诉 Spring AOP 代理生成器，当前类是一个切面，里面包含切点规则和拦截逻辑。
// 【规则级别】[框架强制] 使用本注解需要依赖 `spring-boot-starter-aspectj`（注意：Spring Boot 4 中官方已把旧名字 `spring-boot-starter-aop` 改名为 `spring-boot-starter-aspectj`）。
@Aspect
public class AuditAspect {

    // =========================================================================
    // 【分区】环绕通知方法：统一计时并记录 @AuditLog 方法的执行结果
    // =========================================================================

    /**
     * 【作用与原理】环绕拦截所有贴了 {@link AuditLog} 注解的方法，在真正执行业务代码前后记录耗时，
     * 成功时打印 {@code INFO} 日志，失败时打印 {@code WARN} 日志并把原异常继续向上抛出。
     * 【数据流向】调用方请求 → Spring 动态代理拦截 → 本方法记录纳秒起点 → {@code joinPoint.proceed()} 执行真实业务方法 →
     * 拿到返回值或捕获异常 → 打印 {@code key=value} 格式的结构化日志 → 返回业务结果或原样重抛异常。
     * 【避坑提醒】
     * 1. Spring AOP 是通过外层代理对象拦截的，如果同一个 Service 类内部直接写 {@code this.otherMethod()} 调用自己的另一个方法，
     *    调用没有经过代理对象，因此不会触发这里的审计日志；
     * 2. {@code catch} 块里绝对不能吞掉异常！必须执行 {@code throw ex;} 原样重抛，否则外层的 {@code @Transactional} 数据库事务回滚
     *    以及 {@code GlobalExceptionHandler} 统一错误响应都会彻底失效。
     */
    // 【注解】@Around("@annotation(auditLog)")（来自 AspectJ）：环绕通知注解，拦截所有方法上贴了 `@AuditLog` 的调用。
    // 【作用与原理】表达式括号里的名字 `auditLog` 和下面方法参数 `AuditLog auditLog` 的参数名完全一致，
    //   Spring AOP 会自动把目标方法上贴的那个 `@AuditLog` 注解实例直接传进参数里，省去手动写反射去读注解的麻烦。
    // 【规则级别】[框架强制] 环绕通知必须接收 `ProceedingJoinPoint` 参数，并在内部调用 `joinPoint.proceed()` 放行原方法。
    @Around("@annotation(auditLog)")
    public Object logExecution(ProceedingJoinPoint joinPoint, AuditLog auditLog) throws Throwable {
        // 必须使用单调递增的 System.nanoTime() 计算耗时；不能用 System.currentTimeMillis()，因为系统对时（NTP）可能造成时间回拨算出负数
        long startNs = System.nanoTime();
        // 提取简短的方法签名（例如 "ResumeService.getBundle()"），方便后期在日志系统里按方法名检索统计
        String method = joinPoint.getSignature().toShortString();
        try {
            // 放行并真正执行被拦截的目标业务方法；如果忘记调用 proceed()，原业务方法根本不会被执行
            Object result = joinPoint.proceed();
            // 把纳秒差值换算为毫秒（1 毫秒 = 1,000,000 纳秒）
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
            // 采用 key=value 结构化格式输出，方便云端日志平台（如 Loki、Cloud Logging、SLS）直接按字段索引查询
            log.info("[AuditLog] module={} action={} method={} elapsed={}ms status=OK",
                    auditLog.module(), auditLog.action(), method, elapsedMs);
            return result;
        } catch (Throwable ex) {
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
            log.warn("[AuditLog] module={} action={} method={} elapsed={}ms status=FAILED error={}",
                    auditLog.module(), auditLog.action(), method, elapsedMs, ex.getMessage());
            // 原样把异常继续向外抛出，保证事务回滚和全局异常处理链正常工作
            throw ex;
        }
    }
}
