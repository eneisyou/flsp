/* ============================================================================
 * 【文件定位】原生 CSRF 元数据读取工具与可关闭横幅脚本（sp_svc_admin_vanilla/src/main/resources/static/js/admin-csrf.js）
 * ----------------------------------------------------------------------------
 * - 所属层级：前端原生 JavaScript 基础工具层。
 * - 【作用与原理】
 *   完成两项全站基础工作：
 *   1. 从页面 <head> 的 <meta name="_csrf"> 与 <meta name="_csrf_header"> 标签读取 Spring Security 7 签发的 CSRF 令牌及请求头名称，
 *      并通过只读命名空间 window.FlspCsrf 暴露给后续脚本复用，自动为原生 fetch() 请求补齐 CSRF 请求头；
 *   2. 通过文档级事件委托监听带 [data-dismiss-alert] 属性的按钮点击事件，点击后直接移除所在的 .alert 提示横幅（同时兼容服务端渲染横幅和 fetch() 动态插入的横幅）。
 * - 【调用链路】
 *   templates/common/head.html 通过 <script defer> 最先加载本文件 ->
 *   templates/common/alerts.html 与 static/js/visitor-actions.js 依赖本文件提供的关闭横幅能力和 window.FlspCsrf.buildHeaders(...)。
 * - 【数据流向】
 *   Spring Security 7 签发 _csrf 对象 -> Thymeleaf 在 common/head.html 渲染 <meta> 标签 ->
 *   本脚本读取令牌 -> visitor-actions.js 在发起 POST fetch() 时把令牌放进 HTTP 请求头 -> Spring Security 校验通过。
 * - 【避坑提醒】
 *   使用 fetch() 发送 POST/PUT/PATCH/DELETE 时，浏览器不会像普通 HTML 表单那样自动附带隐藏域 _csrf；
 *   如果不通过本工具把 <meta name="_csrf"> 写入对应请求头（默认 X-CSRF-TOKEN），请求会被 Spring Security 7 直接拦截并返回 403 Forbidden。
 * ============================================================================ */

(function () {
    'use strict';

    // =========================================================================
    // 【分区】一、从 <meta> 标签读取 Spring Security 7 CSRF 令牌并组装请求头
    // =========================================================================

    function getToken() {
        const meta = document.querySelector('meta[name="_csrf"]');
        return meta ? meta.getAttribute('content') : null;
    }

    function getHeaderName() {
        const meta = document.querySelector('meta[name="_csrf_header"]');
        return meta ? meta.getAttribute('content') : 'X-CSRF-TOKEN';
    }

    /**
     * 【作用与原理】复制调用方传入的附加请求头，并自动把当前页面的 CSRF 令牌写入对应的请求头字段中。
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

    // 冻结导出对象，防止其他脚本意外改写 CSRF 读取工具
    window.FlspCsrf = Object.freeze({
        getToken: getToken,
        getHeaderName: getHeaderName,
        buildHeaders: buildHeaders
    });

    // =========================================================================
    // 【分区】二、Flash 提示横幅关闭按钮的文档级原生事件委托
    // =========================================================================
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
