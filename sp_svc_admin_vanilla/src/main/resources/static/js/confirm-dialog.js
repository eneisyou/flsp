// ============================================================================
// 【文件定位】基于 HTML5 原生 <dialog> 的危险操作二次确认拦截器
//   （sp_svc_admin_vanilla/src/main/resources/static/js/confirm-dialog.js）
// ----------------------------------------------------------------------------
// - 所属层级：前端原生 JavaScript 交互组件层（第 2 个执行的脚本，位于 admin-csrf.js 之后、visitor-actions.js 之前）。
// - 【作用与原理】
//   驱动 sp_svc_admin_vanilla/src/main/resources/templates/common/layout.html 底部内嵌的
//   HTML5 原生 <dialog id="flsp-confirm-dialog"> 模态框：
//   1. 将原本依赖事件的弹窗开关封装成返回 Promise<boolean> 的 window.FlspConfirm.ask(message) 方法，
//      方便 async/await 业务脚本按同步阅读顺序等待用户点击「确认删除」或「取消 / ESC」；
//   2. 在 document 级别监听 submit 事件，自动拦截带有 data-confirm 属性（且未标注
//      data-async-action 交给 visitor-actions.js 处理）的普通危险表单，确认后再调用 form.submit() 放行。
// - 【调用链路】
//   * 加载顺序：templates/common/head.html 通过 <script th:src="@{/js/confirm-dialog.js}" defer> 第二个加载；
//   * 异步删除表单：templates/projects/project-row.html 与 templates/visitors/visitor-row.html 提交 ->
//     static/js/visitor-actions.js 调用 await window.FlspConfirm.ask(...) -> 用户确认后发起 fetch()；
//   * 普通同步危险表单：不带 data-async-action 但带 data-confirm 的表单提交 -> 本文件第 2 分区拦截确认。
// - 【对比学习】
//   对比 sp_svc_admin_vendor 使用 Alpine.js 在每个表格行里维护 x-data="{ confirming: false }" 局部确认按钮，
//   本文件直接依托浏览器原生 <dialog>.showModal() 与 Promise，零外部库即自带顶层毛玻璃遮罩、
//   ESC 取消与无障碍焦点陷阱；若在极老浏览器或未挂载弹窗的页面运行，会自动回退到 window.confirm()。
// ============================================================================

// 使用 IIFE 封闭内部变量作用域，只通过冻结的 window.FlspConfirm 对外暴露 ask 方法
(function () {
    // 启用严格模式，避免隐式全局变量等低级失误
    'use strict';

    // =========================================================================
    // 【分区】一、Promise 化的原生 <dialog> 二次确认弹窗调用入口
    // =========================================================================

    // 【作用与原理】打开页面底部的 <dialog id="flsp-confirm-dialog"> 并监听其 close 事件：
    // 点击弹窗内 value="confirm" 按钮时 Promise 解析为 true；点击 value="cancel" 或按 ESC 时解析为 false。
    // 参数 message：来自触发删除表单的 data-confirm 属性文案（由 static/js/visitor-actions.js 或下方
    // submit 委托监听器传入），为空时使用默认确认提示语。
    function ask(message) {
        // 查找 templates/common/layout.html 底部渲染的原生 <dialog> 元素
        const dialog = document.getElementById('flsp-confirm-dialog');
        // 兼容降级：当前页面未渲染弹窗或浏览器不支持原生 showModal() 时，回退为同步 window.confirm()
        if (!dialog || typeof dialog.showModal !== 'function') {
            return Promise.resolve(window.confirm(message || '确定要执行此操作吗？'));
        }

        // 查找弹窗内的 [data-confirm-message] 段落，使用 textContent 安全写入提示文本（防止 XSS 注入）
        const messageEl = dialog.querySelector('[data-confirm-message]');
        if (messageEl) {
            messageEl.textContent = message || '确定要执行此操作吗？';
        }

        // 返回 Promise，在浏览器触发 <dialog> 的 close 事件时完成决议
        // 回调参数 resolve：Promise 构造器注入的状态完成函数，接收布尔值（true=确认，false=取消）
        return new Promise(function (resolve) {
            // 弹窗关闭后的一次性回调：立刻解绑自身监听器，防止重复打开弹窗时监听器累积泄漏
            function handleClose() {
                dialog.removeEventListener('close', handleClose);
                // layout.html 中确认按钮带 value="confirm"，仅当 returnValue 精确等于 'confirm' 时返回 true
                resolve(dialog.returnValue === 'confirm');
            }
            // 注册关闭监听
            dialog.addEventListener('close', handleClose);
            // 打开前显式重置 returnValue 为 'cancel'，确保用户按 ESC 关闭时不会残留上一次的 'confirm'
            dialog.returnValue = 'cancel';
            // 以模态顶层方式打开弹窗（同时激活 components.css 中的 .confirm-dialog::backdrop 毛玻璃遮罩）
            dialog.showModal();
        });
    }

    // 冻结导出命名空间 window.FlspConfirm，供 static/js/visitor-actions.js 安全调用
    window.FlspConfirm = Object.freeze({
        ask: ask
    });

    // =========================================================================
    // 【分区】二、普通同步危险表单（不含 data-async-action）的提交前拦截
    // =========================================================================

    // 在 document 上委托监听表单 submit 事件，为不走 fetch() 的传统危险表单提供统一的原生 <dialog> 确认体验。
    // 回调参数 event：浏览器派发的原生 SubmitEvent 对象，event.target 指向正要提交的 <form> 元素。
    document.addEventListener('submit', function (event) {
        const form = event.target;
        // 非 <form> 元素触发的事件直接忽略
        if (!(form instanceof HTMLFormElement)) {
            return;
        }
        // 1. 带有 data-async-action 的表单由 static/js/visitor-actions.js 全权接管弹窗与 fetch()，这里跳过避免重复弹窗；
        // 2. form.dataset.confirmed === 'true' 表示用户刚刚已经在弹窗里点过确认，直接放行提交。
        if (form.hasAttribute('data-async-action') || form.dataset.confirmed === 'true') {
            return;
        }
        // 读取表单上的 data-confirm 确认提示语，未声明该属性的普通表单（如登录、新建项目）直接放行
        const confirmMessage = form.getAttribute('data-confirm');
        if (!confirmMessage) {
            return;
        }
        // 拦截浏览器默认的同步表单提交，等待管理员在原生 <dialog> 中做出选择
        event.preventDefault();
        // 唤起原生确认框；回调参数 accepted 为布尔值（true 表示点击确认，false 表示取消或按 ESC）
        ask(confirmMessage).then(function (accepted) {
            if (accepted) {
                // 标记已确认并调用原生 form.submit() 完成最终提交（保留隐藏域 _csrf）
                form.dataset.confirmed = 'true';
                form.submit();
            }
        });
    });
})();
