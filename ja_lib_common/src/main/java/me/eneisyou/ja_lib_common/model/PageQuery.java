package me.eneisyou.ja_lib_common.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 【L1 文件定位】通用分页与关键词查询入参模型（Lombok + Jakarta Bean Validation 教学对照）
 * <p>
 * - 职责：统一封装分页列表查询的 {@code page}、{@code size}、{@code keyword} 三个高频参数，并在入口自动阻断恶意超大分页请求。
 * - 为什么这里用传统 {@code class} + Lombok，而不是 {@code record}？
 *   【教学对照】Spring MVC 把 URL 查询参数（如 {@code ?page=1&size=20}）或 Thymeleaf 网页表单提交的数据自动填进 Java 对象时，
 *   经常需要先用无参构造器建出空对象，再逐个调用 Setter 填入值并保留默认值；用本类与 {@link ApiResponse}（Record）并排对照，
 *   可直观理解何时选 Java Record（不可变 JSON 数据契约）、何时选 Lombok Bean（需要按字段逐项填值的表单或查询参数对象）。
 * - 上下游引用：
 *   * 校验规则由 {@code jakarta.validation-api} 声明，运行时由微服务中的 {@code spring-boot-starter-validation}（Hibernate Validator）执行；
 *   * 校验不通过会抛出 {@code MethodArgumentNotValidException}，由 {@code sp_lib_config/.../GlobalExceptionHandler} 拦截返回 400。
 */
// 【注解】@Data：Lombok 组合注解（等价于 @Getter + @Setter + @ToString + @EqualsAndHashCode + @RequiredArgsConstructor）。
// 【原理】编译期由 Lombok AST 处理器一次性生成全部 JavaBean 样板方法，保持查询 DTO 源码极度简洁。
// 【性质】[Lombok 规范] 仅适用于无关联关系的查询/表单 DTO，严禁直接贴在 JPA @Entity 上（会因懒加载或双向关联引发栈溢出）。
@Data
// 【注解】@Builder：Lombok 建造者模式代码生成注解，支持 `PageQuery.builder().page(2).keyword("java").build()` 链式构造。
// 【原理】编译期生成静态内部类 `PageQueryBuilder`，大幅提升多可选参数构造与单元测试可读性。
// 【性质】[设计模式最佳实践]
@Builder
// 【注解】@NoArgsConstructor：让 Lombok 在编译期自动生成一个无参构造器，这样 Spring MVC 解析网址查询参数或者 Jackson/Thymeleaf 创建对象时，就能先通过反射新建出一个空实例再逐个填入字段。
// 【原理】一旦同时使用 @Builder，Lombok 会生成全参构造器并取消编译器默认的隐式无参构造器，因此必须显式补齐。
// 【性质】[框架规范] 搭配 @Builder 使用时的标配注解。
@NoArgsConstructor
// 【注解】@AllArgsConstructor：Lombok 全参构造器生成注解，为 @Builder 内部 `build()` 方法以及手工全参构造提供支撑。
// 【原理】当类上显式声明了 @NoArgsConstructor 后，@Builder 需要显式存在全参构造器才能完成实例化。
// 【性质】[Lombok 强制配对] 与 @Builder + @NoArgsConstructor 三件套协同使用。
@AllArgsConstructor
public class PageQuery {

    // =========================================================================
    // 【L2 分页边界与搜索条件字段（含安全阈值防 OOM 校验）】
    // =========================================================================

    // 【注解】@Builder.Default：Lombok 建造者默认值保留注解，强制在未调用 `.page(...)` 时沿用字段初始值 `1`。
    // 【原理/高频踩坑】若不加 @Builder.Default，`PageQuery.builder().build()` 会将未赋值的 int 置为 0，直接触发下方 @Min(1) 校验失败！
    // 【性质】[Lombok 强制避坑] 已由 ApiResponseTest#shouldProvideDefaultPageQueryValues 专项回归验证。
    @Builder.Default
    // 【注解】@Min：Jakarta Bean Validation 数值下限约束注解，要求页码 `page >= 1`。
    // 【原理】运行时由微服务的 Hibernate Validator 在 Controller 入口 @Valid 阶段拦截，违背时抛 MethodArgumentNotValidException。
    // 【性质】[接口校验规范] 对外采用 1-based 页码语义，传入 Spring Data PageRequest 时再减 1。
    @Min(value = 1, message = "页码不能小于 1")
    private int page = 1;

    // 【注解】@Builder.Default：告诉 Lombok 的建造者代码保留字段上写好的默认初始值 20，这样调用方执行 PageQuery.builder().build() 且没传 size 时，不会退化成 int 零值 0 导致触发下面的校验报错。
    @Builder.Default
    // 【注解】@Min：这是 Jakarta Bean Validation 的数字下限校验注解，当接口收到请求参数时，框架会自动检查每页条数不能小于 1，防止客户端传入 0 或负数导致下游分页 SQL 计算报错。
    @Min(value = 1, message = "每页条数不能小于 1")
    // 【注解】@Max：Jakarta Bean Validation 数值上限约束注解，强制封顶每页最多查询 100 条记录。
    // 【原理/安全防护】阻断恶意客户端传入 `?size=9999999` 一次性拉爆数据库缓冲池与 JVM 堆内存（经典分页 OOM 攻击面）。
    // 【性质】[生产安全规范] 与 GlobalExceptionHandler 联动统一返回 HTTP 400。
    @Max(value = 100, message = "每页条数不能超过 100")
    private int size = 20;

    /**
     * 【作用】可选的模糊搜索关键词（未传时为 null，表示不做关键词过滤）。
     */
    private String keyword;
}
