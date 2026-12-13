package me.eneisyou.ja_lib_common.api;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;

import java.util.List;

/// 【文件定位】访客互动域对外公开的模块化单体进程内契约接口（ja_lib_common/.../api/VisitorModuleApi.java）
///
/// - 所属层级：后端纯 Java 公共库 -> 模块间公开接口契约层（不依赖 Spring，严禁暴露数据库实体或持久层细节）。
/// - 【作用与原理】
///   为同一单体进程内的管理后台（`sp_svc_admin_*`）和 AI 数字分身（`sp_svc_twin_*`）提供强类型进程内调用入口：
///   - 管理后台通过本接口查询全量留言、审核通过、删除留言与查看作品点赞统计；
///   - AI 数字分身在识别到面试邀约意向时，直接通过本接口调用访客域写库与事务提交后 CloudEvent 异步通知闭环。
/// - 【调用链路】
///   - 实现方：`sp_svc_visitor_mybatis/.../VisitorService`（默认）或 `sp_svc_visitor_jpa/.../VisitorService`（对照）；
///   - 调用方：`sp_svc_admin_{vendor,vanilla}` 与 `sp_svc_twin_{vt,r4j}`。
/// - 【规则级别】《架构取舍》 保持编译期物理隔离：调用方仅依赖本接口与不可变 Command/DTO，彻底消除同容器 HTTP 自调用开销与死锁风险。
public interface VisitorModuleApi {

    /// 【作用与原理】查询包含未审核项在内的全量访客留言与面试邀约列表，供管理后台审核展示。
    List<VisitorMessageDto> listAllMessages();

    /// 【作用与原理】提交一条新访客留言或面试邀约（含限流、独立审计子事务与 `AFTER_COMMIT` 双云异步事件发布）。
    VisitorMessageDto submitMessage(SubmitVisitorMessageCommand command, String clientKey);

    /// 【作用与原理】审核通过指定主键的留言，使其在公开留言墙展示。
    VisitorMessageDto approveMessage(Long id);

    /// 【作用与原理】永久删除指定主键的访客留言记录。
    void deleteMessage(Long id);

    /// 【作用与原理】查询全部作品的累计点赞数与浏览量统计列表，供管理后台总览卡片汇总。
    List<ProjectLikeStatsDto> listProjectStats();

    /// 【作用与原理】跨模块提交访客留言或面试邀约的不可变指令载体（替代原微服务跨网 `TwinVisitorInviteRequest`）。
    record SubmitVisitorMessageCommand(
            String visitorName,
            String company,
            String role,
            String contact,
            String messageType,
            String content
    ) {
    }
}
