/* ============================================================================
 * 【文件定位】HTMX + Spring Security 7 CSRF 令牌自动注入脚本（static/js/admin-htmx-csrf.js）
 * ----------------------------------------------------------------------------
 * - 所属层级：前端静态脚本层（桥接 HTMX 异步请求与 Spring Security 7 CSRF 校验）。
 * - 【作用与原理】
 *   监听 HTMX 在发出每一次异步 HTTP 请求前触发的 htmx:configRequest 事件，
 *   自动读取页面 <head> 里的 <meta name="_csrf"> 与 <meta name="_csrf_header">，
 *   把 Spring Security 7 签发的 CSRF 令牌写入对应请求头（默认为 X-CSRF-TOKEN）。
 * - 【调用链路】
 *   1. templates/common/head.html 在服务端渲染时输出 <meta name="_csrf"> 和 <meta name="_csrf_header">，并加载本脚本；
 *   2. 管理员点击 templates/visitors/visitor-row.html 或 templates/projects/project-row.html 中的 hx-post 操作；
 *   3. HTMX 发出请求前先派发 htmx:configRequest 事件，本脚本自动补齐请求头，使请求顺利通过 AdminSecurityConfig 的 CSRF 校验。
 * - 【避坑提醒】
 *   普通 HTML 表单靠 Thymeleaf 的 th:action 自动生成隐藏字段 _csrf；而直接写在按钮或非标准容器上的 hx-post / hx-delete
 *   异步请求往往不带这个隐藏字段。如果不在全局统一写入 CSRF 请求头（或手动在每个标签上重复写 hx-headers），
 *   Spring Security 7 会直接返回 403 Forbidden——千万不要为了图省事在后端关闭 CSRF 防护！
 * - 【规则级别】[工程规范] 所有基于 Cookie + Session 登录态的后台异步写请求都必须携带 CSRF 令牌。
 * ============================================================================ */

(function () {
    'use strict';

    /* 【分区】全局监听 HTMX 请求组装事件并自动补齐 CSRF 请求头 */
    document.addEventListener('htmx:configRequest', function (event) {
        const csrfTokenMeta = document.querySelector('meta[name="_csrf"]');
        const csrfHeaderMeta = document.querySelector('meta[name="_csrf_header"]');

        if (!csrfTokenMeta || !csrfHeaderMeta) {
            return;
        }

        const token = csrfTokenMeta.getAttribute('content');
        const headerName = csrfHeaderMeta.getAttribute('content');

        // 仅在两个 meta 标签都读取到有效值时写入请求头，避免写入空字符串或 undefined
        if (token && headerName) {
            event.detail.headers[headerName] = token;
        }
    });
})();
