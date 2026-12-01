package me.eneisyou.sp_svc_twin;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.sp_svc_twin.client.ResumeHttpClient;
import me.eneisyou.sp_svc_twin.dto.TwinChatRequest;
import me.eneisyou.sp_svc_twin.service.TwinChatService;
import me.eneisyou.sp_svc_twin.service.TwinKnowledgeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * 【L1 文件定位】Resilience4j 2.4.0 {@code @CircuitBreaker} 真实 AOP 代理集成测试
 * <p>
 * - 为什么除了 {@link TwinChatServiceTest} 外还需要本测试？
 *   【原理】Resilience4j 的 {@code @CircuitBreaker} 依赖 Spring AOP 代理在方法抛异常时切入并路由至
 *   {@code fallbackResumeKnowledge}；纯 {@code new TwinKnowledgeService(...)} 单元测试没有代理层，
 *   因此必须在 {@code @SpringBootTest} 容器中通过 Spring Boot 3.4+/4 现代注解 {@link MockitoBean}
 *   （已取代废弃的 {@code @MockBean}）模拟下游宕机，真实检验断路器代理拦截与降级效果！
 */
// 【注解】@SpringBootTest：启动完整 Spring 应用上下文（含 Resilience4j CircuitBreakerAspect 真实 AOP 代理），
//   - 底层机制：只有经过 Spring 容器生成的代理 Bean，TwinKnowledgeService#loadResumeKnowledge 上的 @CircuitBreaker 才会真实切入并触发降级。
@SpringBootTest
class TwinResilienceIntegrationTest {

    // 【注解】@MockitoBean：Spring Framework 6.2+ / Spring Boot 4 现代测试替身注解（全面取代已移除的旧版 @MockBean）
    //   - 底层机制：在测试容器刷新前将名为 ResumeHttpClient 的真实 @HttpExchange Bean 替换为 Mockito 代理，精准模拟下游 8081 端口宕机。
    @MockitoBean
    private ResumeHttpClient resumeHttpClient;

    // 【注解】@Autowired：从测试上下文注入受 Resilience4j AOP 代理包裹的完整 TwinChatService 调用链
    @Autowired
    private TwinChatService twinChatService;

    // 【注解】@Test：JUnit 5 集成测试方法，实证下游异常经 Resilience4j AOP 路由到 fallbackResumeKnowledge
    @Test
    // 【注解】@DisplayName：标注断路器 AOP 代理降级集成测试用例名称
    @DisplayName("下游 sp_svc_resume 抛出异常时，Resilience4j @CircuitBreaker AOP 代理应自动路由至降级兜底")
    void shouldTriggerCircuitBreakerFallbackWhenResumeServiceDown() {
        when(resumeHttpClient.getBundle()).thenThrow(new RuntimeException("Connection refused: 8081"));

        TwinChatResponseDto response = twinChatService.chat(new TwinChatRequest("你的核心技能栈是什么？"));

        assertThat(response.degraded()).isTrue();
        assertThat(response.toolsUsed()).containsExactly(TwinKnowledgeService.TOOL_FALLBACK_STATIC);
        assertThat(response.answer()).contains("Java 25").contains("降级");
    }
}
