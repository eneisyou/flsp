/* ============================================================================
 * 【L1 文件定位】原生 CSRF 元数据读取工具与可关闭横幅脚本（static/js/admin-csrf.js）
 * ----------------------------------------------------------------------------
 * - 职责：
 *   1) 从页面 `<head>` 中的 `<meta name="_csrf">` 与 `<meta name="_csrf_header">` 读取
 *      Spring Security 7 签发的 CSRF 令牌，并通过全局只读命名空间 `window.FlspCsrf` 供原生 `fetch()` 复用；
 *   2) 为 templates/common/alerts.html 中带 `[data-dismiss-alert]` 的关闭按钮挂上原生点击监听，点击即移除提示条。
 * - 上下游引用：
 *   * 被 templates/common/head.html 优先加载；
 *   * 被 static/js/visitor-actions.js 调用 `window.FlspCsrf.buildHeaders(...)` 自动附加 CSRF 防护请求头。
 * ============================================================================ */

(function () {
    'use strict';

    function getToken() {
        const meta = document.querySelector('meta[name="_csrf"]');
        return meta ? meta.getAttribute('content') : null;
    }

    function getHeaderName() {
        const meta = document.querySelector('meta[name="_csrf_header"]');
        return meta ? meta.getAttribute('content') : 'X-CSRF-TOKEN';
    }

    /**
     * 构造包含 Spring Security CSRF 令牌的标准 fetch 请求头对象。
     */
    function buildHeaders(extraHeaders) {
        const headers = Object.assign({}, extraHeaders || {});
        const token = getToken();
        const headerName = getHeaderName();
        if (token && headerName) {
            headers[headerName] = token;
        }
        return headers;
    }

    window.FlspCsrf = Object.freeze({
        getToken: getToken,
        getHeaderName: getHeaderName,
        buildHeaders: buildHeaders
    });

    // 为所有 Flash 提示横幅挂上原生关闭按钮点击监听（纯 DOM 事件委托，零框架依赖）
    document.addEventListener('click', function (event) {
        const closeBtn = event.target.closest('[data-dismiss-alert]');
        if (!closeBtn) {
            return;
        }
        const alertBox = closeBtn.closest('.alert');
        if (alertBox) {
            alertBox.remove();
        }
    });
})();
