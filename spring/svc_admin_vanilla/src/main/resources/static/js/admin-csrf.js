/**
 * 【文件定位】原生 CSRF 元数据读取工具与可关闭横幅脚本
 *   （spring/svc_admin_vanilla/src/main/resources/static/js/admin-csrf.js）
 *
 * - 所属层级：前端原生 JavaScript 基础工具层（第 1 个执行的脚本）。
 * - 【作用与原理】
 *   不依赖任何外部库，完成全站两项基础设施能力：
 *   1. 从 `<head>` 的 `<meta name="_csrf">` 与 `<meta name="_csrf_header">` 标签中读取
 *      Spring Security 7 签发的 CSRF 令牌值与请求头名，并通过冻结的全局对象
 *      `window.JaxpCsrf` 暴露 `getToken` / `getHeaderName` / `buildHeaders` 三个方法，
 *      供后续脚本为原生 `fetch()` 写请求统一补齐 CSRF 请求头；
 *   2. 在 `document` 级别通过事件委托监听所有带 `[data-dismiss-alert]` 属性的按钮点击事件，
 *      点击后移除它所在的 `.alert` 提示横幅（同时兼容服务端 Flash 渲染出来的横幅和
 *      `visitor-actions.js` 在 `fetch()` 完成后动态插入的新横幅）。
 * - 【调用链路】
 *   * 加载顺序：`spring/svc_admin_vanilla/src/main/resources/templates/common/head.html`
 *     通过 `<script th:src="@{/js/admin-csrf.js}" defer>` 最先加载本文件；
 *   * 下游消费：`spring/svc_admin_vanilla/src/main/resources/static/js/visitor-actions.js`
 *     在发起 POST `fetch()` 前调用 `window.JaxpCsrf.buildHeaders(...)`；
 *   * 模板配合：`spring/svc_admin_vanilla/src/main/resources/templates/common/alerts.html`
 *     在关闭按钮上声明 `data-dismiss-alert`，由本文件第 2 分区事件委托响应。
 * - 【数据流向】
 *   Spring Security 7 签发 `_csrf` 对象 -> Thymeleaf 在 `templates/common/head.html`
 *   输出 `<meta name="_csrf">` 与 `<meta name="_csrf_header">` -> 本文件读取并组装请求头 ->
 *   `visitor-actions.js` 带入 `fetch()` 请求头 -> 后端 `AdminSecurityConfig` 过滤链校验通过。
 * - 【避坑提醒】
 *   浏览器原生 `fetch()` 发送 POST 请求时不会自动读取 HTML 表单里的隐藏字段 `_csrf`；
 *   若未把 `<meta name="_csrf">` 写入对应的请求头（默认 `X-CSRF-TOKEN`），后端 Spring Security 7
 *   会直接拦截该写请求并返回 HTTP 403 Forbidden。
 */

// 使用立即执行函数（IIFE）包裹全部代码，避免局部辅助函数泄漏到全局 window 命名空间
(function () {
    // 开启 ECMAScript 严格模式，提前拦截未声明变量赋值等静默错误
    'use strict';

    // =========================================================================
    // 【分区】一、从 <meta> 标签读取 Spring Security 7 CSRF 令牌并组装请求头
    // =========================================================================

    /**
     * 【作用与原理】从当前文档 `<head>` 中查找由 `templates/common/head.html` 输出的
     * `<meta name="_csrf">` 标签，返回令牌字符串；若页面未输出该标签则返回 `null`。
     *
     * @returns {string | null} 当前页面的 CSRF 令牌值，缺失时返回 `null`。
     */
    function getToken() {
        const meta = document.querySelector('meta[name="_csrf"]');
        return meta ? meta.getAttribute('content') : null;
    }

    /**
     * 【作用与原理】读取 `<meta name="_csrf_header">` 指定的 HTTP 请求头名；
     * 若未找到标签则兜底使用 Spring Security 默认请求头名 `'X-CSRF-TOKEN'`。
     *
     * @returns {string} HTTP CSRF 请求头名称。
     */
    function getHeaderName() {
        const meta = document.querySelector('meta[name="_csrf_header"]');
        return meta ? meta.getAttribute('content') : 'X-CSRF-TOKEN';
    }

    /**
     * 【作用与原理】浅拷贝调用方传入的附加请求头，并自动把当前页面的 CSRF 令牌写入对应请求头字段，
     * 返回一个新的普通对象供原生 `fetch(url, { headers })` 直接使用（不修改调用方原对象）。
     *
     * @param {Record<string, string> | null | undefined} extraHeaders - 来自调用方（例如 `static/js/visitor-actions.js`）的附加 HTTP 请求头键值对象，可省略或传 `null`/`undefined`。
     * @returns {Record<string, string>} 已补齐 CSRF 请求头的浅拷贝请求头对象。
     */
    function buildHeaders(extraHeaders) {
        // 先克隆调用方传入的请求头对象，避免产生副作用改写调用方原始字面量
        const headers = Object.assign({}, extraHeaders || {});
        // 读取当前页面最新的 CSRF 令牌值与请求头名称
        const token = getToken();
        const headerName = getHeaderName();
        // 两者均存在时把令牌写入目标请求头（默认 headers['X-CSRF-TOKEN'] = token）
        if (token && headerName) {
            headers[headerName] = token;
        }
        // 返回包含 CSRF 请求头的新对象
        return headers;
    }

    // 通过 Object.freeze 冻结公开 API 挂载到 window.JaxpCsrf，防止其他脚本意外覆盖或篡改 CSRF 工具
    window.JaxpCsrf = Object.freeze({
        getToken: getToken,
        getHeaderName: getHeaderName,
        buildHeaders: buildHeaders
    });

    // =========================================================================
    // 【分区】二、Flash 提示横幅关闭按钮的文档级原生事件委托
    // =========================================================================

    // 在 document 上统一监听 click 事件：使用事件委托而不是启动时逐个绑定，
    // 这样后续由 visitor-actions.js 动态插入 #vanilla-alert-region 的新横幅也天然可点击关闭。
    // 回调参数 event：浏览器派发的原生 MouseEvent 点击事件对象，event.target 为实际被点击的最内层节点。
    document.addEventListener('click', function (event) {
        // 向上查找最近的带 [data-dismiss-alert] 属性元素（来自 common/alerts.html 或 visitor-actions.js）
        const closeBtn = event.target.closest('[data-dismiss-alert]');
        // 点击位置不在任何横幅关闭按钮内时直接返回
        if (!closeBtn) {
            return;
        }
        // 向上找到该关闭按钮所属的整条 .alert 横幅容器并直接从 DOM 移除
        const alertBox = closeBtn.closest('.alert');
        if (alertBox) {
            alertBox.remove();
        }
    });
})();
