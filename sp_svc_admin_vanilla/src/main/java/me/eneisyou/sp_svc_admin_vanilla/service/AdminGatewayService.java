package me.eneisyou.sp_svc_admin_vanilla.service;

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

/// 【文件定位】后台同进程只读查询网关服务（sp_svc_admin_vanilla/.../service/AdminGatewayService.java）
///
/// - 所属层级：后端业务服务层（service/）。
/// - 【作用与原理】
///   集中封装管理后台对同进程简历模块（[ResumeModuleApi]）与访客模块（[VisitorModuleApi]）的全部**幂等只读查询**，
///   并在每个查询方法上叠加 Spring Framework 7 原生 `@Retryable` 注解。当托管数据库或 Redis 出现瞬时连接抖动时，
///   Spring 自动生成的代理对象会按照“指数退避 + 随机抖动”策略重试，避免管理员一刷新页面就直接看到报错或空白数据。
/// - 【依赖来源】
///   - [ResumeModuleApi] 与 [VisitorModuleApi]：来自 `ja_lib_common` 公开契约接口，在总装模块 `sp_app_flsp_jpa` 启动时由 JPA 实现 Bean 自动注入；
///   - 重试代理开关：依赖 [me.eneisyou.sp_svc_admin_vanilla.config.AdminResilienceConfig] 上的 `@EnableResilientMethods` 才能在运行期生效。
/// - 【调用链路】
///   `AdminDashboardController` / `ResumeAdminController` / `VisitorAdminController` →
///   本类 `@Retryable` 代理方法 → `ResumeModuleApi` / `VisitorModuleApi`（进程内直接调用，无 HTTP 环回）；
///   自动化验证用例见 `AdminVanillaSecurityTest#shouldRetryTransientReadFailureViaSpring7Retryable`。
/// - 【避坑提醒】
///   1. 只对**幂等只读查询**开启自动重试，绝不把新建项目这类非幂等写操作放进来盲目重试，否则瞬时异常重试可能导致数据库写入重复项目；
///   2. `@Retryable` 基于 Spring AOP 代理工作，必须由外部 Bean（如控制器）调用本类方法才会触发重试，同类内部 `this.xxx()` 自调用会绕过代理。
/// - 【规则级别】《工程规范》 读操作可安全退避重试，非幂等写操作由控制器直接调用模块契约接口并向用户展示明确成败结果。
// 【注解】@Service（来自 Spring Framework）：把本类注册为业务层单例 Bean，这样 Spring 容器才会为它创建带 @Retryable 拦截逻辑的运行期代理对象。
@Service
// 【注解】@RequiredArgsConstructor（来自 Lombok）：编译期自动生成包含两个 final 模块契约字段的构造方法，Spring 识别唯一构造器后自动完成依赖注入。
@RequiredArgsConstructor
public class AdminGatewayService {

    private final ResumeModuleApi resumeModuleApi;
    private final VisitorModuleApi visitorModuleApi;

    // =========================================================================
    // 【分区】一、简历模块（ResumeModuleApi）带退避重试的只读查询
    // =========================================================================

    /// 【作用与原理】拉取简历聚合数据包（档案、项目、技能、经历），首次失败后最多自动重试 2 次（共最多尝试 3 次），供总览仪表盘使用。
    // 【注解】@Retryable（来自 Spring Framework 7）：开启原生零外部依赖自动重试；
    //   maxRetries = 2 表示首次异常后最多再重试 2 次，delay = 100 表示首次重试等待 100ms，multiplier = 2.0 按 2 倍指数退避，jitter = 20 加入 ±20ms 随机抖动。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ResumeBundleDto fetchResumeBundle() {
        return resumeModuleApi.getBundle();
    }

    /// 【作用与原理】拉取全部作品集项目列表，首次失败后最多自动重试 2 次，供作品集管理页使用。
    // 【注解】@Retryable（来自 Spring Framework 7）：为作品集列表查询设置最多 2 次额外重试，初始间隔 50ms、2 倍增长、随机抖动 10ms，同时兼顾快速恢复与测试执行速度。
    @Retryable(maxRetries = 2, delay = 50, multiplier = 2.0, jitter = 10)
    public List<ProjectDto> fetchProjects() {
        return resumeModuleApi.listProjects();
    }

    // =========================================================================
    // 【分区】二、访客模块（VisitorModuleApi）带退避重试的只读查询
    // =========================================================================

    /// 【作用与原理】拉取包含待审核与已公开项在内的全量访客留言列表，在数据库短暂抖动时自动重试恢复。
    // 【注解】@Retryable（来自 Spring Framework 7）：对抗托管库短暂波动，最多额外重试 2 次（初始延迟 100ms、2 倍增长、随机抖动 20ms）。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public List<VisitorMessageDto> fetchAllMessages() {
        return visitorModuleApi.listAllMessages();
    }

    /// 【作用与原理】拉取各作品集的累计点赞与浏览统计数据，供仪表盘总览卡片汇总显示。
    // 【注解】@Retryable（来自 Spring Framework 7）：在统计查询偶发失败时按指数退避策略自动再重试最多 2 次，降低仪表盘点赞总数偶发显示为 0 的概率。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public List<ProjectLikeStatsDto> fetchProjectStats() {
        return visitorModuleApi.listProjectStats();
    }
}
