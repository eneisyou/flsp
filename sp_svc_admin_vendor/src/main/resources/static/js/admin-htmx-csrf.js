/* ============================================================================
 * 【L1 文件定位】HTMX + Spring Security 7 CSRF 令牌自动注入脚本（static/js/admin-htmx-csrf.js）
 * ----------------------------------------------------------------------------
 * - 职责：监听 HTMX 在发送每一次 HTTP 请求前派发的 `htmx:configRequest` 生命周期事件，
 *   自动从页面 `<head>` 中的 `<meta name="_csrf">` 与 `<meta name="_csrf_header">` 读取
 *   Spring Security 7 签发的 CSRF 令牌，并附加到 HTMX 请求头中。
 * - 为什么需要本脚本？
 *   传统 HTML `<form th:action="...">` 由 Thymeleaf 自动生成隐藏域 `_csrf`；
 *   但当按钮或容器直接通过 `hx-post` / `hx-delete` 发起异步局部请求时，可能不包含隐藏表单域。
 *   在全局事件监听处统一注入 CSRF 请求头后，全站所有 HTMX 写操作都能自动通过 Spring Security 7 防线，
 *   既无需在每个元素上重复拼接 hx-headers，也绝不需要为了图省事而关闭服务端 CSRF 保护！
 * - 上下游引用：
 *   * 读取 templates/common/head.html 渲染的 `<meta name="_csrf">` 与 `<meta name="_csrf_header">`；
 *   * 配合 templates/visitors/visitor-row.html 与 templates/projects/project-row.html 中的 `hx-post` 请求工作。
 * ============================================================================ */

(function () {
    'use strict';

    document.addEventListener('htmx:configRequest', function (event) {
        const csrfTokenMeta = document.querySelector('meta[name="_csrf"]');
        const csrfHeaderMeta = document.querySelector('meta[name="_csrf_header"]');

        if (!csrfTokenMeta || !csrfHeaderMeta) {
            return;
        }

        const token = csrfTokenMeta.getAttribute('content');
        const headerName = csrfHeaderMeta.getAttribute('content');

        // 仅在元数据完整且存在有效令牌时写入对应 Spring Security CSRF 请求头（默认 X-CSRF-TOKEN）
        if (token && headerName) {
            event.detail.headers[headerName] = token;
        }
    });
})();
