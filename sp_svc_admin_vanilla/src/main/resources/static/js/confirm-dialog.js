/* ============================================================================
 * 【文件定位】基于 HTML5 原生 <dialog> 的危险操作二次确认拦截器（sp_svc_admin_vanilla/src/main/resources/static/js/confirm-dialog.js）
 * ----------------------------------------------------------------------------
 * - 所属层级：前端原生 JavaScript 交互组件层。
 * - 【作用与原理】
 *   驱动 templates/common/layout.html 中内置的 HTML5 原生 <dialog id="flsp-confirm-dialog"> 元素，
 *   把原本同步阻塞的确认交互封装为返回 Promise<boolean> 的 window.FlspConfirm.ask(message) 方法；
 *   同时监听整页 submit 事件，自动拦截带有 data-confirm 属性（且未交由 visitor-actions.js 异步处理）的普通危险表单提交。
 * - 【调用链路】
 *   <ul>
 *     <li>异步表单：templates/projects/project-row.html 与 visitors/visitor-row.html 提交 -> static/js/visitor-actions.js 调用 window.FlspConfirm.ask(...) -> 用户确认后发起 fetch()；</li>
 *     <li>普通表单：带有 data-confirm 但不带 data-async-action 的表单提交 -> 本脚本拦截默认提交 -> 用户确认后通过 form.submit() 放行。</li>
 *   </ul>
 * - 【对比学习】
 *   对比 sp_svc_admin_vendor 使用 Alpine.js 在每一行里维护局部确认展开状态，
 *   本文件借助现代浏览器原生 <dialog>.showModal() 与 Promise，零外部依赖即可自带毛玻璃遮罩、ESC 键取消和键盘焦点管理；
 *   如果遇到极老旧浏览器或未渲染弹窗的页面，会自动回退到浏览器原生 window.confirm()。
 * ============================================================================ */

(function () {
    'use strict';

    // =========================================================================
    // 【分区】一、Promise 化的原生 <dialog> 二次确认弹窗调用入口
    // =========================================================================

    /**
     * 【作用与原理】打开页面底部的原生 <dialog> 并等待关闭事件，点击确认按钮解析为 true，点击取消或按 ESC 键解析为 false。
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
            // 先重置 returnValue 为 cancel，确保用户直接按 ESC 关闭弹窗时不会误判为确认
            dialog.returnValue = 'cancel';
            dialog.showModal();
        });
    }

    window.FlspConfirm = Object.freeze({
        ask: ask
    });

    // =========================================================================
    // 【分区】二、普通同步危险表单（不含 data-async-action）的提交前拦截
    // =========================================================================
    document.addEventListener('submit', function (event) {
        const form = event.target;
        if (!(form instanceof HTMLFormElement)) {
            return;
        }
        // 带有 data-async-action 的表单由 visitor-actions.js 统一接管确认和 fetch()，这里直接跳过避免弹窗两次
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
