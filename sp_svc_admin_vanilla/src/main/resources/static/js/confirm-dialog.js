/* ============================================================================
 * 【L1 文件定位】纯原生二次确认拦截器（static/js/confirm-dialog.js）
 * ----------------------------------------------------------------------------
 * - 职责：使用 HTML5 原生 `<dialog id="flsp-confirm-dialog">` 实现深色主题二次确认弹窗，
 *   对外暴露 `window.FlspConfirm.ask(message)`，并自动拦截所有带 `data-confirm` 属性且未交由
 *   `visitor-actions.js` 接管的普通危险表单提交。
 * - 设计取舍（对比 sp_svc_admin_vendor 的 Alpine.js 行内确认态）：
 *   不需要引入任何前端框架，直接依靠现代浏览器内置的 `<dialog>.showModal()` 与 Promise，
 *   就能获得带遮罩层、ESC 键取消与焦点管理的无障碍确认对话框；若页面中不存在 `<dialog>`，自动优雅回退到 `window.confirm`。
 * - 上下游引用：
 *   * 驱动 templates/common/layout.html 中的 `<dialog id="flsp-confirm-dialog">`；
 *   * 被 static/js/visitor-actions.js 调用以在原生 `fetch()` 删除前执行确认拦截。
 * ============================================================================ */

(function () {
    'use strict';

    /**
     * 弹出二次确认对话框，返回 Promise<boolean>（点击确认解析为 true，取消或按 ESC 解析为 false）。
     */
    function ask(message) {
        const dialog = document.getElementById('flsp-confirm-dialog');
        if (!dialog || typeof dialog.showModal !== 'function') {
            return Promise.resolve(window.confirm(message || '确定要执行此操作吗？'));
        }

        const messageEl = dialog.querySelector('[data-confirm-message]');
        if (messageEl) {
            messageEl.textContent = message || '确定要执行此操作吗？';
        }

        return new Promise(function (resolve) {
            function handleClose() {
                dialog.removeEventListener('close', handleClose);
                resolve(dialog.returnValue === 'confirm');
            }
            dialog.addEventListener('close', handleClose);
            dialog.returnValue = 'cancel';
            dialog.showModal();
        });
    }

    window.FlspConfirm = Object.freeze({
        ask: ask
    });

    // 自动拦截普通带 data-confirm 的表单提交（带有 data-async-action 的表单由 visitor-actions.js 统一接管）
    document.addEventListener('submit', function (event) {
        const form = event.target;
        if (!(form instanceof HTMLFormElement)) {
            return;
        }
        if (form.hasAttribute('data-async-action') || form.dataset.confirmed === 'true') {
            return;
        }
        const confirmMessage = form.getAttribute('data-confirm');
        if (!confirmMessage) {
            return;
        }
        event.preventDefault();
        ask(confirmMessage).then(function (accepted) {
            if (accepted) {
                form.dataset.confirmed = 'true';
                form.submit();
            }
        });
    });
})();
