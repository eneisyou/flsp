package me.eneisyou.ja_lib_common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 【L1 文件定位】自定义操作审计元注解（纯 Java 声明，零 Spring 依赖）
 * <p>
 * - 职责：以声明式标签标注需要记录操作耗时与成功/失败状态的业务方法，解耦业务代码与日志埋点。
 * - 上下游引用：
 *   <ul>
 *     <li>标注方：{@code ResumeService}、{@code VisitorService}、{@code TwinChatService} 等核心业务方法；</li>
 *     <li>消费方：{@code sp_lib_config} 模块中的 {@code AuditAspect}（通过 AspectJ {@code @Around("@annotation(auditLog)")} 拦截）；</li>
 *     <li>自动装配链：{@code AuditLog} -> {@code AuditAspect} -> {@code AuditAopAutoConfiguration} -> {@code AutoConfiguration.imports}。</li>
 *   </ul>
 * - 设计思想：[生产规范] 注解定义放在纯 Java 契约库（ja_lib_common），切面实现放在 Spring 配置库（sp_lib_config），
 *   做到「契约与框架实现分离」。
 */
// 【注解】@Target：元注解，限定 @AuditLog 只能标注在方法（ElementType.METHOD）上，禁止贴在类、字段或构造器上。
// 【原理/原因】审计日志需要精准拦截单次业务方法执行与耗时；若允许贴在类上会扩大代理拦截面并产生无意义的日志噪音。
// 【性质】[Java 元注解规范] 未写 @Target 时默认允许贴在几乎所有声明位置，生产自定义注解必须显式收敛作用域。
@Target(ElementType.METHOD)
// 【注解】@Retention：元注解，指定 @AuditLog 的生命周期一直保留到 JVM 运行期（RetentionPolicy.RUNTIME）。
// 【原理/原因】Java 注解有三种保留策略：SOURCE（仅源码期，如 Lombok/@Override）、CLASS（写入 .class 字节码但不加载进运行期）、
//             RUNTIME（运行期可通过反射 Method.getAnnotation 读取）。若误写为 CLASS，AuditAspect 将完全拦截不到！
// 【性质】[框架强制] 凡是供 Spring AOP / Jackson / Bean Validation 运行期反射读取的注解必须声明为 RUNTIME。
// 【联动】支撑 sp_lib_config/.../AuditAspect 在运行期通过 @Around("@annotation(auditLog)") 反射提取 module 与 action。
@Retention(RetentionPolicy.RUNTIME)
// 【注解】@Documented：元注解，指示 javadoc 工具生成 API 文档时，把标注在业务方法上的 @AuditLog 注解一并展示出来。
// 【性质】[Java 社区规范] 公开公共库注解的标配元注解，增强团队文档可观测性。
@Documented
public @interface AuditLog {

    // =========================================================================
    // 【L2 审计注解属性定义（契约元数据）】
    // =========================================================================

    /**
     * 【作用】业务领域模块名（如 {@code "resume"}、{@code "visitor"}、{@code "twin"}）。
     * 【原理】不提供 {@code default} 值，强制调用方在写 {@code @AuditLog} 时显式声明归属模块，避免日志聚合后无法按域检索。
     * 【性质】[本项目规范] 必填注解属性。
     */
    String module();

    /**
     * 【作用】人类可读的业务动作描述（如 {@code "新增项目作品"}、{@code "提交访客留言"}）。
     * 【联动】由 {@code sp_lib_config/.../AuditAspect#logExecution} 读取并输出到结构化审计日志字段 {@code action=...}。
     */
    String action();
}
