package me.eneisyou.ja_lib_common.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 【文件定位】通用分页与关键词查询参数对象（ja_lib_common/.../model/PageQuery.java）
 * <p>
 * - 所属层级：后端纯 Java 公共库 -> 通用查询入参模型层。
 * - 【作用与原理】
 *   用来统一接收分页列表接口的 3 个高频查询参数（页码 {@code page}、每页条数 {@code size}、搜索词 {@code keyword}），
 *   并在接口入口处通过校验注解直接拦住非法页码或恶意超大分页请求。
 * - 【对比学习】为什么这个类用传统 {@code class} + Lombok，而不是像 {@link ApiResponse} 那样写成 Java 25 {@code record}？
 *   当 Spring MVC 把网址查询参数（如 {@code ?page=2&size=20}）或 Thymeleaf 网页表单字段填进 Java 对象时，
 *   传统做法常需要先用无参构造器建出一个带默认值的空对象，再按客户端实际传来的字段逐个调用 Setter 赋值；
 *   把本类（可变查询/表单对象）和 {@link ApiResponse}（不可变接口返回对象）放在一起对比，能直观分清什么场景用 {@code record}、什么场景仍可用 Lombok。
 * - 【数据流向】
 *   HTTP 查询参数 {@code ?page=1&size=20&keyword=java} → Spring MVC 填入 {@code PageQuery} 实例 →
 *   Controller 入口贴上 {@code @Valid} 后由 Hibernate Validator 按 {@code @Min}/{@code @Max} 检查 →
 *   校验失败则抛出 {@code MethodArgumentNotValidException}，由 {@code sp_lib_config/.../web/GlobalExceptionHandler} 统一返回 HTTP 400。
 */
// 【注解】@Data（来自 Lombok）：组合注解，编译期一次性生成全部字段的 getter、setter、`toString`、`equals`、`hashCode`
//   和必需参数构造器，适合没有数据库关联关系的普通查询对象或表单对象。
// 【避坑提醒】绝对不要把 `@Data` 贴在 JPA `@Entity` 数据库实体类上！因为 JPA 实体往往存在懒加载字段或双向关联，
//   `@Data` 自动生成的 `toString`/`equals`/`hashCode` 会触发意外查库、死循环栈溢出或破坏 `HashSet` 一致性。
@Data
// 【注解】@Builder（来自 Lombok）：在编译期生成静态建造者类 `PageQueryBuilder`，支持链式写法 `PageQuery.builder().page(2).keyword("java").build()`。
// 【规则级别】[工程规范] 当一个对象有多个可选参数、或者在单元测试中需要按需构造对象时，`@Builder` 比长长的构造参数列表更易读。
@Builder
// 【注解】@NoArgsConstructor（来自 Lombok）：编译期自动生成无参构造器 `public PageQuery()`。
// 【作用与原理】一旦类上贴了 `@Builder`，Lombok 会生成全参构造器并导致 Java 编译器不再自动赠送默认无参构造器；
//   但 Spring MVC、Jackson、Thymeleaf 在反序列化或表单赋值时常需要无参构造器，因此这里必须显式补上。
// 【规则级别】[框架强制] 使用 `@Builder` 且需要支持框架反射实例化时，必须同时补写 `@NoArgsConstructor`。
@NoArgsConstructor
// 【注解】@AllArgsConstructor（来自 Lombok）：编译期自动生成全参构造器 `public PageQuery(int page, int size, String keyword)`。
// 【作用与原理】当我们显式写了 `@NoArgsConstructor` 后，`@Builder` 内部生成的 `build()` 方法需要调用全参构造器，所以必须配对补上。
// 【规则级别】[框架强制] `@Builder` 与 `@NoArgsConstructor` 同用时的必填配对注解。
@AllArgsConstructor
public class PageQuery {

    // =========================================================================
    // 【分区】分页边界与搜索关键词字段（带防恶意超大分页保护）
    // =========================================================================

    // 【注解】@Builder.Default（来自 Lombok）：告诉 `@Builder` 生成的代码，当调用方执行 `PageQuery.builder().build()`
    //   且没有显式调用 `.page(...)` 时，保留字段上写好的默认初始值 `1`。
    // 【避坑提醒】如果不加 `@Builder.Default`，Lombok 的 Builder 会忽略字段上的 `= 1`，把 `int page` 初始化为 Java 零值 `0`，
    //   紧接着就会触发下方 `@Min(1)` 校验报错！这一点已由 `ApiResponseTest#shouldProvideDefaultPageQueryValues` 专门测试守卫。
    @Builder.Default
    // 【注解】@Min(value = 1)（来自 Jakarta Bean Validation）：校验页码不能小于 1。
    // 【规则级别】[工程规范] 对外接口采用符合人类习惯的“从第 1 页开始计数”，传给 Spring Data `PageRequest` 时再减 1。
    @Min(value = 1, message = "页码不能小于 1")
    private int page = 1;

    // 【注解】@Builder.Default（来自 Lombok）：确保调用 `PageQuery.builder().build()` 且不传 `size` 时保留默认值 `20`，避免退化成 `0`。
    @Builder.Default
    // 【注解】@Min(value = 1)（来自 Jakarta Bean Validation）：校验每页条数至少为 1，防止传入 0 或负数导致分页 SQL 计算异常。
    @Min(value = 1, message = "每页条数不能小于 1")
    // 【注解】@Max(value = 100)（来自 Jakarta Bean Validation）：限制单次查询最多返回 100 条记录。
    // 【避坑提醒】如果不做上限限制，恶意请求只要传 `?size=9999999` 就能一次性把数据库缓存和 JVM 内存撑爆（典型的分页内存溢出风险）。
    // 【规则级别】[工程规范] 生产环境所有分页接口都必须对 `size` 设置硬上限。
    @Max(value = 100, message = "每页条数不能超过 100")
    private int size = 20;

    /**
     * 【作用与原理】可选的模糊搜索关键词；当客户端未传该参数时为 {@code null}，表示不按关键词过滤。
     */
    private String keyword;
}
