package me.eneisyou.jaxp.lib_common.annotation;

// 导入 @Documented 元注解：控制生成的 Javadoc 文档是否展示该注解
import java.lang.annotation.Documented;
// 导入 ElementType 枚举：限定自定义注解可以贴在哪些语法位置（方法、类、字段等）
import java.lang.annotation.ElementType;
// 导入 @Retention 元注解：控制自定义注解保留到源码期、字节码期还是运行期
import java.lang.annotation.Retention;
// 导入 RetentionPolicy 枚举：提供 SOURCE / CLASS / RUNTIME 三种保留期限
import java.lang.annotation.RetentionPolicy;
// 导入 @Target 元注解：配合 ElementType 约束注解合法使用位置
import java.lang.annotation.Target;

/**
 * 【文件定位】自定义业务操作审计注解（spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/annotation/AuditLog.java）
 *
 * - 所属层级：后端纯 Java 公共契约库 -&gt; 横切关注点标记注解（零 Spring 依赖）。
 * - 【作用与原理】
 *   把本注解贴在核心业务方法上方后，无需在业务方法内手写重复的“记录开始时间 -&gt; 执行业务 -&gt; 打印耗时与结果”日志代码，
 *   Spring AOP 会在运行期于方法外部自动织入统一的耗时统计与成功/失败审计日志。
 *   将“注解声明”放在纯 Java 库 {@code lib_common}，将“切面实现”放在 {@code lib_config}，使业务方法只依赖轻量标记，
 *   与具体日志框架和切面实现解耦。
 * - 【多对多关联文件】
 *   - 标注使用方（多个业务域 Service）：
 *     - spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java
 *     - spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java
 *     - spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java
 *     - spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java
 *     - spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinChatService.java
 *     - spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinChatService.java
 *   - 运行期拦截执行方：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aspect/AuditAspect.java 中的 logExecution()
 *   - 自动装配注册方：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/AuditAopAutoConfiguration.java
 */
// 【注解】@Target(ElementType.METHOD)（JDK 标准元注解）：
//   - 效果：限定 @AuditLog 只能标注在方法上；如果误贴在类、字段或参数上，javac 直接报编译错误。
//   - 等效写法：不写 @Target 时默认允许贴在几乎所有声明位置，显式写 @Target({ElementType.METHOD}) 与单值写法完全等效。
//   - 为什么限定为 METHOD：审计记录的是单次具体业务动作的耗时与结果，如果允许贴在类上会连带拦截私有/简单辅助方法并增加无关日志。
// 【规则级别】《工程规范》
@Target(ElementType.METHOD)
// 【注解】@Retention(RetentionPolicy.RUNTIME)（JDK 标准元注解）：
//   - 效果：把 @AuditLog 及其 module/action 属性值一直保留到 JVM 运行期，使 Spring AOP 可以通过反射读取注解内容。
//   - 对比与无等效替代：Java 有三种保留期：SOURCE（编译后丢弃，如 @Override）、CLASS（默认值，写入字节码但运行期反射读不到）、RUNTIME（运行期可读）；
//     这里不能省略也不能换用另外两种，否则代码虽然能编译通过，但运行期 AuditAspect 完全拦截不到任何方法。
// 【规则级别】《框架强制》
@Retention(RetentionPolicy.RUNTIME)
// 【注解】@Documented（JDK 标准元注解）：
//   - 效果：告诉 javadoc 工具，凡是被 @AuditLog 标注的公开方法，在生成的 HTML 文档签名上方一并显示该注解信息。
//   - 无等效标准注解；属于公共库 API 文档可读性最佳实践。
// 【规则级别】《工程规范》
@Documented
// 语法说明：public @interface 定义一个注解类型，编译后本质上是一个隐式继承 java.lang.annotation.Annotation 的特殊接口。
public @interface AuditLog {

    // =========================================================================
    // 【分区】审计注解的必填属性定义（无 default 默认值，强制调用处显式填写）
    // =========================================================================

    /**
     * 【作用与原理】声明当前业务方法所属的业务模块标识（例如 {@code "resume-mybatis"}、{@code "visitor-jpa"}、{@code "twin-vt"}）。
     * 不提供 {@code default} 值，确保每次标注时必须明确写出模块名，便于线上日志按模块过滤检索。
     * 【读取位置】spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aspect/AuditAspect.java 中的 logExecution()（auditLog.module()）。
     */
    String module();

    /**
     * 【作用与原理】用简明中文短语说明本次业务动作内容（例如 {@code "加载完整简历聚合数据"}、{@code "提交访客留言"}）。
     * 【读取位置】spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aspect/AuditAspect.java 中的 logExecution()（auditLog.action()）。
     */
    String action();
}
