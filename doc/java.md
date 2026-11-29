### Controller 层

> 负责接收 HTTP 请求、解析参数、校验数据并返回 JSON 响应或统一异常。

1. 类与路由映射注解

- @RestController：组合了 @Controller 和 @ResponseBody，表示该类是 RESTful 控制器，所有方法的返回值直接序列化为 JSON/XML 写入 HTTP 响应体。
- @RequestMapping：定义类或方法的公共请求路径前缀、请求方法或媒体类型。
- 语义化请求映射：
  - @GetMapping：查询资源（HTTP GET）
  - @PostMapping：创建资源（HTTP POST）
  - @PutMapping：全量更新资源（HTTP PUT）
  - @PatchMapping：局部更新资源（HTTP PATCH）
  - @DeleteMapping：删除资源（HTTP DELETE）

2. 请求参数提取与校验注解

- @PathVariable：提取 URL 路径中的占位符变量（如 /users/{id}）。
- @RequestParam：提取 URL 查询参数（如 ?page=1&size=10）或表单字段。
- @RequestBody：将请求体中的 JSON 字符串反序列化为 Java 对象（DTO/Record）。
- @RequestHeader / @CookieValue：提取指定 HTTP 请求头（如 Authorization）或 Cookie 值。
- @Valid / @Validated：触发参数校验（配合 Jakarta Validation 的 @NotBlank、@NotNull、@Min 等注解使用）。

3. 全局异常处理与声明式 HTTP 客户端

- @RestControllerAdvice：全局控制器增强器，常与 @ExceptionHandler 配合实现全局异常捕获与统一响应包装。
- @ResponseStatus：指定方法或自定义异常返回给前端的 HTTP 状态码（如 HttpStatus.CREATED）。
- @HttpExchange（及其衍生 @GetExchange、@PostExchange）：Spring 6/7 推出的原生声明式 HTTP 客户端注解，用法类似 OpenFeign，直接通过接口调用外部微服务。
  Java

@RestController@RequestMapping("/api/v1/users")public class UserController {

    @GetMapping("/{id}")
    public UserDto getUser(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean detail,
            @RequestHeader("X-Trace-Id") String traceId) {
        return new UserDto(id, "张三");
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Long createUser(@RequestBody @Valid CreateUserRequest req) {
        return 1001L;
    }

}@RestControllerAdvicepublic class GlobalExceptionHandler {
@ExceptionHandler(IllegalArgumentException.class)
@ResponseStatus(HttpStatus.BAD_REQUEST)
public Map<String, String> handleBadRequest(IllegalArgumentException ex) {
return Map.of("error", ex.getMessage());
}
}
二、 服务层（Service 层）
负责核心业务逻辑编排、事务控制、异步执行、定时任务与缓存管理。

1. 业务组件与事务管理

- @Service：标记业务逻辑层组件，语义化等同于 @Component，会被自动注册为 Spring 容器中的 Bean。
- @Transactional：声明式事务管理。方法执行正常则提交事务，抛出未捕获的 RuntimeException 或 Error 时自动回滚（生产环境通常显式指定 rollbackFor = Exception.class）。

2. 异步任务与定时调度

- @Async：将方法标记为异步执行（提交到后台线程池，主线程不阻塞；需在启动类或配置类上加 @EnableAsync 开启）。
- @Scheduled：声明定时任务，支持 cron 表达式、fixedRate（固定频率）和 fixedDelay（固定延迟；需加 @EnableScheduling 开启）。

3. 方法级缓存控制（Spring Cache）

- @Cacheable：查询前先查缓存；命中则直接返回缓存，未命中则执行方法并将结果写入缓存。
- @CachePut：每次都执行方法，并用最新返回值更新缓存（常用于更新操作）。
- @CacheEvict：删除指定缓存（常用于删除数据或清空缓存；需加 @EnableCaching 开启）。
  Java

@Servicepublic class OrderService {

    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "orders", key = "#order.id")
    public void updateOrder(Order order) {
        // 数据库更新操作，失败自动回滚，成功则剔除旧缓存
    }

    @Cacheable(value = "orders", key = "#id")
    public Order getOrderById(Long id) {
        return queryFromDb(id); // 只有缓存未命中时才会真正查库
    }

    @Async
    public void sendOrderNotifyEmail(Long orderId) {
        // 异步发送邮件，不阻塞下单主流程
    }

    @Scheduled(cron = "0 0 2 * * ?")
    public void closeTimeoutOrders() {
        // 每天凌晨 2 点自动扫描关闭超时未支付订单
    }

}
三、 数据访问层（Repository / Persistence 层）
负责与关系型数据库（PostgreSQL / MySQL）或 NoSQL 交互。

1. 通用持久层标识

- @Repository：标记数据访问组件。除了注册为 Bean 外，它还会自动开启持久化异常翻译（将原生 JDBC 或厂商特定的 SQL 异常统一转换为 Spring 的 DataAccessException 体系）。

2. Spring Data JPA / ORM 核心注解

- @Entity / @Table：声明实体类及其映射的数据库表名。
- @Id / @GeneratedValue：声明主键及主键生成策略（如自增 IDENTITY 或 UUID）。
- @Column：映射字段与列名、长度、非空及唯一约束。
- @Query：在 Repository 接口方法上编写自定义 JPQL 或原生 SQL（nativeQuery = true）。
- @Modifying：配合 @Query 执行 UPDATE 或 DELETE 语句时必须添加。

3. MyBatis 生态补充注解（国内项目高频）

- @Mapper / @MapperScan：将 MyBatis 接口注册为动态代理 Bean。
- @Param：为 Mapper 方法的多个参数命名，供 XML 中的 #{name} 引用。
  Java

@Entity@Table(name = "t_product")public class Product {
@Id
@GeneratedValue(strategy = GenerationType.IDENTITY)
private Long id;

    @Column(nullable = false, length = 100)
    private String name;

}@Repositorypublic interface ProductRepository extends JpaRepository<Product, Long> {

    @Modifying
    @Query("UPDATE Product p SET p.name = :name WHERE p.id = :id")
    int updateProductName(@Param("id") Long id, @Param("name") String name);

}
四、 配置与 IoC 容器管理层（Core & Config）
负责应用启动、Bean 装配、依赖注入、配置读取与条件化加载。

1. 启动与 Bean 注册

- @SpringBootApplication：核心启动注解，等价于 @SpringBootConfiguration + @EnableAutoConfiguration（开启自动装配） + @ComponentScan（包扫描）。
- @Configuration：声明配置类（替代传统 XML 配置文件）。
- @Bean：贴在 @Configuration 类的方法上，将方法的返回值注册为 Spring 容器中的 Bean（常用于引入第三方库的客户端对象，如 RestClient、ObjectMapper）。
- @Component：通用组件注解（当某个类不属于 Controller / Service / Repository 时使用，如工具类、过滤器）。
- @Import：显式导入其他配置类或 RuntimeHintsRegistrar 等注册器。

2. 依赖注入（DI）

- @Autowired：按类型（byType）自动注入 Bean。(注：2026 年现代 Spring 规范中，如果类只有一个构造函数，可省略 @Autowired 直接通过构造函数注入)。
- @Qualifier：当同一个接口有多个实现类 Bean 时，按名称精确指定注入哪一个。
- @Primary：标记某个 Bean 为默认首选实现，解决多实现类冲突。
- @Resource：Jakarta 标准注解，默认按名称（byName）注入，找不到再按类型。
- @Lazy：延迟初始化 Bean，直到第一次被使用时才创建（也可用于打破构造器循环依赖）。

3. 外部配置绑定

- @Value：读取 application.yml 中的单个配置值（如 @Value("${app.timeout:3000}")）或 SpEL 表达式。
- @ConfigurationProperties：将配置文件中带有统一前缀的一组属性类型安全地批量绑定到 Java 类或 record 上（生产环境最推荐）。

4. 环境隔离、条件装配与生命周期

- @Profile：指定配置类或 Bean 仅在特定环境（如 dev、prod）激活时生效。
- @ConditionalOnProperty / @ConditionalOnMissingBean / @ConditionalOnClass：条件装配核心注解，决定配置或 Bean 是否生效（编写自定义 Starter 的基石）。
- @Scope：指定 Bean 作用域（默认 singleton 单例，可选 prototype 多例、request 等）。
- @PostConstruct / @PreDestroy：Bean 初始化完成后的回调方法与容器销毁前的资源清理回调。
  Java

@Configuration@ConfigurationProperties(prefix = "app.storage")public record StorageProperties(String endpoint, String bucket, int maxRetries) {}@Configurationpublic class AppConfig {

    @Bean
    @Profile("prod")
    @ConditionalOnMissingBean
    public RestClient externalApiClient(StorageProperties props) {
        return RestClient.builder()
                .baseUrl(props.endpoint())
                .build();
    }

}
五、 AOP 切面与事件驱动层
用于解耦横切关注点（日志、监控、限流）以及模块间的异步消息解耦。

1. AOP 面向切面编程

- @Aspect：声明当前类是一个切面类（需配合 @Component 使用）。
- @Pointcut：定义可复用的切入点表达式（按包路径、方法签名或自定义注解匹配）。
- 5 大通知类型：
  - @Around：环绕通知，控制力最强，包裹目标方法前后执行（通过 joinPoint.proceed() 放行）。
  - @Before：前置通知，目标方法执行前触发。
  - @After：后置最终通知，无论方法是否抛异常都会执行（类似 finally）。
  - @AfterReturning：返回通知，仅在方法正常返回后触发，可拿到返回值。
  - @AfterThrowing：异常通知，仅在方法抛出异常时触发。

2. 应用内事件机制

- @EventListener：监听并响应通过 ApplicationEventPublisher 发布的自定义事件对象，实现业务模块解耦。
- @TransactionalEventListener：事务绑定事件监听器，默认在发布事件的数据库事务成功提交后（AFTER_COMMIT）才触发执行（例如：确保订单真正落库成功后再发短信或推送 MQ，防止事务回滚但消息已发出）。
  Java

@Aspect@Componentpublic class AuditAspect {

    @Around("@annotation(com.example.demo.AuditLog)")
    public Object logExecutionTime(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.currentTimeMillis();
        Object result = joinPoint.proceed();
        System.out.println(joinPoint.getSignature() + " 耗时: " + (System.currentTimeMillis() - start) + "ms");
        return result;
    }

}@Componentpublic class OrderEventListener {
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public void onOrderCreated(OrderCreatedEvent event) {
// 只有数据库事务提交成功后才会执行这里
}
}
六、 安全权限层（Spring Security）
用于接口级与方法级的身份认证与细粒度权限控制。

- @EnableWebSecurity：启用自定义 Web 安全过滤器链配置。
- @EnableMethodSecurity：启用方法级安全注解支持（Spring Security 6/7 标准，取代了旧版的 @EnableGlobalMethodSecurity）。
- @PreAuthorize：在方法执行前通过 SpEL 表达式校验权限（最常用，支持角色校验与参数归属校验）。
- @PostAuthorize：在方法执行后校验返回值（例如检查返回的数据记录是否属于当前登录用户）。
- @AuthenticationPrincipal：在 Controller 参数中直接注入当前已登录用户的 UserDetails 或 JWT Principal 对象。
  Java

@RestController@RequestMapping("/api/admin")public class AdminController {

    // 只有拥有 ADMIN 角色，或者操作本人数据时才允许调用
    @PreAuthorize("hasRole('ADMIN') or #userId == authentication.principal.id")
    @DeleteMapping("/users/{userId}")
    public void deleteUser(@PathVariable Long userId,
                           @AuthenticationPrincipal CustomUserDetails currentUser) {
        // 执行删除逻辑
    }

}
七、 Spring AI 2.0 工程层（2026 AI 应用开发标配）
随着 Spring AI 2.0 成为企业级 AI 工程标准，以下注解已成为接入大模型 Tool Calling（工具调用）的核心：

- @Tool：标记一个普通 Java 方法为大模型可调用的工具（Function/Tool），通过 description 告诉大模型何时调用该方法，returnDirect 控制是否跳过二次模型总结直接返回结果。
- @ToolParam：描述工具方法的参数含义及是否必填，自动生成供大模型理解的 JSON Schema。
  Java

@Servicepublic class InventoryTools {

    @Tool(description = "查询指定商品 SKU 的实时库存数量")
    public int checkStock(@ToolParam(description = "商品唯一编码，如 SKU-9527") String skuCode) {
        return 42;
    }

}
八、 测试层（Testing 层）
用于编写单元切片测试与完整集成测试。

- @SpringBootTest：启动完整的 Spring Boot 应用上下文进行端到端集成测试。
- @WebMvcTest：Web 层切片测试，只加载 Controller 和过滤器链，不启动数据库和完整容器，启动极快。
- @DataJpaTest：持久层切片测试，只加载 JPA 实体与 Repository，默认使用内存数据库并在每个测试方法后自动回滚。
- @MockitoBean：Spring Boot 3.4+ 及 Spring Boot 4 引入的全新标准注解（正式取代已废弃的 @MockBean），用于在测试上下文中用 Mockito 模拟对象替换真实的 Spring Bean。
- @MockitoSpyBean：取代旧版 @SpyBean，对容器中的真实 Bean 进行部分打桩监控。
  Java

@WebMvcTest(UserController.class)class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean // Spring Boot 4 标准 Mock 注解
    private OrderService orderService;

    @Test
    void shouldReturnUser() throws Exception {
        mockMvc.perform(get("/api/v1/users/1").header("X-Trace-Id", "abc"))
               .andExpect(status().isOk());
    }

}
