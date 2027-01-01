package me.eneisyou.jaxp.lib_common.event;

// 导入 Jackson 序列化格式控制注解（由 spring/lib_common/pom.xml 引入的 jackson-annotations）
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

// 导入 UTC 时间戳、只读集合包装、保序哈希表、非空校验工具与 UUID 生成器
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * 【文件定位】CNCF CloudEvents 1.0 标准领域事件信封（spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/CloudEventEnvelope.java）
 *
 * - 所属层级：后端纯 Java 公共契约库 -&gt; 双云 Serverless 异步事件统一数据模型（不依赖 Spring 或任何云厂商 SDK）。
 * - 【作用与原理】
 *   GCP Pub/Sub Push 与阿里云 EventBridge 各自的外层推送格式不同；为了让 {@code jaxp-mybatis}（GCP Cloud Run）
 *   与 {@code jaxp-jpa}（阿里云 FC 3.0）以及本地模式使用完全一致的异步事件数据结构，本类严格按 CNCF <b>CloudEvents 1.0</b>
 *   开放规范定义不可变事件信封：
 *   - {@code specversion}：固定 {@code "1.0"}；
 *   - {@code id}：全局唯一事件编号（UUID），供接收端幂等去重，防止云端“至少一次投递”导致重复通知；
 *   - {@code source}：事件来源标识（如 {@code "/svc-visitor-mybatis"} 或 {@code "/svc-visitor-jpa"}）；
 *   - {@code type}：事件业务类型（生产主链路为 {@code "me.eneisyou.visitor.invite.created"}），供云端事件总线路由；
 *   - {@code subject}：可选业务主题键（如 {@code "visitor_message:42"}）；
 *   - {@code traceid}：CloudEvents 扩展属性，用来串联上游请求与下游异步回调的链路追踪编号；
 *   - {@code data}：经过防御性不可变拷贝的业务数据键值对（不夹带访客隐私联系方式）。
 * - 【多对多关联文件】
 *   - 事件构造方：
 *     - spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorEventPublisher.java
 *     - spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorEventPublisher.java
 *   - 事件发送端口与三套适配器：
 *     - spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/DomainEventPublisher.java
 *     - spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/{LocalDomainEventPublisher,GcpPubSubRestEventPublisher,AliyunEventBridgeHttpEventPublisher}.java
 *   - 入站解码与接收控制器：
 *     - spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/CloudEventPushDecoder.java
 *     - spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/event/VisitorEventPushController.java
 *     - spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/event/VisitorEventPushController.java
 * - 【规则级别】《工程规范》 多云事件驱动系统使用厂商中立的 CloudEvents 1.0 契约，避免业务代码被单一云平台绑定。
 */
// 【注解】@JsonInclude(JsonInclude.Include.NON_NULL)（Jackson 类级序列化注解）：
//   - 效果：序列化本 Record 为 JSON 时，自动跳过值为 null 的可选字段（如 subject、traceid），输出更紧凑的标准 CloudEvent JSON。
//   - 等效写法：也可以在单个字段上贴 @JsonInclude(NON_NULL)，或在 application.yml 里设 spring.jackson.default-property-inclusion=non_null；
//     贴在类上只影响本信封，不产生全局副作用，语义最清晰。
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CloudEventEnvelope(
        // CloudEvents 规范版本号，紧凑构造器保证缺省时补齐为 "1.0"
        String specversion,
        // 全局唯一事件 UUID，入站消费端（EventPushGuard）按此值执行幂等防重
        String id,
        // 事件发送源 URI 标识（必填，例如 "/svc-visitor-mybatis"）
        String source,
        // 事件类型字符串（必填，例如 "me.eneisyou.visitor.invite.created"），供 Pub/Sub 与 EventBridge 路由
        String type,
        // data 负载的媒体类型，固定为 "application/json"
        String datacontenttype,
        // 可选业务主题标识（如留言主键），便于日志快速定位对应业务记录
        String subject,
        // 【注解】@JsonFormat(shape = JsonFormat.Shape.STRING)（Jackson 时间格式化注解）：
        //   - 效果：强制把 java.time.Instant 序列化为 RFC 3339 / ISO-8601 字符串（如 "2026-12-01T12:00:00Z"），而非数字时间戳；
        //   - 原因：CloudEvents 1.0 规范强制要求 time 字段必须是 RFC 3339 字符串，否则 GCP/阿里云事件网关会拒绝接收。
        @JsonFormat(shape = JsonFormat.Shape.STRING) Instant time,
        // 【注解】@JsonProperty("traceid")（Jackson 字段名映射注解）：
        //   - 效果：将 Java 驼峰字段 traceId 映射为全小写 JSON 键 "traceid"；
        //   - 原因：CloudEvents 1.0 规范强制要求所有自定义扩展属性名只允许使用小写字母和数字（不允许大写或下划线）。
        @JsonProperty("traceid") String traceId,
        // 业务负载键值对（经紧凑构造器做防御性不可变包装，禁止创建后再修改）
        Map<String, Object> data
) {

    // =========================================================================
    // 【分区】一、全仓统一事件常量（集中定义，避免各业务模块手写字符串拼错）
    // =========================================================================

    /**
     * 【作用与原理】CNCF CloudEvents 1.0 规范固定版本号常量。
     */
    public static final String SPEC_VERSION = "1.0";

    /**
     * 【作用与原理】标准 JSON 负载媒体类型常量。
     */
    public static final String JSON_CONTENT_TYPE = "application/json";

    /**
     * 【作用与原理】简历变更事件类型常量（保留供协议兼容与测试使用；在模块化单体运行期，
     * 简历写库后已直接清除云托管 Redis 缓存并发布进程内 {@link ResumeUpdatedLocalEvent} 刷新同进程降级快照，不再走公有云消息总线）。
     */
    public static final String TYPE_RESUME_UPDATED = "me.eneisyou.resume.updated";

    /**
     * 【作用与原理】访客留言或面试邀约在主数据库事务提交成功（{@code AFTER_COMMIT}）后发出的标准事件类型；
     * 供 GCP Pub/Sub（{@code infra/gcp/messaging.tf}）与阿里云 EventBridge（{@code infra/aliyun/messaging.tf}）
     * 异步 HTTP Push 回调 {@code /internal/events/visitor-invite} 执行后续耗时外部通知与失败重试。
     */
    public static final String TYPE_VISITOR_INVITE_CREATED = "me.eneisyou.visitor.invite.created";

    // =========================================================================
    // 【分区】二、Java 25 Record 紧凑构造器（入参防空校验、默认值补齐与防御性不可变拷贝）
    // =========================================================================

    /**
     * 【作用与原理】Java {@code record} 紧凑构造器（省略参数列表，在字段赋值前自动运行）负责 3 项不变式保护：
     * 1. 强制 {@code source} 和 {@code type} 不为 {@code null}，避免发出无法路由的残缺事件；
     * 2. 为缺失的 {@code specversion}、{@code id}、{@code datacontenttype}、{@code time} 补齐合法默认值；
     * 3. 对 {@code data} 做防御性不可变拷贝（使用 {@code LinkedHashMap} 保留插入顺序且允许 value 为 {@code null}，避免 {@code Map.copyOf} 遇 {@code null} 抛异常）。
     */
    public CloudEventEnvelope {
        // 校验必填路由字段 source 与 type，缺省直接抛出带中文提示的 NullPointerException（由 CloudEventEnvelopeTest 覆盖验证）
        Objects.requireNonNull(source, "CloudEvent source 不能为空");
        Objects.requireNonNull(type, "CloudEvent type 不能为空");
        // 若调用方未填版本号或传空白串，自动补齐为 "1.0"
        specversion = (specversion == null || specversion.isBlank()) ? SPEC_VERSION : specversion;
        // 若调用方未指定事件 ID，自动生成全局唯一随机 UUID 供消费端幂等去重
        id = (id == null || id.isBlank()) ? UUID.randomUUID().toString() : id;
        // 若调用方未指定内容类型，自动补齐为 "application/json"
        datacontenttype = (datacontenttype == null || datacontenttype.isBlank()) ? JSON_CONTENT_TYPE : datacontenttype;
        // 若调用方未传时间戳，自动填入当前 UTC 时刻
        time = (time == null) ? Instant.now() : time;
        // 若 data 为空则返回空不可变 Map；否则先复制到新的 LinkedHashMap 断开外部引用，再套不可变只读视图防止外部篡改
        data = (data == null || data.isEmpty())
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }

    // =========================================================================
    // 【分区】三、便捷静态工厂方法
    // =========================================================================

    /**
     * 【作用与原理】一键构造带随机 UUID 与当前 UTC 时间戳的标准 CloudEvents 1.0 事件信封，
     * 供业务发布器（如 {@code VisitorEventPublisher}）调用，避免每次重复传 {@code SPEC_VERSION}、{@code UUID}、{@code JSON_CONTENT_TYPE} 与 {@code Instant.now()}。
     */
    public static CloudEventEnvelope of(
            // 【参数】事件来源 URI 标识（如 `"/svc-visitor-mybatis"`），由上游业务发布器（如 `VisitorEventPublisher`）传入，不能为空
            String source,
            // 【参数】事件业务类型（如本类常量 `TYPE_VISITOR_INVITE_CREATED`），供 GCP Pub/Sub 与阿里云 EventBridge 路由过滤，不能为空
            String type,
            // 【参数】可选业务主题标识（如 `"visitor_message:42"`），由业务发布器传入，便于日志检索具体业务实体
            String subject,
            // 【参数】链路追踪编号（通常取自 HTTP 请求头 `X-Trace-Id`），用于串联同步写库与下游异步事件回调日志
            String traceId,
            // 【参数】业务负载键值对（仅含非隐私摘要字段，由业务发布器构造；传入后由紧凑构造器做不可变防御拷贝）
            Map<String, Object> data
    ) {
        // 委托给规范全参构造器（会自动执行上方紧凑构造器的校验与防御拷贝逻辑）
        return new CloudEventEnvelope(
                SPEC_VERSION,
                UUID.randomUUID().toString(),
                source,
                type,
                JSON_CONTENT_TYPE,
                subject,
                Instant.now(),
                traceId,
                data
        );
    }
}
