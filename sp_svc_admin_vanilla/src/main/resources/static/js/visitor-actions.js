/* ============================================================================
 * 【文件定位】纯原生 fetch() 审核与删除渐进增强脚本（sp_svc_admin_vanilla/src/main/resources/static/js/visitor-actions.js）
 * ----------------------------------------------------------------------------
 * - 所属层级：前端原生 JavaScript 业务交互层。
 * - 【作用与原理】
 *   通过文档级事件委托拦截所有标注了 data-async-action="approve" 或 data-async-action="delete" 的 HTML 表单提交：
 *   1. 若表单同时标注了 data-confirm，先等待 window.FlspConfirm.ask(...) 唤起原生 <dialog> 确认；
 *   2. 确认后禁用当前提交按钮防双击，通过 window.FlspCsrf.buildHeaders(...) 补齐 Spring Security CSRF 令牌、
 *      X-Requested-With: fetch 以及 Accept: application/json 请求头，向 form.action 发出原生 fetch() POST 请求；
 *   3. 收到 200 OK 后，用浏览器原生 DOM API 原地把留言状态徽章切换为「已公开」或为删除行加上淡出动效后移除，并在顶部插入反馈横幅。
 * - 【调用链路】
 *   templates/projects/project-row.html / visitors/visitor-row.html 中的表单提交 ->
 *   本脚本拦截 -> confirm-dialog.js 二次确认 -> admin-csrf.js 拼装 CSRF 请求头 ->
 *   原生 fetch() 命中 ResumeAdminController / VisitorAdminController 带 headers = "X-Requested-With=fetch" 的 JSON 分支 ->
 *   原地更新表格 DOM 并在 #vanilla-alert-region 插入反馈条。
 * - 【数据流向】
 *   渐进增强（Progressive Enhancement）双通道：
 *   * 启用 JS 时：走本脚本的 fetch() + JSON + 局部 DOM 更新，操作无整页闪烁；
 *   * 禁用 JS 时：HTML 中原本的标准 <form th:action="..." method="post"> 依然完整保留并自带隐藏域 _csrf，浏览器自动走传统 PRG 重定向流程，管理功能不受任何影响。
 * - 【对比学习】
 *   对比 sp_svc_admin_vendor（端口 8084）：
 *   Vendor 版采用 HTMX，由服务端重新渲染整行 HTML 碎片返回并替换 DOM；
 *   Vanilla 版（本文件）零外部依赖，服务端只返回轻量 JSON，由本脚本用标准 DOM API 精准更新节点，代码完全可控、便于调试。
 * - 【避坑提醒】
 *   1. 发起 fetch() 时必须设置 credentials: 'same-origin' 并带上 X-Requested-With: fetch 和 CSRF 请求头：
 *      缺少 Cookie 会被重定向去登录页，缺少 CSRF 会收到 403，缺少 X-Requested-With 会落入服务端 302 重定向分支而不是 JSON 分支；
 *   2. 动态插入提示文字时一律使用 textContent 而非 innerHTML，从根源上杜绝 DOM XSS 风险。
 * ============================================================================ */

(function () {
    'use strict';

    // =========================================================================
    // 【分区】一、操作结果反馈横幅与局部 DOM 更新辅助函数
    // =========================================================================

    /**
     * 【作用与原理】在 common/alerts.html 预留的 #vanilla-alert-region 容器顶部插入一条与服务端 Flash 提示样式完全一致的反馈横幅。
     */
    function showFeedbackBanner(type, text) {
        const container = document.getElementById('vanilla-alert-region');
        if (!container) {
            return;
        }
        const banner = document.createElement('div');
        banner.className = 'alert ' + (type === 'error' ? 'alert-error' : 'alert-success');

        const messageSpan = document.createElement('span');
        messageSpan.textContent = text;

        const closeButton = document.createElement('button');
        closeButton.type = 'button';
        closeButton.className = 'alert-close';
        closeButton.setAttribute('data-dismiss-alert', '');
        closeButton.setAttribute('aria-label', '关闭提示');
        closeButton.textContent = '关闭';

        banner.appendChild(messageSpan);
        banner.appendChild(closeButton);
        container.prepend(banner);
    }

    /**
     * 【作用与原理】审核通过请求成功后，定位同行中的 [data-visitor-status] 单元格并替换为绿色「已公开」徽章，同时移除不再需要的「审核通过」表单。
     */
    function applyApprovedDomUpdate(form) {
        const row = form.closest('tr');
        if (row) {
            const statusCell = row.querySelector('[data-visitor-status]');
            if (statusCell) {
                statusCell.textContent = '';
                const badge = document.createElement('span');
                badge.className = 'badge badge-success';
                badge.textContent = '已公开';
                statusCell.appendChild(badge);
            }
        }
        form.remove();
        showFeedbackBanner('success', '留言已通过原生 fetch() 审核并公开展示。');
    }

    /**
     * 【作用与原理】删除请求成功后，为对应表格行加上 .row-removing 触发 200ms 透明淡出，动画结束后把该行从 DOM 中移除。
     */
    function applyDeletedDomUpdate(form) {
        const row = form.closest('tr');
        if (row) {
            row.classList.add('row-removing');
            window.setTimeout(function () {
                row.remove();
            }, 200);
        }
        showFeedbackBanner('success', '记录已通过原生 fetch() 删除。');
    }

    // =========================================================================
    // 【分区】二、文档级 submit 事件委托与原生 fetch() 异步提交主流程
    // =========================================================================
    document.addEventListener('submit', async function (event) {
        const form = event.target;
        if (!(form instanceof HTMLFormElement)) {
            return;
        }
        const actionType = form.getAttribute('data-async-action');
        if (actionType !== 'approve' && actionType !== 'delete') {
            return;
        }

        event.preventDefault();

        // 若删除表单声明了二次确认文案，先等待原生 <dialog> 确认后再发起网络请求
        const confirmMessage = form.getAttribute('data-confirm');
        if (confirmMessage && window.FlspConfirm) {
            const confirmed = await window.FlspConfirm.ask(confirmMessage);
            if (!confirmed) {
                return;
            }
        }

        const submitButton = form.querySelector('button[type="submit"]');
        if (submitButton) {
            submitButton.disabled = true;
        }

        try {
            const headers = window.FlspCsrf
                ? window.FlspCsrf.buildHeaders({
                    'X-Requested-With': 'fetch',
                    'Accept': 'application/json'
                })
                : { 'X-Requested-With': 'fetch', 'Accept': 'application/json' };

            const response = await window.fetch(form.action, {
                method: 'POST',
                headers: headers,
                credentials: 'same-origin'
            });

            if (!response.ok) {
                throw new Error('HTTP ' + response.status);
            }

            if (actionType === 'approve') {
                applyApprovedDomUpdate(form);
            } else {
                applyDeletedDomUpdate(form);
            }
        } catch (error) {
            showFeedbackBanner('error', '操作未能完成，请确认下游微服务在线后重试（' + error.message + '）。');
            if (submitButton) {
                submitButton.disabled = false;
            }
        }
    });
})();
