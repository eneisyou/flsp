// ============================================================================
// 【文件定位】纯原生 fetch() 审核与删除渐进增强脚本
//   （sp_svc_admin_vanilla/src/main/resources/static/js/visitor-actions.js）
// ----------------------------------------------------------------------------
// - 所属层级：前端原生 JavaScript 业务交互层（第 3 个执行的脚本，依赖前两个工具脚本）。
// - 【作用与原理】
//   在 document 级别通过 submit 事件委托拦截所有标注了 data-async-action="approve" 或
//   data-async-action="delete" 的 HTML 表单提交（覆盖作品集删除、访客审核与访客删除）：
//   1. 若表单带有 data-confirm 属性，先调用 window.FlspConfirm.ask(...) 唤起原生 <dialog> 确认；
//   2. 确认后立刻禁用触发按钮防止连点重复请求，再通过 window.FlspCsrf.buildHeaders(...) 补齐
//      Spring Security 7 CSRF 令牌、X-Requested-With: fetch 与 Accept: application/json 请求头，
//      向 form.action 发送原生 fetch() POST 请求（带 credentials: 'same-origin' 保持 Session Cookie）；
//   3. 收到 HTTP 2xx 响应后，用原生 DOM API 原地更新表格单元格状态或平滑淡出移除整行，
//      并在 common/alerts.html 预留的 #vanilla-alert-region 容器顶部插入统一风格的反馈横幅。
// - 【调用链路】
//   templates/projects/project-row.html 与 templates/visitors/visitor-row.html 中的 <form> 提交 ->
//   本脚本拦截 -> static/js/confirm-dialog.js 二次确认 -> static/js/admin-csrf.js 组装 CSRF 请求头 ->
//   原生 fetch() 命中 controller/ResumeAdminController.java（deleteProjectFetch）或
//   controller/VisitorAdminController.java（approveMessageFetch / deleteMessageFetch）的 JSON 分支 ->
//   原地更新表格 DOM 并在 #vanilla-alert-region 插入结果提示条。
// - 【数据流向】
//   渐进增强（Progressive Enhancement）双通道：
//   - 浏览器启用 JS 时：走本脚本的 fetch() + JSON + 局部 DOM 更新，操作无整页刷新闪烁；
//   - 浏览器禁用 JS 时：模板里原本的标准 <form th:action="..." method="post"> 依然完整保留并自带
//     Thymeleaf 注入的隐藏域 _csrf，提交后直接命中后端无 fetch 请求头的普通 PRG 302 分支，功能不降级。
// - 【对比学习】
//   对比 sp_svc_admin_vendor（静态装入 sp_app_flsp_mybatis，本模块静态装入 sp_app_flsp_jpa）：
//   Vendor 版借助 HTMX 让服务端重新渲染整行 HTML 碎片回来覆盖 DOM；
//   Vanilla 版（本文件）零外部前端依赖，后端只返回精简 ApiResponse JSON，由本脚本用标准 DOM API 精准更新节点。
// - 【避坑提醒】
//   1. fetch() 必须同时满足三要素：credentials: 'same-origin'（带 Session Cookie）、
//      CSRF 请求头（过 Spring Security 7 防线）、X-Requested-With: fetch（命中后端 @ResponseBody JSON 分支）；
//   2. 动态创建提示横幅与状态徽章时全程使用 textContent 而非 innerHTML，彻底避免 DOM XSS 风险。
// ============================================================================

// 使用 IIFE 包裹私有辅助函数，不污染全局 window 作用域
(function () {
    // 开启严格模式，保证脚本运行更安全规范
    'use strict';

    // =========================================================================
    // 【分区】一、操作结果反馈横幅与局部 DOM 更新辅助函数
    // =========================================================================

    // 【作用与原理】在 templates/common/alerts.html 预留的 #vanilla-alert-region 容器顶部
    // 动态插入一条与服务端 Flash 横幅样式完全一致的可关闭提示条。
    // 参数 type：横幅语义类型字符串，由下方业务流程传入，取值为 'success'（绿色）或 'error'（红色）；
    // 参数 text：要展示给管理员的纯文本结果文案（使用 textContent 写入，不会解析 HTML 标签）。
    function showFeedbackBanner(type, text) {
        // 查找 common/alerts.html 渲染的全局横幅容器
        const container = document.getElementById('vanilla-alert-region');
        if (!container) {
            return;
        }
        // 创建外层横幅 div，按 type 选择 components.css 中的 .alert-error 或 .alert-success
        const banner = document.createElement('div');
        banner.className = 'alert ' + (type === 'error' ? 'alert-error' : 'alert-success');

        // 创建消息文本 span，用 textContent 安全写入防 XSS
        const messageSpan = document.createElement('span');
        messageSpan.textContent = text;

        // 创建关闭按钮，标注 data-dismiss-alert 使其自动受 static/js/admin-csrf.js 文档级 click 委托托管
        const closeButton = document.createElement('button');
        closeButton.type = 'button';
        closeButton.className = 'alert-close';
        closeButton.setAttribute('data-dismiss-alert', '');
        closeButton.setAttribute('aria-label', '关闭提示');
        closeButton.textContent = '关闭';

        // 组装横幅节点并插入到容器最上方，让最新反馈立刻出现在视线焦点
        banner.appendChild(messageSpan);
        banner.appendChild(closeButton);
        container.prepend(banner);
    }

    // 【作用与原理】访客留言异步审核通过（HTTP 200）后，找到同行中的 [data-visitor-status] 单元格
    // 替换为绿色「已公开」徽章，移除已无意义的「审核通过」表单，并展示成功反馈横幅。
    // 参数 form：刚刚提交成功的 <form data-async-action="approve"> 元素（来自 templates/visitors/visitor-row.html）。
    function applyApprovedDomUpdate(form) {
        // 向上定位当前按钮所在的表格行 <tr id="visitor-row-{id}">
        const row = form.closest('tr');
        if (row) {
            // 定位 templates/visitors/visitor-row.html 中标注了 data-visitor-status 的状态列
            const statusCell = row.querySelector('[data-visitor-status]');
            if (statusCell) {
                // 清空原有「待审核」橙色徽章
                statusCell.textContent = '';
                // 创建并插入新的绿色「已公开」徽章（与服务端刷新后的 DOM 结构完全一致）
                const badge = document.createElement('span');
                badge.className = 'badge badge-success';
                badge.textContent = '已公开';
                statusCell.appendChild(badge);
            }
        }
        // 移除当前「审核通过」表单，防止管理员对已公开留言重复点击审核
        form.remove();
        // 在页面顶部插入成功反馈横幅
        showFeedbackBanner('success', '留言已通过原生 fetch() 审核并公开展示。');
    }

    // 【作用与原理】项目或访客留言异步删除（HTTP 200）成功后，给对应 <tr> 加上 .row-removing
    // 触发 components.css 中定义的 200ms 透明淡出过渡，随后从 DOM 彻底移除该行并提示成功。
    // 参数 form：刚刚提交成功的 <form data-async-action="delete"> 元素（来自 project-row.html 或 visitor-row.html）。
    function applyDeletedDomUpdate(form) {
        // 向上定位所属表格行（project-row-{id} 或 visitor-row-{id}）
        const row = form.closest('tr');
        if (row) {
            // 添加 .row-removing 触发 opacity: 0 淡出动效（过渡时长 0.2s 定义在 static/css/components.css）
            row.classList.add('row-removing');
            // 等待 200ms 动画结束后正式移除 DOM 节点，保证 Playwright 断言 hasCount(0) 在视觉完成后通过
            window.setTimeout(function () {
                row.remove();
            }, 200);
        }
        // 在顶部横幅区域提示删除成功
        showFeedbackBanner('success', '记录已通过原生 fetch() 删除。');
    }

    // =========================================================================
    // 【分区】二、文档级 submit 事件委托与原生 fetch() 异步提交主流程
    // =========================================================================

    // 在 document 上委托监听表单 submit 事件，统一接管所有标注 data-async-action 的异步表单。
    // 回调参数 event：浏览器派发的原生 SubmitEvent 对象，event.target 为触发提交的 <form> 元素。
    document.addEventListener('submit', async function (event) {
        const form = event.target;
        // 非 <form> 元素直接返回
        if (!(form instanceof HTMLFormElement)) {
            return;
        }
        // 读取自定义渐进增强动作标识：只处理 'approve'（审核）与 'delete'（删除），其余表单（登录/新建/保存档案/退出）直接放行
        const actionType = form.getAttribute('data-async-action');
        if (actionType !== 'approve' && actionType !== 'delete') {
            return;
        }

        // 阻止浏览器发起整页刷新的同步表单提交，改由下方原生 fetch() 异步完成
        event.preventDefault();

        // 若删除表单带有 data-confirm 属性，先调用 static/js/confirm-dialog.js 唤起原生 <dialog> 二次确认
        const confirmMessage = form.getAttribute('data-confirm');
        if (confirmMessage && window.FlspConfirm) {
            const confirmed = await window.FlspConfirm.ask(confirmMessage);
            // 用户点「取消」或按 ESC 时直接中止流程，不发出任何网络请求
            if (!confirmed) {
                return;
            }
        }

        // 请求发出前先禁用当前提交按钮，避免网络较慢时管理员双击触发重复请求
        const submitButton = form.querySelector('button[type="submit"]');
        if (submitButton) {
            submitButton.disabled = true;
        }

        try {
            // 通过 static/js/admin-csrf.js 拼装包含 CSRF 令牌、X-Requested-With: fetch 与 Accept: application/json 的请求头
            const headers = window.FlspCsrf
                ? window.FlspCsrf.buildHeaders({
                    'X-Requested-With': 'fetch',
                    'Accept': 'application/json'
                })
                : { 'X-Requested-With': 'fetch', 'Accept': 'application/json' };

            // 向标准表单的 form.action 发送同源 POST 请求（credentials: 'same-origin' 保证自动带上管理台 Session Cookie）
            const response = await window.fetch(form.action, {
                method: 'POST',
                headers: headers,
                credentials: 'same-origin'
            });

            // 原生 fetch() 对 4xx/5xx（如 403 CSRF 失败、502 后端写库异常）不会自动 reject，需手动检查 response.ok
            if (!response.ok) {
                throw new Error('HTTP ' + response.status);
            }

            // 按操作类型执行对应的原地 DOM 更新
            if (actionType === 'approve') {
                applyApprovedDomUpdate(form);
            } else {
                applyDeletedDomUpdate(form);
            }
        } catch (error) {
            // 网络断开或后端返回非 2xx 时在顶部展示红色错误横幅，并恢复按钮可点击状态以便管理员重试
            showFeedbackBanner('error', '操作未能完成，请确认后端模块与数据库连接正常后重试（' + error.message + '）。');
            if (submitButton) {
                submitButton.disabled = false;
            }
        }
    });
})();
