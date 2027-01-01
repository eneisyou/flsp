package me.eneisyou.jaxp.svc_twin_r4j;

// 导入 Spring Boot 组合启动注解，为本业务域库的独立测试提供自动装配与组件扫描根
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【文件定位】Resilience4j 版数字分身模块测试专用启动引导类（spring/svc_twin_r4j/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_r4j/TwinR4jTestApplication.java）
 *
 * - 所属层级：后端 AI 数字分身域（Resilience4j 路线）-&gt; 测试引导层（{@code put/java}，绝不打入生产 JAR）。
 * - 【作用与原理】
 *   {@code svc_twin_r4j} 是纯 {@code java-library} 业务域实现库，{@code src/main/java} 下不包含 {@code @SpringBootApplication} 启动类
 *   （生产环境统一由总装入口 {@code spring/app_jpa/src/main/java/me/eneisyou/jaxp/app_jpa/JaxpJpaApplication.java} 静态装入并启动）。
 *   在 {@code put/java} 根包下提供本空壳启动类后，{@code @SpringBootTest} 可自动发现它，脱离总装单体独立拉起测试容器运行 Resilience4j 代理测试与 Redis 真容器测试。
 * - 【多对多关联文件】
 *   * 复用本启动类的测试类：
 *     - {@code spring/svc_twin_r4j/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_r4j/TwinR4jResilienceIntegrationTest.java}（同源码集 {@code vmodel/d_put/（与 vmodel/e_sit/）}）
 *     - {@code spring/svc_twin_r4j/vmodel/e_sit/java/me/eneisyou/jaxp/svc_twin_r4j/TwinR4jRedisIT.java}（同在 {@code put/java} 目录下直接复用本类）
 *   * 自动扫描加载的本模块组件：{@code controller/TwinController.java}、{@code service/TwinChatService.java}、{@code service/TwinKnowledgeService.java}、{@code manager/TwinSessionManager.java}、{@code ai/TwinResumeAiTools.java}
 *   * 配套基础配置文件：{@code spring/svc_twin_r4j/vmodel/d_put/resources/application.yml}
 */
// 【注解】@SpringBootApplication（来自 Spring Boot）：
//   作用与效果：组合注解（等价于 @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan），
//   自动扫描 me.eneisyou.jaxp.svc_twin_r4j 包及子包并激活 Spring Boot 4、Resilience4j 四件套与 lib_config 自动装配。
//   等效说明：与拆写上述 3 个基础注解完全等效。
@SpringBootApplication
public class TwinR4jTestApplication {
    // 无需 main() 方法：仅作为 @SpringBootTest 自动向上检索配置根时的标记类
}
