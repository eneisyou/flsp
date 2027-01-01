package me.eneisyou.jaxp.lib_common.model;

// 导入 Jakarta Bean Validation 数值范围校验注解（由 spring/lib_common/pom.xml 引入的 jakarta.validation-api）
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
// 导入 Lombok 编译期代码生成注解（由根 pom.xml 统一以 provided + optional=true 引入）
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 【文件定位】通用分页与关键词查询入参对象（spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/PageQuery.java）
 *
 * - 所属层级：后端纯 Java 公共契约库 -&gt; 通用查询入参模型层（零 Spring 依赖）。
 * - 【作用与原理】
 *   用于统一接收分页查询接口的 3 个高频查询参数（页码 {@code page}、每页条数 {@code size}、搜索关键词 {@code keyword}），
 *   并在入口参数上通过 Jakarta Validation 注解直接拦截非法页码与恶意超大分页请求。
 * - 【多对多关联文件】
 *   - 校验执行引擎：各业务域模块引入的 {@code spring-boot-starter-validation}（Hibernate Validator）在 Controller 入口遇到 {@code @Valid} 时执行本类注解规则；
 *   - 校验失败拦截方：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java（将校验异常转为 HTTP 400 JSON）；
 *   - 默认值回归测试：spring/lib_common/vmodel/d_put/java/me/eneisyou/jaxp/lib_common/ApiResponseTest.java 中的 shouldProvideDefaultPageQueryValues()。
 * - 【对比学习】为什么本类使用传统 {@code class} + Lombok，而不是像 {@link ApiResponse} 那样写成 Java 25 {@code record}？
 *   在 Spring MVC 绑定 URL 查询参数（如 {@code ?page=2&size=20}）或 Thymeleaf 表单回显时，可变对象可先由无参构造器创建带默认值的实例，
 *   再由框架按实际传入参数逐个调用 setter 覆盖；保留本类可与不可变 {@code record}（{@link ApiResponse}）形成直观的场景对照。
 */
// 【注解】@Data（来自 Lombok）：
//   - 效果：编译期自动生成全部字段的 getter、setter、toString()、equals()/hashCode() 以及必要参数构造器。
//   - 等效写法：完全等效于同时贴 @Getter + @Setter + @ToString + @EqualsAndHashCode + @RequiredArgsConstructor。
//   - 为什么本项目只在本类这类无数据库关联的纯入参对象上贴 @Data，而严禁贴在 JPA @Entity 上：
//     JPA 实体存在代理懒加载与双向关联，@Data 生成的 equals/hashCode/toString 容易触发 N+1 查库或递归栈溢出。
@Data
// 【注解】@Builder（来自 Lombok）：
//   - 效果：编译期生成静态内部类 PageQueryBuilder 及 PageQuery.builder() 方法，支持链式按需赋值（如 PageQuery.builder().page(2).build()）。
//   - 等效写法：等效于手写传统建造者模式（Builder Pattern）内部类，适合多可选参数的对象构造与测试准备。
@Builder
// 【注解】@NoArgsConstructor（来自 Lombok）：
//   - 效果：编译期生成无参构造器 public PageQuery()，供 Spring MVC / Jackson / Thymeleaf 反射实例化默认对象。
//   - 为什么必填：贴了 @Builder 后 Lombok 会自动生成全参构造器，导致 javac 不再自动赠送默认无参构造器，必须显式补上。
// 【规则级别】《框架强制》
@NoArgsConstructor
// 【注解】@AllArgsConstructor（来自 Lombok）：
//   - 效果：编译期生成全参构造器 public PageQuery(int page, int size, String keyword)。
//   - 为什么必填：一旦手动加了 @NoArgsConstructor，@Builder 内部生成的 build() 方法依赖全参构造器，必须成对补齐。
// 【规则级别】《框架强制》
@AllArgsConstructor
public class PageQuery {

    // =========================================================================
    // 【分区】分页边界与可选搜索关键词字段
    // =========================================================================

    // 【注解】@Builder.Default（来自 Lombok）：
    //   - 效果：让 PageQuery.builder().build() 在未调用 .page(...) 时保留下方初始值 1；
    //   - 不写的后果：Lombok Builder 会忽略字段上的 `= 1`，把基本类型 int page 初始化为 0，随后立刻触发 @Min(1) 校验失败。
    //   - 回归验证位置：spring/lib_common/vmodel/d_put/java/me/eneisyou/jaxp/lib_common/ApiResponseTest.java
    @Builder.Default
    // 【注解】@Min(value = 1)（Jakarta Bean Validation 校验注解）：
    //   - 效果：被 @Valid 触发校验时，要求 page >= 1，否则抛出校验失败异常并带回 message 文案。
    //   - 等效写法：对基本类型 int 而言，与 Hibernate 专有 @Range(min = 1) 下界效果等效，但 @Min 属于标准 Jakarta 规范、零厂商锁定。
    // 【规则级别】《工程规范》 对外接口页码从 1 开始计数，传给 Spring Data PageRequest 时再做减 1 转换。
    @Min(value = 1, message = "页码不能小于 1")
    private int page = 1;

    // 【注解】@Builder.Default（来自 Lombok）：确保 PageQuery.builder().build() 未显式设 size 时保留默认每页 20 条，避免退化为 0。
    @Builder.Default
    // 【注解】@Min(value = 1)（Jakarta Bean Validation）：限制每页查询条数至少为 1，防止传入 0 或负数导致分页 SQL 异常。
    @Min(value = 1, message = "每页条数不能小于 1")
    // 【注解】@Max(value = 100)（Jakarta Bean Validation）：限制单次分页最多返回 100 条。
    //   - 目的与风险防范：防止外部构造 `?size=9999999` 一次性把整表数据读入 JVM 内存引发内存溢出（OOM）。
    //   - 等效写法：@Min(1) + @Max(100) 组合完全等效于 @DecimalMin("1") + @DecimalMax("100") 或 Hibernate 专有 @Range(min = 1, max = 100)，
    //     优先选用标准整数注解 @Min/@Max 语义最直白。
    // 【规则级别】《工程规范》
    @Max(value = 100, message = "每页条数不能超过 100")
    private int size = 20;

    /**
     * 【作用与原理】可选模糊搜索关键词；当调用方不传时为 {@code null}，表示不做关键词过滤。
     */
    private String keyword;
}
