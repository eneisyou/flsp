/**
 * 【文件定位】前端统一接口异常类（react/lib_common/src/data/model/apiException.js）
 *
 * - 所属层级：前端第 1 层 Data -> 数据模型与异常（`data/model/`）。
 * - 【作用与原理】
 *   当后端模块化单体返回业务错误（400 参数校验失败、404 资源不存在、409 乐观锁冲突、429 限流、500 服务异常），
 *   或者浏览器本身遇到断网、请求超时、响应体非 JSON、字段解析失败时，
 *   全部由 `react/lib_common/src/data/client/jaxpApiClient.js` 统一翻译并抛出本类 `ApiException`。
 *   这样上层仓储、领域用例与 React 状态管理层只需要面向这一种强类型异常编程，
 *   不需要分散地判断 `TypeError`、`DOMException` 或原始 HTTP 响应结构。
 * - 【对比学习】
 *   字段设计与后端 `spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/BusinessException.java`
 *   及 `ErrorCode.java` 严格一一对齐：错误码 `code`、中文说明 `message`、链路追踪号 `traceId`、HTTP 状态码 `statusCode`。
 * - 【规则级别】《工程规范》 业务代码应捕获可预期的外部通信异常并转为可读提示或离线降级，禁止吞掉异常后静默白屏。
 */

/**
 * 前端统一接口异常对象，封装业务错误码、可读中文提示、后端追踪号与 HTTP 状态码。
 *
 * @augments {Error}
 */
export class ApiException extends Error {
  /**
   * 创建一个不可变字段的接口异常实例（通过 `Object.freeze` 锁死对象属性，防止上层误改错误信息）。
   *
   * @param {Object} params - 构造异常实例的参数对象。
   * @param {number} params.code - 业务错误码（对齐后端 `ErrorCode`：400/404/409/429/500；本地断网或解析失败固定传 `-1`）。
   * @param {string} params.message - 可直接展示给访客或管理员的中文错误说明文案。
   * @param {string | null} [params.traceId=null] - 可选的后端请求链路追踪号（来自响应 JSON 的 `trace_id` 字段），便于前后端联调日志定位。
   * @param {number | null} [params.statusCode=null] - 可选的原始 HTTP 协议状态码（断网或超时未收到服务端响应时为 `null`）。
   */
  constructor({ code, message, traceId = null, statusCode = null }) {
    // 调用原生 Error 构造器写入 message 并自动生成调用栈（stack）。
    super(message);
    // 显式修正异常名称为 ApiException，便于日志与调试面板一眼区分普通 JS 运行时错误。
    this.name = 'ApiException';
    /**
     * 业务错误码（例如 400、404、409、429、500；本地网络中断或 JSON 解析失败为 `-1`）。
     *
     * @type {number}
     */
    this.code = code;
    /**
     * 后端生成的请求链路追踪编号（来自 JSON `trace_id`）；未收到服务端响应时为 `null`。
     *
     * @type {string | null}
     */
    this.traceId = traceId;
    /**
     * 原始 HTTP 协议状态码；未收到服务端响应（如断网或超时）时为 `null`。
     *
     * @type {number | null}
     */
    this.statusCode = statusCode;
    // 冻结当前实例自身字段，确保异常对象在向上层传递过程中不会被意外修改。
    Object.freeze(this);
  }

  /**
   * 将业务错误码与说明文字拼装成 `"[错误码] 说明文字"` 的统一界面展示文案。
   *
   * @returns {string} 格式化后的用户友好错误提示字符串。
   */
  toUserFriendlyMessage() {
    return `[${this.code}] ${this.message}`;
  }

  /**
   * 仅用于单元测试的确定性 HTTP 500 模拟异常工厂，避免在多份测试文件里重复手写相同字段。
   *
   * @param {string} [traceId='trace-mock-500'] - 自定义测试追踪号，未传时默认使用 `'trace-mock-500'`。
   * @returns {ApiException} 固定错误码为 500、状态码为 500 的 `ApiException` 实例。
   */
  static mockServerError(traceId = 'trace-mock-500') {
    return new ApiException({
      code: 500,
      message: 'Mock internal server error',
      traceId,
      statusCode: 500,
    });
  }
}
