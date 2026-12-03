/* ============================================================================
 * 【L1 文件定位】纯原生 fetch() 审核与删除渐进增强脚本（static/js/visitor-actions.js）
 * ----------------------------------------------------------------------------
 * - 职责：拦截带有 `data-async-action="approve" | "delete"` 的表单提交，使用浏览器原生 `fetch()`
 *   携带 Spring Security CSRF 请求头与 `X-Requested-With: fetch` 发起异步 POST 请求，
 *   成功后再用原生 DOM API 原地更新留言状态徽章或平滑移除对应表格行。
 * - 渐进增强（Progressive Enhancement）保障：
 *   HTML 模板中依然保留完整的标准 `<form th:action="..." method="post">`，如果脚本未加载或浏览器禁用 JS，
 *   所有审核与删除操作仍会走服务端传统的 PRG 重定向流程，核心管理能力 100% 不受影响！
 * - 与 sp_svc_admin_vendor 的教学对照：
 *   * Vendor 路线（HTMX）：服务端返回渲染好的单行 HTML 碎片直接覆盖 DOM，前端零 DOM 拼接代码；
 *   * Vanilla 路线（本文件）：前端通过原生 `fetch()` 获取 JSON 并手动修改 DOM，零第三方依赖、完全透明可控。
 * - 上下游引用：
 *   * 依赖 static/js/admin-csrf.js（提供 CSRF 请求头）与 static/js/confirm-dialog.js（提供删除前确认）；
 *   * 对接 VisitorAdminController 与 ResumeAdminController 的 `headers = "X-Requested-With=fetch"` 分支。
 * ============================================================================ */

(function () {
    'use strict';

    /**
     * 在主内容区顶部动态插入一条与服务端 Flash 样式一致的操作反馈横幅。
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
     * 审核通过成功后，原地更新表格行中的状态徽章并移除不再需要的「审核通过」表单。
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
     * 删除成功后，为表格行添加渐隐过渡并在动画结束后从 DOM 树中移除该行。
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

        // 若删除表单声明了二次确认提示，先等待原生 <dialog> 确认结果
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
