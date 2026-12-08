package me.eneisyou.ja_lib_common.event;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * 【文件定位】CNCF CloudEvents 1.0 标准领域事件信封（ja_lib_common/.../event/CloudEventEnvelope.java）
 * <p>
 * - 所属层级：后端纯 Java 公共库 -> 跨微服务异步事件标准数据契约层（不依赖 Spring 或任何云厂商 SDK）。
 * - 【作用与原理】
 *   在双云 Serverless 架构（谷歌云 Cloud Run + Pub/Sub Push、阿里云函数计算 FC 3.0 + EventBridge）中，
 *   不同云平台自带的事件外层格式并不完全一致；为了让全部微服务在本地、谷歌云和阿里云之间保持完全统一的事件数据结构，
 *   本类严格遵循 CNCF 开放标准 <b>CloudEvents 1.0</b> 定义不可变事件信封：
 *   <ul>
 *     <li>{@code specversion}：固定为 {@code "1.0"}，声明遵循 CloudEvents 1.0 规范；</li>
 *     <li>{@code id}：全局唯一事件编号（默认 UUID），供下游 HTTP Push 消费端做<b>幂等去重</b>，防止云端“至少一次投递（At-Least-Once）”引发重复处理；</li>
 *     <li>{@code source}：标识发出该事件的微服务来源（例如 {@code "/sp-svc-resume-jpa"}）；</li>
 *     <li>{@code type}：标识业务事件类型（例如 {@code "me.eneisyou.resume.updated"}），供云端事件总线按规则路由；</li>
 *     <li>{@code subject}：可选业务主题键（例如具体项目 slug 或留言 ID）；</li>
 *     <li>{@code traceid}：CloudEvents 扩展属性，用来串联上游请求线程与异步下游服务的全链路追踪编号；</li>
 *     <li>{@code data}：实际业务负载字段映射（刻意不夹带访客隐私联系方式）。</li>
 *   </ul>
 * - 【调用链路】
 *   <ul>
 *     <li>事件构造方：简历双服务（{@code ResumeEventPublisher}）与访客双服务（{@code VisitorEventPublisher}）调用静态工厂 {@link #of} 创建信封；</li>
 *     <li>事件发送端口：交给同包 {@link DomainEventPublisher#publish(CloudEventEnvelope)}；具体走本地日志/直推、谷歌云 Pub/Sub 还是阿里云 EventBridge，由 {@code sp_lib_config} 按配置自动装配决定；</li>
 *     <li>事件接收解码方：{@code sp_lib_config/.../messaging/CloudEventPushDecoder} 将云端 HTTP Push 回调统一还原回本 {@code record}，交给下游控制器处理。</li>
 *   </ul>
 * - 【规则级别】[工程规范] 在多云或云原生事件驱动架构中，使用厂商中立的 CNCF CloudEvents 1.0 标准作为统一事件信封，可彻底避免业务模型被单一云厂商锁死。
 */
// 【注解】@JsonInclude(JsonInclude.Include.NON_NULL)（Jackson 序列化注解）：序列化为 JSON 时自动省略值为 null 的可选字段（如 subject、traceid），让发往云端总线的消息体更紧凑。
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CloudEventEnvelope(
        // 【作用与原理】CloudEvents 协议版本号，固定为 "1.0"。
        String specversion,
        // 【作用与原理】单条事件的全局唯一标识（UUID），消费端依靠它实现幂等防重。
        String id,
        // 【作用与原理】事件发送源标识（遵循 URI 风格，例如 "/sp-svc-resume-jpa" 或 "/sp-svc-visitor-mybatis"）。
        String source,
        // 【作用与原理】事件业务类型（反向域名风格，例如 "me.eneisyou.resume.updated"），用于事件路由与规则过滤。
        String type,
        // 【作用与原理】声明 data 字段的媒体类型，固定为 "application/json"。
        String datacontenttype,
        // 【作用与原理】可选业务对象标识（例如变更原因或留言主键），便于运维快速筛查日志。
        String subject,
        // 【注解】@JsonFormat(shape = JsonFormat.Shape.STRING)（Jackson 日期格式注解）：强制把事件产生时间输出为标准 RFC 3339 / ISO-8601 字符串，满足 CloudEvents 1.0 规范。
        @JsonFormat(shape = JsonFormat.Shape.STRING) Instant time,
        // 【注解】@JsonProperty("traceid")（Jackson 字段名映射注解）：CloudEvents 扩展属性名规范要求全小写无下划线，因此把 Java 驼峰字段 traceId 映射为 "traceid"。
        @JsonProperty("traceid") String traceId,
        // 【作用与原理】不可变的业务数据键值对；紧凑构造器会做防御性只读拷贝，防止外部代码修改事件内容引发并发问题。
        Map<String, Object> data
) {

    // =========================================================================
    // 【分区】一、全仓统一标准常量（避免各微服务手写字符串拼错）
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
     * 【作用与原理】简历数据发生写操作（更新个人档案、增删改项目或技能）后发出的标准事件类型；
     * 下游 AI 数字分身服务（{@code sp_svc_twin_*}）收到该事件后立即清空内存简历缓存。
     */
    public static final String TYPE_RESUME_UPDATED = "me.eneisyou.resume.updated";

    /**
     * 【作用与原理】访客提交新留言或面试邀约且数据库主事务提交成功（{@code AFTER_COMMIT}）后发出的标准事件类型；
     * 由云端事件平台通过 HTTP Push 异步回调访客服务内部端点完成后续通知处理。
     */
    public static final String TYPE_VISITOR_INVITE_CREATED = "me.eneisyou.visitor.invite.created";

    // =========================================================================
    // 【分区】二、紧凑构造器（补齐必填默认值与防御性只读拷贝）
    // =========================================================================

    /**
     * 【作用与原理】Java 25 {@code record} 紧凑构造器在对象创建时自动执行：
     * 1. 强制校验 {@code source} 和 {@code type} 非空，避免发出无法路由的残缺事件；
     * 2. 自动补齐缺省的 {@code specversion}、随机 {@code id}、{@code datacontenttype} 和 {@code time}；
     * 3. 对传入的 {@code data} 做不可变防御拷贝，同时兼容其中可能存在的 {@code null} 值（{@code Map.copyOf} 遇到 null 值会抛异常，这里改用 {@code LinkedHashMap} 包装只读视图更稳妥）。
     */
    public CloudEventEnvelope {
        Objects.requireNonNull(source, "CloudEvent source 不能为空");
        Objects.requireNonNull(type, "CloudEvent type 不能为空");
        specversion = (specversion == null || specversion.isBlank()) ? SPEC_VERSION : specversion;
        id = (id == null || id.isBlank()) ? UUID.randomUUID().toString() : id;
        datacontenttype = (datacontenttype == null || datacontenttype.isBlank()) ? JSON_CONTENT_TYPE : datacontenttype;
        time = (time == null) ? Instant.now() : time;
        data = (data == null || data.isEmpty())
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }

    // =========================================================================
    // 【分区】三、便捷静态工厂方法
    // =========================================================================

    /**
     * 【作用与原理】快速构造一条带随机 UUID 与当前 UTC 时间戳的标准 CloudEvents 1.0 事件信封，
     * 省去业务代码每次手动填版本号、时间与内容类型的重复样板。
     */
    public static CloudEventEnvelope of(
            String source,
            String type,
            String subject,
            String traceId,
            Map<String, Object> data
    ) {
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
