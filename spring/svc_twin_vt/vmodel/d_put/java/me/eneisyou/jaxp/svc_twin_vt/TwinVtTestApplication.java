package me.eneisyou.jaxp.svc_twin_vt;

// 导入 Spring Boot 组合启动注解，为本业务域库的独立测试提供自动装配与组件扫描入口
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【文件定位】虚拟线程版数字分身模块测试专用启动引导类（spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtTestApplication.java）
 *
 * - 所属层级：后端 AI 数字分身域（虚拟线程路线）-&gt; 测试引导层（{@code put/java}，绝不打入生产 JAR）。
 * - 【作用与原理】
 *   {@code svc_twin_vt} 是纯 {@code java-library} 业务域实现库，其 {@code src/main/java} 中没有 {@code @SpringBootApplication} 启动类
 *   （生产环境统一由总装入口 {@code spring/app_mybatis/src/main/java/me/eneisyou/jaxp/app_mybatis/JaxpMybatisApplication.java} 静态装入并启动）。
 *   为了让本模块可以脱离总装单体独立运行 {@code @SpringBootTest} 容器测试（PUT）与 Testcontainers Redis 集成测试（SIT / ITa），
 *   在 {@code put/java} 根包下提供本空壳启动类，使 Spring Test 自动向上查找并定位到它作为测试上下文的配置根。
 * - 【多对多关联文件】
 *   * 直接复用本启动类的测试类：
 *     - {@code spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtResilienceIntegrationTest.java}（同源码集 {@code vmodel/d_put/（与 vmodel/e_sit/）}）
 *     - {@code spring/svc_twin_vt/vmodel/e_sit/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtRedisIT.java}（同在 {@code put/java} 目录下直接复用本类）
 *   * 自动扫描加载的本模块组件：{@code config/TwinResilienceConfig.java}、{@code controller/TwinController.java}、{@code service/TwinChatService.java}、{@code service/TwinKnowledgeService.java}、{@code manager/TwinSessionManager.java}、{@code ai/TwinResumeAiTools.java}
 *   * 配套基础配置文件：{@code spring/svc_twin_vt/vmodel/d_put/resources/application.yml}
 */
// 【注解】@SpringBootApplication（来自 Spring Boot）：
//   作用与效果：组合注解，等价于同时标注 @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan；
//   启动测试容器时自动扫描 me.eneisyou.jaxp.svc_twin_vt 包及全部子包下的业务 Bean，并加载 Spring Boot 4、Resilience4j 与 lib_config 的自动装配类。
//   等效说明：也可拆写上述 3 个基础注解，使用 @SpringBootApplication 语义更清晰且符合标准 Spring Boot 测试规范。
@SpringBootApplication
public class TwinVtTestApplication {
    // 无需编写 main() 方法：@SpringBootTest 仅将本类作为配置扫描根元数据使用，不作为独立进程入口运行
}
