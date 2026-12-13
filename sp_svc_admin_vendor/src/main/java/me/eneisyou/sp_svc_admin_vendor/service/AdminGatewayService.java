package me.eneisyou.sp_svc_admin_vendor.service;

import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.api.ResumeModuleApi;
import me.eneisyou.ja_lib_common.api.VisitorModuleApi;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;

import java.util.List;

/// 【文件定位】后台跨模块只读查询重试网关（sp_svc_admin_vendor/.../service/AdminGatewayService.java）
///
/// - 所属层级：后端业务服务层（service/）。
/// - 【作用与原理】
///   通过公共库纯 Java 契约接口 [ResumeModuleApi] 与 [VisitorModuleApi] 在同进程内读取简历与访客数据，
///   并在只读方法上保留 Spring Framework 7 原生 `@Retryable` 自动重试保护（抵御云托管数据库或 Redis 偶发抖动）。
/// - 【规则级别】《架构取舍》 只读查询可安全重试；新建项目等非幂等写操作由控制器直接调用模块契约接口，不做盲目重试。
@Service
@RequiredArgsConstructor
public class AdminGatewayService {

    private final ResumeModuleApi resumeModuleApi;
    private final VisitorModuleApi visitorModuleApi;

    /// 【作用与原理】带指数退避重试地通过 [ResumeModuleApi] 进程内拉取完整简历聚合包。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ResumeBundleDto fetchResumeBundle() {
        return resumeModuleApi.getBundle();
    }

    /// 【作用与原理】带自动重试地通过 [ResumeModuleApi] 进程内拉取全部作品集项目列表。
    @Retryable(maxRetries = 2, delay = 50, multiplier = 2.0, jitter = 10)
    public List<ProjectDto> fetchProjects() {
        return resumeModuleApi.listProjects();
    }

    /// 【作用与原理】带自动重试地通过 [VisitorModuleApi] 进程内拉取全部访客留言和面试邀约。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public List<VisitorMessageDto> fetchAllMessages() {
        return visitorModuleApi.listAllMessages();
    }

    /// 【作用与原理】带自动重试地通过 [VisitorModuleApi] 进程内拉取全部作品点赞与浏览统计。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public List<ProjectLikeStatsDto> fetchProjectStats() {
        return visitorModuleApi.listProjectStats();
    }
}
