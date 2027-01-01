package me.eneisyou.jaxp.lib_common.api;

// 导入访客互动域对外共享的不可变 DTO：定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;

// 导入 Java 集合接口，用于返回留言列表与点赞统计列表
import java.util.List;

/**
 * 【文件定位】访客互动域对外公开的模块化单体进程内契约接口（spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java）
 *
 * - 所属层级：后端纯 Java 公共契约库 -&gt; 跨模块同步调用接口层（不依赖 Spring，不暴露访客域数据库实体、Mapper 或 Repository）。
 * - 【作用与原理】
 *   为同一模块化单体进程内的管理台（{@code svc_admin_*}）与 AI 数字分身（{@code svc_twin_*}）提供强类型进程内调用入口：
 *   1. 管理台直接调用本接口查看全部留言、审核通过、删除留言和读取项目点赞汇总；
 *   2. AI 数字分身在用户表达面试邀约意向时，直接调用 [#submitMessage] 走访客域完整写库、独立审计子事务与
 *      事务提交后双云 CloudEvents 异步通知闭环，避免同容器 HTTP 自调用带来的额外延迟和线程耗尽风险。
 * - 【多对多关联文件】
 *   - 全部实现类（2 个，按两条静态单体路线各自装入 1 个）：
 *     1. spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java（装入 app_mybatis）
 *     2. spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java（装入 app_jpa）
 *   - 全部调用方（6 个）：
 *     1. spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java
 *     2. spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/service/AdminGatewayService.java
 *     3. spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/ai/TwinResumeAiTools.java
 *     4. spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/ai/TwinResumeAiTools.java
 *     5. spring/app_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/app_mybatis/MybatisMonolithWiringTest.java
 *     6. spring/app_jpa/vmodel/d_put/java/me/eneisyou/jaxp/app_jpa/JpaMonolithWiringTest.java
 * - 【规则级别】《架构取舍》 跨模块同步协作统一走公开 Java 接口直调，严禁同进程回环 HTTP 调用。
 */
public interface VisitorModuleApi {

    /**
     * 【作用与原理】查询包含未审核记录在内的全量访客留言与面试邀约列表（按创建时间倒序），供管理后台审核管理。
     */
    List<VisitorMessageDto> listAllMessages();

    /**
     * 【作用与原理】提交一条新访客留言或面试邀约；实现类内部负责客户端限流校验、写库、{@code REQUIRES_NEW} 独立审计记录
     * 以及事务提交成功（{@code AFTER_COMMIT}）后的 CloudEvents 异步事件发布。
     * 【参数】command 为不可变留言提交指令；clientKey 为用于防刷限流的调用来源标识（如客户端 IP 或 {@code "ai-twin"}）。
     */
    VisitorMessageDto submitMessage(SubmitVisitorMessageCommand command, String clientKey);

    /**
     * 【作用与原理】将指定主键 ID 的访客留言标记为审核通过（{@code approved = true}），使其在公开留言墙可见。
     * 【参数】id 为目标留言主键；不存在时实现类抛出 404 {@link me.eneisyou.jaxp.lib_common.exception.BusinessException}。
     */
    VisitorMessageDto approveMessage(Long id);

    /**
     * 【作用与原理】按主键 ID 永久删除指定访客留言记录；不存在时实现类抛出 404 业务异常。
     */
    void deleteMessage(Long id);

    /**
     * 【作用与原理】查询全部项目的累计点赞数与浏览量统计列表，供管理台总览页汇总展示。
     */
    List<ProjectLikeStatsDto> listProjectStats();

    /**
     * 【作用与原理】跨模块提交访客留言或面试邀约的不可变指令载体（Java 25 {@code record}，等效于普通不可变类加 Lombok {@code @Value}）。
     * 【构造方】svc_twin_{vt,r4j}/.../ai/TwinResumeAiTools.java 中的 submitInterviewInvite()。
     */
    record SubmitVisitorMessageCommand(
            // 访客姓名或称呼
            String visitorName,
            // 访客所属公司或组织（可为空）
            String company,
            // 访客职位或身份（如 HR、技术负责人，可为空）
            String role,
            // 访客联系方式（如邮箱或微信号，仅后台可见，不随公开事件泄露）
            String contact,
            // 留言分类（例如 "GUESTBOOK" 普通留言 或 "INTERVIEW_INVITE" 面试邀约）
            String messageType,
            // 留言或邀约正文内容
            String content
    ) {
    }
}
