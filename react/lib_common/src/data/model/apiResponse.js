/**
 * 【文件定位】后端统一外层响应信封模型与解包函数（react/lib_common/src/data/model/apiResponse.js）
 *
 * - 所属层级：前端第 1 层 Data -> 数据模型（`data/model/`）。
 * - 【作用与原理】
 *   后端模块化单体（`spring/app_mybatis` / `spring/app_jpa`）返回的全部公开 REST JSON
 *   都包裹在统一外层信封结构中：`{ code, message, data, trace_id, timestamp }`。
 *   本文件通过 JSDoc 泛型 `@template T` 描述该外层信封，并提供零反射的 `parseApiResponse`
 *   解包函数，把蛇形键 `trace_id` 转为前端驼峰字段 `traceId` 并交由调用方提供的 `mapData` 解析内层载荷。
 * - 【多对多关联文件】
 *   * 对应后端契约：`spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/ApiResponse.java`。
 *   * 调用方：`react/lib_common/src/data/client/jaxpApiClient.js`。
 */

/**
 * 后端统一外层响应信封的不可变前端结构。
 *
 * @template T
 * @typedef {Object} ApiResponse
 * @property {number} code - 业务状态码（`200` 表示成功，其余对应后端 `ErrorCode`）。
 * @property {string} message - 结果说明文字（成功通常为 `'OK'`，失败为中文错误原因）。
 * @property {T | null} data - 内层强类型业务载荷（报错或无返回体接口为 `null`）。
 * @property {string | null} traceId - 后端链路追踪号（映射自 JSON 键 `trace_id`）。
 * @property {string | null} timestamp - 后端 UTC 响应时间 ISO-8601 字符串。
 * @property {boolean} isSuccess - 语义化成功标识（当且仅当 `code === 200` 时为 `true`）。
 */

/**
 * 将后端返回的原始 JSON 对象解析为规范化的 `ApiResponse<T>` 不可变对象。
 *
 * @template T
 * @param {unknown} raw - `fetch` 调用 `response.json()` 得到的未知类型原始值。
 * @param {(rawData: unknown) => T} mapData - 调用方传入的内层载荷转换函数，把 `raw.data` 转换为具体类型 `T`。
 * @returns {ApiResponse<T>} 解包并冻结后的 `ApiResponse<T>` 对象。
 */
export function parseApiResponse(raw, mapData) {
  // 校验外层响应体必须是普通非空对象，否则提前抛出清晰的格式错误避免深层属性报错。
  if (raw === null || typeof raw !== 'object' || Array.isArray(raw)) {
    throw new Error('后端响应体不是有效的 JSON 对象');
  }
  const record = /** @type {Record<string, unknown>} */ (raw);
  // 提取业务状态码；若字段缺失或类型异常则兜底为 -1，确保后续 isSuccess 判为失败。
  const code = typeof record.code === 'number' ? record.code : -1;
  // 提取说明文案；缺失时兜底为空字符串以防前端拼接字符串出现 undefined。
  const message = typeof record.message === 'string' ? record.message : '';
  // 提取后端链路追踪号（后端 JSON 使用蛇形键 `trace_id`，此处转换为驼峰 `traceId`）。
  const traceId = typeof record.trace_id === 'string' ? record.trace_id : null;
  // 提取后端 UTC 响应时间戳字符串；非字符串时统一规范为 null。
  const timestamp = typeof record.timestamp === 'string' ? record.timestamp : null;
  // 仅当业务成功（code === 200）且 data 不为 null/undefined 时才调用 mapData 转换业务载荷。
  const data =
    code === 200 && record.data !== null && record.data !== undefined ? mapData(record.data) : null;

  // 返回冻结后的不可变外层信封对象，防止上游消费方意外改动字段。
  return Object.freeze({
    code,
    message,
    data,
    traceId,
    timestamp,
    isSuccess: code === 200,
  });
}
