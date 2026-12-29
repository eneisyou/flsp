// ============================================================================
// 【文件定位】HTMX + Spring Security 7 CSRF 令牌自动注入脚本（sp_svc_admin_vendor/src/main/resources/static/js/admin-htmx-csrf.js）
// ----------------------------------------------------------------------------
// - 所属层级：前端静态脚本层（连接 HTMX 异步局部请求与 Spring Security 7 默认 CSRF 校验）。
// - 【作用与原理】
//   全局监听 HTMX 在每次发出 XHR 异步请求前派发的 htmx:configRequest 事件，
//   从页面 <head> 读取服务端渲染出的 <meta name="_csrf">（令牌值）与 <meta name="_csrf_header">（请求头名，默认 X-CSRF-TOKEN），
//   自动将其写入 event.detail.headers，从而在保留后端完整 CSRF 防护的前提下让全部 hx-post 操作一次通过校验。
// - 【多对多关联文件】
//   * 令牌元数据输出与本脚本加载处：sp_svc_admin_vendor/src/main/resources/templates/common/head.html
//   * 触发 HTMX 写请求的页面碎片：
//     - sp_svc_admin_vendor/src/main/resources/templates/projects/project-row.html（hx-post 删除项目）
//     - sp_svc_admin_vendor/src/main/resources/templates/visitors/visitor-row.html（hx-post 审核/删除留言）
//   * 后端校验拦截方：sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/config/AdminSecurityConfig.java
//   * 对照组脚本：sp_svc_admin_vanilla/src/main/resources/static/js/admin-csrf.js（为原生 fetch() 读取同一对 <meta>）
// - 【避坑提醒】
//   普通 HTML 表单靠 Thymeleaf th:action 自动生成隐藏域 <input name="_csrf">；
//   但如果把 hx-post 写在非标准表单或按钮上就不会自动带上隐藏域，缺令牌会被 Spring Security 7 直接拦截返回 403 Forbidden。
//   统一在请求头注入 CSRF 令牌是 Spring Security + HTMX 组合的标准做法，绝不要在后端关闭 CSRF。
// ============================================================================

// 使用立即执行函数表达式（IIFE）隔离作用域，避免向全局 window 对象泄漏临时变量
(function () {
    // 开启 ES 严格模式，提前暴露未声明变量赋值等隐蔽语法错误
    'use strict';

    // 【分区】全局监听 HTMX 请求组装事件并自动补齐 CSRF 请求头
    // 作用：HTMX 每次即将发送异步请求（含 hx-post、hx-delete 等）时都会在 document 冒泡派发 htmx:configRequest 事件
    document.addEventListener('htmx:configRequest', function (
        // 参数含义：HTMX 派发的 CustomEvent，其中 event.detail.headers 为即将随 XHR 发出的 HTTP 请求头字典
        event
    ) {
        // 从当前文档 <head> 查找 templates/common/head.html 渲染出的 CSRF 令牌与请求头名元数据节点
        const csrfTokenMeta = document.querySelector('meta[name="_csrf"]');
        const csrfHeaderMeta = document.querySelector('meta[name="_csrf_header"]');

        // 若当前页面未输出 CSRF 元数据（例如异常页或非认证模板），直接返回不做处理
        if (!csrfTokenMeta || !csrfHeaderMeta) {
            return;
        }

        // 读取令牌字符串与请求头名称（Spring Security 7 默认 headerName 为 "X-CSRF-TOKEN"）
        const token = csrfTokenMeta.getAttribute('content');
        const headerName = csrfHeaderMeta.getAttribute('content');

        // 仅当令牌值与请求头名均非空时写入即将发出的 HTMX 请求头，防止写入空串或无效头名
        if (token && headerName) {
            event.detail.headers[headerName] = token;
        }
    });
})();
