package me.eneisyou.ja_lib_common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 【文件定位】自定义操作审计注解声明（ja_lib_common/.../annotation/AuditLog.java）
 * <p>
 * - 所属层级：后端纯 Java 公共库（不含任何 Spring 依赖）。
 * - 【作用与原理】
 *   这个注解用来贴在需要记录操作日志和执行耗时的业务方法上方。贴上它之后，业务代码里就不需要手动写
 *   "开始计时 → 执行业务 → 打印成功或失败日志" 这套重复模板代码，日志记录工作全部交给 Spring AOP 切面在方法外围自动完成。
 * - 【规则级别】[架构取舍] 把“注解定义”放在纯 Java 库 {@code ja_lib_common}，把真正干活的“Spring 切面实现”
 *   放在 {@code sp_lib_config}，这样业务代码只需要依赖轻量注解，不被具体的日志框架或 Spring 切面实现绑死。
 * - 【调用链路】
 *   <ul>
 *     <li>标注方：各个微服务的业务服务层方法（如 {@code ResumeService}、{@code VisitorService}、{@code TwinChatService}）；</li>
 *     <li>拦截执行方：{@code sp_lib_config/.../aspect/AuditAspect#logExecution} 通过 {@code @Around("@annotation(auditLog)")} 拦截并记录耗时；</li>
 *     <li>自动注册链：{@code sp_lib_config/.../autoconfigure/AuditAopAutoConfiguration} 负责创建 {@code AuditAspect} 实例，
 *         并通过 {@code AutoConfiguration.imports} 自动装配到全部 8 个后端微服务中。</li>
 *   </ul>
 */
// 【注解】@Target(ElementType.METHOD)（Java 标准元注解）：限制 `@AuditLog` 只能贴在方法上，不能贴在类、字段或构造器上。
// 【作用与原理】审计日志记录的是“单次具体业务动作的执行结果与耗时”；如果允许贴在类上，连同简单的辅助方法都会被一并拦截，既浪费性能又制造大量无关日志。
// 【规则级别】[工程规范] 自定义注解必须显式写明 `@Target` 缩小使用范围，避免团队成员贴错位置。
@Target(ElementType.METHOD)
// 【注解】@Retention(RetentionPolicy.RUNTIME)（Java 标准元注解）：指定这个注解的信息必须保留到程序实际运行阶段（JVM 运行期）。
// 【作用与原理】Java 注解有三种保留期限：SOURCE（编译完就丢弃，如 `@Override`）、CLASS（写进字节码但运行期读不到）、
//   RUNTIME（程序运行时可以通过反射读取）。因为 Spring AOP 是在程序运行时检查方法上有没有 `@AuditLog` 并读取 `module` 和 `action` 的，
//   所以这里必须选 `RUNTIME`。
// 【规则级别】[框架强制] 供 Spring AOP、Jackson 或参数校验框架在运行期读取的注解，一律必须声明为 `RetentionPolicy.RUNTIME`。
// 【避坑提醒】如果不小心漏写了 `@Retention`（Java 默认是 `CLASS`），代码能正常编译通过，但运行时 `AuditAspect` 根本拦截不到任何方法，日志会悄无声息地消失！
@Retention(RetentionPolicy.RUNTIME)
// 【注解】@Documented（Java 标准元注解）：告诉 javadoc 文档生成工具，在生成接口文档时把方法上贴的 `@AuditLog` 也一并展示出来。
// 【规则级别】[工程规范] 对外公开的公共库注解建议加上此元注解，方便其他开发者通过文档一眼看出哪些方法带审计记录。
@Documented
public @interface AuditLog {

    // =========================================================================
    // 【分区】审计注解的必填属性
    // =========================================================================

    /**
     * 【作用与原理】标记当前业务方法属于哪个业务模块（例如 {@code "resume"}、{@code "visitor"}、{@code "twin"}、{@code "admin"}）。
     * 这里刻意不设置 {@code default} 默认值，强迫开发者每次贴注解时都明确填好模块名，方便后期按模块检索日志。
     * 【规则级别】[工程规范] 必填属性，不能为空缺。
     */
    String module();

    /**
     * 【作用与原理】用通俗的中文短语描述这次业务动作（例如 {@code "新增项目作品"}、{@code "提交访客留言"}）。
     * 【调用链路】在方法执行前后，{@code sp_lib_config/.../aspect/AuditAspect#logExecution} 会通过反射读取这个值，
     * 并打印到结构化日志的 {@code action=...} 字段里。
     */
    String action();
}
