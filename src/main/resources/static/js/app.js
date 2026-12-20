/* 会议预约与会务平台前端
 * 原生 HTML/CSS/JavaScript + Fetch 调用 Spring Boot REST 接口，零构建，由 Spring Boot static 托管。
 * 界面：顶部导航 + 会议日历首页 + 简洁表格；区别于普通后台模板的侧边栏布局。 */
const BASE = '/api';

const STATUS_MEETING = ['待审批', '已通过', '已驳回', '已取消', '已结束'];
const STATUS_ROOM = ['可用', '维护中', '停用'];
const STATUS_ATTEND = ['待确认', '已确认', '已拒绝'];
const TYPE_MEETING = ['全体会议', '部门会议', '项目会议', '培训', '客户接待'];
const ROLES = ['管理员', '部门管理员', '普通工作人员'];

/* 自动字段：会议状态由服务端审批流转，新增时不提交；参会状态默认为待确认。 */
const AUTO_RULES = {
    meetings: {
        meetingStatus: { initOnAdd: '待审批', tip: '会议状态由审批流程决定，新增时自动置为「待审批」' }
    },
    participants: {
        attendStatus: { initOnAdd: '待确认', tip: '参会状态初始为「待确认」，由参会人确认或签到更新' }
    }
};

/* 配置驱动的业务模块 */
const MODULES = {
    meetings: {
        title: '会议预约', desc: '发起会议，服务端校验容量与会议室时间冲突', path: '/meetings', pk: 'meetingId',
        cols: [['meetingId', '编号'], ['title', '会议主题'], ['meetingType', '类型'], ['roomId', '会议室'],
               ['organizerId', '发起人'], ['startTime', '开始时间'], ['endTime', '结束时间'],
               ['expectNum', '人数'], ['meetingStatus', '状态']],
        fields: [['title', '会议主题', 'text'], ['meetingType', '会议类型', 'select', TYPE_MEETING],
                 ['roomId', '会议室ID', 'number'],
                 ['startTime', '开始时间', 'datetime-local'], ['endTime', '结束时间', 'datetime-local'],
                 ['expectNum', '预计人数', 'number'], ['remark', '备注', 'textarea']],
        filters: [['status', '会议状态', 'select', STATUS_MEETING], ['type', '会议类型', 'select', TYPE_MEETING]],
        actions: [['通过', 'approve', 'primary', '确认通过该会议预约？通过后自动发送会议通知'],
                  ['驳回', 'reject', 'danger', '确认驳回该会议预约？'],
                  ['结束', 'finish', 'primary', '确认结束该会议？结束后可归档纪要并收集反馈'],
                  ['取消', 'cancel', 'danger', '确认取消该会议？取消后将通知参会人员']]
    },
    approvals: {
        title: '审批记录', desc: '会议审批流转记录，谁在何时作出何种结论', path: '/approvals', pk: 'approvalId',
        cols: [['approvalId', '编号'], ['meetingId', '会议'], ['approverId', '审批人'],
               ['approvalResult', '结论'], ['opinion', '意见'], ['approveTime', '审批时间']],
        fields: [['meetingId', '会议ID', 'number'], ['approverId', '审批人ID', 'number'],
                 ['approvalResult', '结论', 'select', ['通过', '驳回']], ['opinion', '审批意见', 'textarea']],
        filters: [['filterId', '会议ID', 'number']], readonly: true
    },
    checkins: {
        title: '签到记录', desc: '参会签到流水，签到后自动将出席状态改为已确认', path: '/checkins', pk: 'checkinId',
        cols: [['checkinId', '编号'], ['meetingId', '会议'], ['userId', '用户'],
               ['checkinTime', '签到时间'], ['checkinType', '方式']],
        fields: [['meetingId', '会议ID', 'number'], ['userId', '用户ID', 'number'],
                 ['checkinType', '签到方式', 'select', ['现场签到', '线上签到']]],
        filters: [['filterId', '会议ID', 'number']]
    },
    participants: {
        title: '参会人员', desc: '管理本人发起会议的参会名单，邀请普通工作人员（A001 等）参会；收到别人的邀请请到右上角铃铛确认出席或签到', path: '/participants', pk: 'participantId',
        cols: [['participantId', '编号'], ['meetingId', '会议'], ['userId', '用户'],
               ['attendStatus', '出席状态'], ['checkinTime', '签到时间']],
        fields: [['meetingId', '会议ID', 'number'], ['userId', '用户ID', 'number'],
                 ['attendStatus', '出席状态', 'select', STATUS_ATTEND]],
        filters: [['status', '出席状态', 'select', STATUS_ATTEND]],
        actions: [['签到', 'checkin', 'primary', '确认现场签到？']]
    },
    notices: {
        title: '会议通知', desc: '审批/取消时自动触发，也可手工发布', path: '/notices', pk: 'noticeId',
        cols: [['noticeId', '编号'], ['meetingId', '会议'], ['noticeType', '通知类型'],
               ['content', '内容'], ['sendTime', '发送时间'], ['sendStatus', '状态']],
        fields: [['meetingId', '会议ID', 'number'], ['noticeType', '通知类型', 'select', ['会议通知', '变更通知', '取消通知']],
                 ['content', '通知内容', 'textarea'], ['sendStatus', '状态', 'select', ['已发送', '未发送']]],
        filters: []
    },
    feedbacks: {
        title: '会议反馈', desc: '参会人评分与意见', path: '/feedbacks', pk: 'feedbackId',
        cols: [['feedbackId', '编号'], ['meetingId', '会议'], ['userId', '用户'],
               ['rating', '评分'], ['comment', '意见'], ['feedbackTime', '时间']],
        fields: [['meetingId', '会议ID', 'number'], ['userId', '用户ID', 'number'],
                 ['rating', '评分(1-5)', 'number'], ['comment', '意见', 'textarea']],
        filters: []
    },
    rooms: {
        title: '会议室管理', desc: '会议室容量、设备与开放状态', path: '/rooms', pk: 'roomId',
        cols: [['roomId', '编号'], ['roomName', '会议室'], ['building', '楼宇'], ['floor', '楼层'],
               ['capacity', '容量'], ['equipment', '设备'], ['roomStatus', '状态']],
        fields: [['roomName', '会议室名称', 'text'], ['building', '所在楼宇', 'text'], ['floor', '楼层', 'text'],
                 ['capacity', '容纳人数', 'number'], ['equipment', '设备配置', 'text'],
                 ['roomStatus', '状态', 'select', STATUS_ROOM]],
        filters: []
    },
    departments: {
        title: '部门管理', desc: '公司部门信息', path: '/departments', pk: 'deptId',
        cols: [['deptId', '编号'], ['deptName', '部门名称'], ['deptDesc', '说明'], ['createTime', '创建时间']],
        fields: [['deptName', '部门名称', 'text'], ['deptDesc', '部门说明', 'textarea']],
        filters: []
    },
    users: {
        title: '用户管理', desc: '平台用户与角色信息', path: '/users', pk: 'userId',
        cols: [['userId', '编号'], ['userName', '姓名'], ['userPhone', '手机号'],
               ['userRole', '角色'], ['deptId', '部门'], ['registerTime', '注册时间']],
        fields: [['userName', '姓名', 'text'], ['userPhone', '手机号', 'text'],
                 ['userRole', '角色', 'select', ROLES], ['deptId', '部门ID', 'number'],
                 ['userEmail', '邮箱', 'text']],
        filters: []
    },
    logs: {
        title: '操作日志', desc: '关键业务操作审计记录', path: '/logs', pk: 'logId',
        cols: [['logId', '编号'], ['userName', '操作人'], ['operation', '操作'],
               ['targetId', '对象编号'], ['detail', '详情'], ['operTime', '时间']],
        fields: [], filters: [], readonly: true
    }
};

/* 顶部导航（带图标、按业务分组），按角色过滤 */
const NAV = [
    ['calendar', '会议日历', 'cal'], ['meetings', '会议预约', 'meeting'], ['approvals', '审批记录', 'check'],
    ['participants', '参会人员', 'users'], ['checkins', '签到记录', 'clock'],
    ['notices', '会议通知', 'bell'], ['feedbacks', '会议反馈', 'star'], ['rooms', '会议室', 'room'],
    ['departments', '部门', 'dept'], ['users', '用户', 'users'],
    ['logs', '操作日志', 'log'], ['reports', '统计报表', 'chart']
];
const ROLE_NAV = {
    '管理员': NAV.map(x => x[0]),
    '部门管理员': ['approvals', 'meetings', 'participants', 'users', 'departments', 'rooms', 'checkins', 'notices'],
    '普通工作人员': ['calendar', 'meetings', 'participants', 'notices', 'feedbacks', 'rooms']
};
function allowedPages() {
    const u = JSON.parse(sessionStorage.getItem('meetingUser') || 'null');
    if (!u || !u.userRole) return ROLE_NAV['普通工作人员'];
    return ROLE_NAV[u.userRole] || ROLE_NAV['普通工作人员'];
}

let state = { page: 'calendar', module: null, pageNum: 1, pageSize: 6, rows: [], total: 0,
              pages: 1, editing: null, filters: {}, calYear: 0, calMonth: 0 };

/* ---------------- 工具函数 ---------------- */
function esc(v) {
    return String(v === null || v === undefined ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
function fmt(v, isRating) {
    if (v === null || v === undefined || v === '') return '<span class="tag">—</span>';
    if (isRating && typeof v === 'number') return '<span class="tag score">' + v + ' 分</span>';
    if (typeof v === 'string' && /^\d{4}-\d{2}-\d{2}T/.test(v)) return esc(v.replace('T', ' ').slice(0, 19));
    if (typeof v === 'string' && ['已通过', '已确认', '已发送', '可用', '已结束', '通过'].includes(v))
        return '<span class="tag green">' + esc(v) + '</span>';
    if (typeof v === 'string' && ['待审批', '待确认', '未发送', '待处理'].includes(v))
        return '<span class="tag amber">' + esc(v) + '</span>';
    if (typeof v === 'string' && ['已驳回', '已取消', '已拒绝', '停用', '维护中', '驳回'].includes(v))
        return '<span class="tag red">' + esc(v) + '</span>';
    return esc(v);
}
/* 把外键 ID 替换为可读名称，展示更贴近真实业务系统 */
function cellText(row, key) {
    const v = row[key];
    if (key === 'roomId' && window._roomMap && window._roomMap[v]) return window._roomMap[v];
    if (key === 'meetingId' && state.module !== 'meetings' && window._meetingMap && window._meetingMap[v]) return window._meetingMap[v];
    if (['organizerId', 'approverId', 'userId', 'recorderId'].includes(key) &&
        window._userMap && window._userMap[v]) return window._userMap[v];
    return v;
}
/* 登录切换或数据变更后清空下拉缓存，保证会议室、会议与用户选项最新 */
function resetLookups() {
    ['_rooms', '_roomMap', '_meetings', '_meetingMap', '_meetingOrganizer',
     '_users', '_userOptions', '_userMap'].forEach(k => { window[k] = null; });
}
async function loadLookups() {
    try {
        if (!window._rooms) {
            const rooms = await api('/rooms');
            window._rooms = rooms || [];
            window._roomMap = {};
            window._rooms.forEach(r => { window._roomMap[r.roomId] = r.roomName; });
        }
        if (!window._meetings) {
            const meetings = await api('/meetings');
            window._meetings = meetings || [];
            window._meetingMap = {};
            window._meetingOrganizer = {};
            window._meetings.forEach(x => {
                window._meetingMap[x.meetingId] = '#' + x.meetingId + ' ' + x.title;
                window._meetingOrganizer[x.meetingId] = x.organizerId;
            });
        }
        if (!window._userMap) {
            const self = me();
            window._userMap = (self && self.userId) ? { [self.userId]: self.userName } : {};
            if (isAdminRole()) {
                const users = await api('/users');
                window._users = users || [];
                window._users.forEach(u => { window._userMap[u.userId] = u.userName; });
                // 管理员是独立管理岗位，不参与邀请/反馈，可选项只取普通工作人员
                window._userOptions = window._users.filter(u => u.userRole === '普通工作人员')
                    .map(u => ({ userId: u.userId, userName: u.userName }));
            } else {
                const opts = await api('/users/options');
                window._userOptions = opts || [];
                window._userOptions.forEach(u => { window._userMap[u.userId] = u.userName; });
            }
        }
    } catch (e) { /* 查询失败时仍显示原始 ID */ }
}
function toast(msg) {
    const el = document.getElementById('toast');
    el.textContent = msg;
    el.classList.remove('hidden');
    clearTimeout(window._toastTimer);
    window._toastTimer = setTimeout(() => el.classList.add('hidden'), 2800);
}
function apiState(ok) {
    const el = document.getElementById('apiState');
    el.className = 'dot ' + (ok ? 'ok' : 'fail');
    el.title = ok ? '接口已连接' : '接口连接失败';
}
function currentToken() {
    const u = JSON.parse(sessionStorage.getItem('meetingUser') || 'null');
    return u && u.token ? u.token : '';
}
async function api(path, options) {
    const opt = options || {};
    const headers = Object.assign({ 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + currentToken() }, opt.headers || {});
    const res = await fetch(BASE + path, Object.assign({}, opt, { headers: headers }));
    const json = await res.json();
    if (json.code === 401) {
        sessionStorage.removeItem('meetingUser');
        renderUserBox(null);
        document.getElementById('loginMask').classList.remove('hidden');
        apiState(false);
        throw new Error(json.message || '请先登录');
    }
    if (json.code !== 200) throw new Error(json.message || '请求失败');
    apiState(true);
    return json.data;
}
function qs(params) {
    const p = new URLSearchParams();
    Object.keys(params || {}).forEach(k => {
        const v = params[k];
        if (v !== undefined && v !== null && v !== '') p.append(k, v);
    });
    const s = p.toString();
    return s ? '?' + s : '';
}

/* ---------------- 登录 ---------------- */
async function doLogin() {
    try {
        const u = await api('/auth/login', {
            method: 'POST',
            body: JSON.stringify({ phone: document.getElementById('loginPhone').value.trim(),
                                  password: document.getElementById('loginPwd').value })
        });
        sessionStorage.setItem('meetingUser', JSON.stringify(u));
        resetLookups();
        window._allMeetings = null;
        state.calYear = 0; state.calMonth = 0;
        renderUserBox(u);
        document.getElementById('loginMask').classList.add('hidden');
        toast('登录成功，欢迎 ' + u.userName + '（' + u.userRole + '）');
        await go('calendar');
    } catch (e) { toast('登录失败：' + e.message); }
}
async function logout() {
    try { await api('/auth/logout', { method: 'POST' }); } catch (e) { /* 忽略 */ }
    sessionStorage.removeItem('meetingUser');
    resetLookups();
    window._allMeetings = null;
    renderUserBox(null);
    document.getElementById('loginMask').classList.remove('hidden');
    renderNav();
    toast('已退出登录');
}

/* ---------------- 我的消息（顶栏铃铛，仅普通工作人员） ---------------- */
/* 管理员是平台管理岗位，不参会、不接收参会邀请，顶栏不显示消息铃铛 */
function refreshMessages() {
    const badge = document.getElementById('msgBadge');
    const btn = document.getElementById('msgBtn');
    const u = JSON.parse(sessionStorage.getItem('meetingUser') || 'null');
    const canUse = !!(u && u.token && u.userRole === '普通工作人员');
    if (btn) btn.classList.toggle('hidden', !canUse);
    if (!canUse) {
        if (badge) badge.classList.add('hidden');
        return;
    }
    api('/messages/unread-count').then(n => {
        if (!badge) return;
        badge.textContent = n > 99 ? '99+' : String(n);
        badge.classList.toggle('hidden', !(n > 0));
    }).catch(() => { /* 角标刷新失败不影响其他操作 */ });
}
async function openMessages() {
    const mask = document.getElementById('msgMask');
    const body = document.getElementById('msgBody');
    if (!mask || !body) return;
    const u = JSON.parse(sessionStorage.getItem('meetingUser') || 'null');
    if (!u || !u.token || u.userRole !== '普通工作人员') {
        toast('管理岗位不接收会议消息');
        return;
    }
    mask.classList.remove('hidden');
    body.innerHTML = '<p class="muted">加载中…</p>';
    try {
        const list = await api('/messages');
        renderMessages(list || []);
        refreshMessages();
    } catch (e) {
        body.innerHTML = '<p class="error">加载失败：' + esc(e.message) + '</p>';
    }
}
/* 每条消息一张卡片；参会邀请消息直接展示本人参会状态，并提供「确认出席」「现场签到」按钮 */
function messageCardHtml(m) {
    const unread = m.isRead === 0 || m.isRead === '0' || m.isRead === false;
    const time = m.createTime ? String(m.createTime).replace('T', ' ').slice(0, 16) : '';
    const actions = [];
    let status = '';
    if (m.messageType === '参会邀请') {
        if (!m.attendStatus) {
            status = '<div class="msg-status"><span class="tag">该邀请已失效（参会记录已移除）</span></div>';
        } else {
            const cancelled = ['已取消', '已驳回'].includes(m.meetingStatus);
            status = '<div class="msg-status"><span class="muted">参会状态：</span>' + fmt(m.attendStatus) +
                (m.meetingStatus ? ' <span class="muted">会议状态：</span>' + fmt(m.meetingStatus) : '') +
                (m.checkinTime ? ' <span class="tag green">已签到 ' + esc(String(m.checkinTime).replace('T', ' ').slice(0, 16)) + '</span>' : '') +
                '</div>';
            if (m.attendStatus === '待确认' && !cancelled) {
                actions.push('<button class="btn primary tiny" onclick="confirmInvite(' + m.messageId + ')">确认出席</button>');
            }
            if (m.attendStatus !== '已拒绝' && !m.checkinTime && m.meetingStatus === '已通过') {
                actions.push('<button class="btn ghost tiny" onclick="checkinInvite(' + m.messageId + ')">现场签到</button>');
            }
        }
    }
    if (unread) {
        actions.push('<button class="btn ghost tiny" onclick="markMessageRead(' + m.messageId + ')">标为已读</button>');
    }
    return '<div class="msg-item' + (unread ? ' unread' : '') + '">' +
        '<div class="msg-head"><span class="msg-type">' + esc(m.messageType || '消息') + '</span>' +
        '<span class="msg-time">' + esc(time) + '</span></div>' +
        '<div class="msg-content">' + esc(m.content) + '</div>' + status +
        (actions.length ? '<div class="msg-actions">' + actions.join('') + '</div>' : '') +
        '</div>';
}
function renderMessageCards(container, list) {
    if (!container) return;
    if (!list.length) { container.innerHTML = '<p class="muted">暂无消息</p>'; return; }
    container.innerHTML = list.map(messageCardHtml).join('');
}
function renderMessages(list) {
    renderMessageCards(document.getElementById('msgBody'), list);
}
/* 刷新已打开的消息弹窗（顶栏铃铛） */
async function reloadMessageViews() {
    const modal = document.getElementById('msgMask');
    const modalOpen = modal && !modal.classList.contains('hidden');
    if (modalOpen) {
        const list = (await api('/messages')) || [];
        renderMessages(list);
    }
    refreshMessages();
}
async function markMessageRead(id) {
    try {
        await api('/messages/' + id + '/read', { method: 'PUT' });
        await reloadMessageViews();
    } catch (e) { toast('操作失败：' + e.message); }
}
async function markAllMessages() {
    try {
        const msg = await api('/messages/read-all', { method: 'PUT' });
        toast(typeof msg === 'string' ? msg : '已全部标为已读');
        await reloadMessageViews();
    } catch (e) { toast('操作失败：' + e.message); }
}
/* 被邀请人直接在自己的消息里确认出席，无需去「参会人员」 */
async function confirmInvite(id) {
    if (!confirm('确认出席该会议？')) return;
    try {
        const msg = await api('/messages/' + id + '/confirm', { method: 'PUT' });
        toast(typeof msg === 'string' ? msg : '已确认出席');
        await reloadMessageViews();
    } catch (e) { toast('操作失败：' + e.message); }
}
/* 会议已通过/结束后，被邀请人可在消息卡片直接现场签到 */
async function checkinInvite(id) {
    if (!confirm('确认现场签到？')) return;
    try {
        const msg = await api('/messages/' + id + '/checkin', { method: 'PUT' });
        toast(typeof msg === 'string' ? msg : '签到成功');
        await reloadMessageViews();
    } catch (e) { toast('操作失败：' + e.message); }
}
function closeMessages() {
    const mask = document.getElementById('msgMask');
    if (mask) mask.classList.add('hidden');
}

/* ---------------- 导航与路由 ---------------- */
function renderNav() {
    const allowed = allowedPages();
    const shown = NAV.filter(([key]) => allowed.includes(key));
    // 在"会议室"和"部门"前插入分组分隔线
    document.getElementById('nav').innerHTML = shown.map(([key, name, icon], i) => {
        const sep = (key === 'rooms' || key === 'departments') ? '<span class="nav-sep"></span>' : '';
        return sep + '<a data-page="' + key + '" class="' + (state.page === key ? 'active' : '') + '">' +
               '<svg class="ico"><use href="#i-' + icon + '"/></svg>' + name + '</a>';
    }).join('');
    document.querySelectorAll('#nav a').forEach(el => {
        el.addEventListener('click', () => go(el.dataset.page));
    });
}
/* 登录态在顶栏的展示：头像首字 + 姓名 + 角色标签 */
function renderUserBox(u) {
    const nameEl = document.getElementById('currentUser');
    const roleEl = document.getElementById('currentRoleChip');
    const avatarEl = document.getElementById('userAvatar');
    if (u && u.userName) {
        nameEl.textContent = u.userName;
        avatarEl.textContent = u.userName.slice(0, 1);
        roleEl.textContent = u.userRole || '';
        roleEl.classList.remove('hidden');
    } else {
        nameEl.textContent = '未登录';
        avatarEl.textContent = '?';
        roleEl.classList.add('hidden');
    }
    // 消息铃铛只对普通工作人员展示；两种管理岗位都不接收会议消息
    const msgBtn = document.getElementById('msgBtn');
    if (msgBtn) msgBtn.classList.toggle('hidden', !(u && u.userName && u.userRole === '普通工作人员'));
    if (!u || u.userRole !== '普通工作人员') {
        const badge = document.getElementById('msgBadge');
        if (badge) badge.classList.add('hidden');
    }
}
async function go(page) {
    state.page = page;
    state.module = MODULES[page] ? page : null;
    state.pageNum = 1;
    state.filters = {};
    const [title, desc] = MODULES[page] ? [MODULES[page].title, MODULES[page].desc]
        : (({ calendar: ['会议日历', '按月查看会议安排，颜色区分审批状态'],
             reports: ['统计报表', '基于视图与聚合查询的会议运营统计'] })[page] || [page, '']);
    document.getElementById('pageTitle').textContent = title;
    document.getElementById('pageDesc').textContent = desc;
    renderNav();
    refreshMessages();
    const content = document.getElementById('content');
    if (page === 'calendar') await renderCalendar(content);
    else if (page === 'reports') await renderReports(content);
    else await renderModule(content);
}

/* ---------------- 会议日历首页 ---------------- */
async function renderCalendar(el) {
    const now = new Date();
    if (!state.calYear) { state.calYear = now.getFullYear(); state.calMonth = now.getMonth() + 1; }
    try {
        const [overview, meetings] = await Promise.all([api('/dashboard/overview'), api('/meetings')]);
        if (state.page !== 'calendar') return;
        await loadLookups();
        if (state.page !== 'calendar') return;
        // 用户可能在请求返回前已切换到其他页面，此时不再覆盖内容
        const stats = [
            ['cal', '会议总数', overview.meetingTotal], ['check', '已通过', overview.meetingApproved],
            ['clock', '待审批', overview.meetingPending], ['room', '会议室', overview.roomTotal],
            ['spark', '可用会议室', overview.roomAvailable], ['users', '用户', overview.userTotal]
        ];
        el.innerHTML =
            '<div class="stat-strip">' + stats.map(([icon, n, v]) =>
                '<div class="stat"><div class="stat-icon"><svg class="ico"><use href="#i-' + icon + '"/></svg></div>' +
                '<div class="stat-num">' + v + '</div><div class="stat-label">' + n + '</div></div>').join('') + '</div>' +
            '<div class="panel">' +
            '<div class="cal-head">' +
            '<div><span class="month-title" id="calTitle"></span> ' +
            '<button class="btn tiny" onclick="calShift(-1)">‹ 上月</button>' +
            '<button class="btn tiny" onclick="calToday()">今天</button>' +
            '<button class="btn tiny" onclick="calShift(1)">下月 ›</button></div>' +
            '<div class="cal-legend">' +
            '<span><i style="background:#c8861a"></i>待审批</span>' +
            '<span><i style="background:#2f8f5b"></i>已通过</span>' +
            '<span><i style="background:#c0392b"></i>驳回/取消</span>' +
            '<span><i style="background:#2f6fb5"></i>已结束</span></div>' +
            '</div>' +
            '<div id="calGrid"></div>' +
            '</div>' +
            '<div class="panel"><h3>当月会议安排</h3><div id="calList">加载中…</div></div>';
        window._allMeetings = meetings || [];
        renderCalendarGrid();
    } catch (e) {
        if (state.page === 'calendar') el.innerHTML = '<div class="panel error">加载失败：' + esc(e.message) + '</div>';
    }
}
function calShift(delta) {
    let m = state.calMonth + delta, y = state.calYear;
    if (m < 1) { m = 12; y--; }
    if (m > 12) { m = 1; y++; }
    state.calMonth = m; state.calYear = y;
    renderCalendarGrid();
}
function calToday() {
    const now = new Date();
    state.calYear = now.getFullYear(); state.calMonth = now.getMonth() + 1;
    renderCalendarGrid();
}
function statusClass(s) {
    if (s === '待审批') return 0;
    if (s === '已通过') return 1;
    if (s === '已驳回' || s === '已取消') return 2;
    if (s === '已结束') return 4;
    return 3;
}
function dayKey(date) {
    const y = date.getFullYear(), m = String(date.getMonth() + 1).padStart(2, '0'),
          d = String(date.getDate()).padStart(2, '0');
    return y + '-' + m + '-' + d;
}
function parseDay(s) {
    if (!s) return '';
    return String(s).slice(0, 10).replace('T', ' ');
}
function renderCalendarGrid() {
    const grid = document.getElementById('calGrid');
    const listEl = document.getElementById('calList');
    if (!grid || !listEl) return;
    const y = state.calYear, m = state.calMonth;
    const title = document.getElementById('calTitle');
    if (title) title.textContent = y + ' 年 ' + m + ' 月';
    const first = new Date(y, m - 1, 1);
    const startDay = (first.getDay() + 6) % 7; // 周一为第一列
    const total = new Date(y, m, 0).getDate();
    const prevTotal = new Date(y, m - 1, 0).getDate();
    const byDay = {};
    (window._allMeetings || []).forEach(mt => {
        const k = parseDay(mt.startTime);
        (byDay[k] = byDay[k] || []).push(mt);
    });
    const cells = [];
    // 上月补位
    for (let i = 0; i < startDay; i++) {
        const d = prevTotal - startDay + 1 + i;
        cells.push('<div class="cal-cell other"><div class="cal-date">' + d + '</div></div>');
    }
    const today = dayKey(new Date());
    for (let d = 1; d <= total; d++) {
        const key = y + '-' + String(m).padStart(2, '0') + '-' + String(d).padStart(2, '0');
        const list = byDay[key] || [];
        let inner = '<div class="cal-date">' + d + '</div>';
        list.slice(0, 3).forEach(mt => {
            inner += '<div class="cal-ev s' + statusClass(mt.meetingStatus) + '" title="' + esc(mt.title) + '">' +
                     esc(String(mt.startTime).slice(11, 16)) + ' ' + esc(mt.title) + '</div>';
        });
        if (list.length > 3) inner += '<div class="cal-more">还有 ' + (list.length - 3) + ' 场…</div>';
        const dow = new Date(y, m - 1, d).getDay();
        const weekend = (dow === 0 || dow === 6) ? ' weekend' : '';
        cells.push('<div class="cal-cell' + weekend + (key === today ? ' cal-today' : '') + '">' + inner + '</div>');
    }
    // 下月补位到 42 格
    let next = 1;
    while (cells.length % 7 !== 0 || cells.length < 42) {
        cells.push('<div class="cal-cell other"><div class="cal-date">' + (next++) + '</div></div>');
        if (cells.length >= 42) break;
    }
    grid.innerHTML =
        '<div class="cal-grid">' + ['一', '二', '三', '四', '五', '六', '日']
            .map(w => '<div class="cal-weekday">周' + w + '</div>').join('') + cells.join('') + '</div>';

    const monthList = (window._allMeetings || []).filter(mt => parseDay(mt.startTime).startsWith(y + '-' + String(m).padStart(2, '0')))
        .sort((a, b) => String(a.startTime).localeCompare(String(b.startTime)));
    listEl.innerHTML = monthList.length
        ? '<table><thead><tr><th>时间</th><th>会议主题</th><th>会议室</th><th>人数</th><th>状态</th></tr></thead><tbody>' +
          monthList.map(mt => '<tr><td>' + esc(String(mt.startTime).slice(0, 16)) + '</td><td>' + esc(mt.title) +
              '</td><td>' + esc(cellText(mt, 'roomId')) + '</td><td>' + esc(mt.expectNum) + '</td><td>' + fmt(mt.meetingStatus) +
              '</td></tr>').join('') + '</tbody></table>'
        : '<p class="muted">本月暂无会议安排</p>';
}

/* ---------------- 业务模块列表 ---------------- */
async function renderModule(el) {
    const m = MODULES[state.module];
    const canAdd = moduleAllowsAdd(m);
    let html = '<div class="panel">';
    const filters = m.filters || [];
    if (filters.length) {
        html += '<div class="filters">';
        filters.forEach(([key, label, type, options]) => {
            html += '<label>' + label + '</label>';
            if (type === 'select') {
                html += '<select id="f_' + key + '"><option value="">全部</option>' +
                        (options || []).map(o => '<option value="' + esc(o) + '">' + esc(o) + '</option>').join('') + '</select>';
            } else {
                html += '<input id="f_' + key + '" placeholder="请输入' + label + '">';
            }
        });
        html += '<button class="btn primary small" onclick="applyFilters()">查询</button>' +
                '<button class="btn ghost small" onclick="clearFilters()">重置</button></div>';
    }
    if (canAdd || state.module === 'meetings') {
        html += '<div class="toolbar">';
        if (canAdd) html += '<button class="btn primary" onclick="openAdd()">＋ 新增</button>';
        if (state.module === 'meetings') html += '<button class="btn ghost" onclick="exportMeetings()">导出 CSV</button>';
        html += '</div>';
    }
    if (state.module === 'participants' && !isAdminRole() && !isDeptAdminRole()) {
        html += '<p class="hint-line">这里只管理你发起的会议所邀请的参会人；如果别人邀请了你，请点击右上角铃铛，在收到的「参会邀请」消息里确认出席或现场签到。</p>';
    }
    if (state.module === 'meetings' && isDeptAdminRole()) {
        html += '<p class="hint-line">这里只显示本部门发起的会议，待审批的可以直接通过或驳回；预约、签到和反馈由普通工作人员处理。</p>';
    }
    html += '<div id="tableWrap">加载中…</div></div>';
    el.innerHTML = html;
    await loadTable();
}
function currentRole() {
    const u = JSON.parse(sessionStorage.getItem('meetingUser') || 'null');
    return u && u.userRole ? u.userRole : '普通工作人员';
}
function me() {
    return JSON.parse(sessionStorage.getItem('meetingUser') || 'null') || {};
}
function isAdminRole() {
    return currentRole() === '管理员';
}
function isDeptAdminRole() {
    return currentRole() === '部门管理员';
}
/* 可新增的模块：普通工作人员可预约会议、邀请参会、提交反馈；
 * 管理员是独立管理岗位，负责审批与会务管理，不发起会议预约、不提交会议反馈，其余模块可维护 */
function moduleAllowsAdd(m) {
    if (m.readonly || !m.fields || !m.fields.length) return false;
    if (isDeptAdminRole()) return false;
    if (isAdminRole()) return !['meetings', 'feedbacks'].includes(state.module);
    return ['meetings', 'participants', 'feedbacks'].includes(state.module);
}
/* 行级操作权限：按状态给出可执行动作，避免点击后才发现非法流转；
 * 管理员按状态管理会议、可维护参会；普通工作人员只能操作本人发起的会议、本人的参会与反馈 */
function rowOperations(row) {
    const m = MODULES[state.module];
    const res = { actions: [], edit: false, del: false };
    const find = name => (m.actions || []).find(a => a[1] === name);
    const push = names => names.forEach(n => { const a = find(n); if (a) res.actions.push(a); });
    if (isDeptAdminRole()) {
        // 部门管理员只审批本部门待审批会议，不做预约、编辑、签到等其他写操作
        if (state.module === 'meetings' && row.meetingStatus === '待审批') push(['approve', 'reject']);
        return res;
    }
    if (isAdminRole()) {
        if (state.module === 'meetings') {
            // 管理员只做审批流转，不修改、不删除他人预约，也不代发起预约
            if (row.meetingStatus === '待审批') {
                push(['approve', 'reject', 'cancel']);
            } else if (row.meetingStatus === '已通过') {
                push(['finish', 'cancel']);
            }
            return res;
        }
        if (state.module === 'feedbacks') {
            // 反馈仅由参会普通工作人员本人管理，管理员只读
            return res;
        }
        if (!m.readonly && m.fields && m.fields.length > 0) { res.edit = true; res.del = true; }
        if (state.module === 'participants') {
            if (row.attendStatus !== '已拒绝' && !row.checkinTime) push(['checkin']);
        } else {
            (m.actions || []).forEach(a => res.actions.push(a));
        }
        return res;
    }
    const uid = me().userId;
    if (state.module === 'meetings' && row.organizerId === uid) {
        if (row.meetingStatus === '待审批') {
            res.edit = true; res.del = true;
            push(['cancel']);
        } else if (row.meetingStatus === '已通过') {
            push(['finish', 'cancel']);
        }
    } else if (state.module === 'participants') {
        // 参会人员页只管理本人发起的会议所邀请的人；本人被邀请的确认与签到在顶栏铃铛消息里处理
        const organizerId = (window._meetingOrganizer || {})[row.meetingId];
        if (organizerId === uid) res.del = true; // 会议发起人可移除参会人
    } else if (state.module === 'feedbacks' && row.userId === uid) {
        res.edit = true;
        res.del = true;
    }
    return res;
}
async function exportMeetings() {
    const qs = new URLSearchParams();
    const m = MODULES.meetings;
    (m.filters || []).forEach(([key]) => { if (state.filters && state.filters[key]) qs.set(key, state.filters[key]); });
    const token = (JSON.parse(sessionStorage.getItem('meetingUser') || '{}') || {}).token || '';
    const res = await fetch(BASE + '/meetings/export' + (qs.toString() ? '?' + qs.toString() : ''),
        { headers: { Authorization: 'Bearer ' + token } });
    if (!res.ok) { toast('导出失败'); return; }
    const blob = await res.blob();
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = 'meetings.csv';
    document.body.appendChild(a);
    a.click();
    a.remove();
    toast('已导出会议列表');
}
function applyFilters() {
    const m = MODULES[state.module];
    state.filters = {};
    (m.filters || []).forEach(([key]) => {
        const el = document.getElementById('f_' + key);
        if (el && el.value.trim()) state.filters[key] = el.value.trim();
    });
    state.pageNum = 1;
    loadTable();
}
function clearFilters() { go(state.module); }
async function loadTable() {
    const m = MODULES[state.module];
    const moduleKey = state.module;
    const params = Object.assign({ pageNum: state.pageNum, pageSize: state.pageSize }, state.filters);
    try {
        await loadLookups();
        if (state.module !== moduleKey) return;
        const data = await api(m.path + '/page' + qs(params));
        if (state.module !== moduleKey) return;
        state.rows = data.records || [];
        state.total = data.total || 0;
        state.pages = data.pages || 1;
        renderTable();
    } catch (e) {
        const wrap = document.getElementById('tableWrap');
        if (wrap && state.module === moduleKey) wrap.innerHTML = '<div class="error">加载失败：' + esc(e.message) + '</div>';
    }
}
function renderTable() {
    const m = MODULES[state.module];
    const wrap = document.getElementById('tableWrap');
    if (!wrap) return;
    const showOps = isDeptAdminRole()
        ? (state.module === 'meetings' && m.actions && m.actions.length > 0)
        : isAdminRole()
            ? moduleAllowsAdd(m) || (m.actions && m.actions.length > 0)
            : (m.actions && m.actions.length > 0) || ['meetings', 'feedbacks'].includes(state.module);
    let html = '<table><thead><tr>';
    m.cols.forEach(([, label]) => html += '<th>' + label + '</th>');
    if (showOps) html += '<th>操作</th>';
    html += '</tr></thead><tbody>';
    if (!state.rows.length) {
        html += '<tr><td colspan="' + (m.cols.length + (showOps ? 1 : 0)) + '" class="empty">暂无数据</td></tr>';
    }
    state.rows.forEach(row => {
        html += '<tr>';
        m.cols.forEach(([key]) => html += '<td>' + fmt(cellText(row, key), key === 'rating') + '</td>');
        if (showOps) {
            const op = rowOperations(row);
            html += '<td class="ops">';
            op.actions.forEach(([label, act, style, tip]) => {
                html += '<button class="btn ' + style + ' tiny" onclick="doAction(' + row[m.pk] + ',\'' + act + '\',\'' + esc(tip) + '\')">' + label + '</button>';
            });
            if (op.edit) html += '<button class="btn ghost tiny" onclick="openEdit(' + row[m.pk] + ')">编辑</button>';
            if (op.del) html += '<button class="btn danger tiny" onclick="doRemove(' + row[m.pk] + ')">删除</button>';
            if (!op.actions.length && !op.edit && !op.del) html += '<span class="muted">—</span>';
            html += '</td>';
        }
        html += '</tr>';
    });
    html += '</tbody></table>';
    html += '<div class="pager"><span>共 ' + state.total + ' 条，第 ' + state.pageNum + '/' + state.pages + ' 页</span>' +
            '<button class="btn ghost tiny" onclick="gotoPage(' + Math.max(1, state.pageNum - 1) + ')">上一页</button>' +
            '<button class="btn ghost tiny" onclick="gotoPage(' + Math.min(state.pages, state.pageNum + 1) + ')">下一页</button></div>';
    wrap.innerHTML = html;
}
function gotoPage(n) {
    if (n === state.pageNum) return;
    state.pageNum = n;
    loadTable();
}

/* ---------------- 表单弹窗 ---------------- */
/* 动态下拉：会议室、关联会议、用户都从接口数据生成选项，普通工作人员不再需要手填编号 */
function fieldOptions(key) {
    if (key === 'roomId') {
        return (window._rooms || []).filter(r => r.roomStatus === '可用')
            .map(r => [r.roomId, r.roomName + '（容量 ' + r.capacity + ' 人）']);
    }
    if (key === 'meetingId' && state.module === 'participants') {
        const uid = me().userId;
        return (window._meetings || []).filter(x => ['待审批', '已通过'].includes(x.meetingStatus))
            .filter(x => isAdminRole() || x.organizerId === uid)
            .map(x => [x.meetingId, '#' + x.meetingId + ' ' + x.title + '（' + x.meetingStatus + '）']);
    }
    if (key === 'meetingId' && state.module === 'feedbacks') {
        return (window._meetings || []).filter(x => ['已通过', '已结束'].includes(x.meetingStatus))
            .map(x => [x.meetingId, '#' + x.meetingId + ' ' + x.title + '（' + x.meetingStatus + '）']);
    }
    if (key === 'userId' && state.module === 'participants') {
        // 仅普通工作人员可被邀请；管理员为独立管理岗位，不出现在邀请名单中
        return (window._userOptions || []).map(u => [u.userId, u.userName]);
    }
    return null;
}
function emptyTip(key) {
    if (key === 'roomId') return '暂无可用会议室';
    if (key === 'meetingId' && state.module === 'participants') return '暂无可邀请的会议，请先在「会议预约」中发起会议';
    if (key === 'meetingId') return '暂无可反馈的会议（需为本人发起或参与且已通过/已结束）';
    if (key === 'userId') return '暂无可选用户';
    return '暂无可选项';
}
function buildSelect(key, currentValue) {
    let opts = fieldOptions(key) || [];
    if (currentValue !== undefined && currentValue !== null && currentValue !== ''
        && !opts.some(o => String(o[0]) === String(currentValue))) {
        if (key === 'roomId') {
            const r = (window._rooms || []).find(x => String(x.roomId) === String(currentValue));
            if (r) opts = [[r.roomId, r.roomName + '（' + r.roomStatus + '）']].concat(opts);
        } else if (key === 'meetingId') {
            const nm = (window._meetingMap || {})[currentValue];
            if (nm) opts = [[currentValue, nm]].concat(opts);
        } else if (key === 'userId') {
            const nm = (window._userMap || {})[currentValue];
            if (nm) opts = [[currentValue, nm]].concat(opts);
        }
    }
    if (!opts.length) {
        return '<select id="m_' + key + '" disabled><option value="">' + esc(emptyTip(key)) + '</option></select>' +
               '<small class="tip">' + esc(emptyTip(key)) + '</small>';
    }
    let html = '<select id="m_' + key + '">';
    opts.forEach(([v, label]) => {
        html += '<option value="' + esc(v) + '"' + (String(currentValue) === String(v) ? ' selected' : '') + '>' + esc(label) + '</option>';
    });
    return html + '</select>';
}
function formField([key, label, type, options, def]) {
    if (state.module === 'participants' && key === 'userId' && !state.editing) {
        const opts = fieldOptions('userId') || [];
        if (!opts.length) {
            return '<div class="field"><label>邀请用户（可多选）</label>' +
                '<select id="m_userId" multiple size="5" disabled><option>' + esc(emptyTip('userId')) + '</option></select></div>';
        }
        return '<div class="field"><label>邀请用户（可多选）</label><select id="m_userId" multiple size="6">' +
            opts.map(([v, lab]) => '<option value="' + esc(v) + '">' + esc(lab) + '</option>').join('') +
            '</select><small class="tip">仅列出普通工作人员（A001 等，部门字母+序号；管理员为独立岗位不参与邀请，发起人本人无需邀请）；按住 Ctrl 或 Shift 可多选，提交后统一发送参会邀请</small></div>';
    }
    let html = '<label>' + label + '</label>';
    const auto = (AUTO_RULES[state.module] || {})[key];
    if (state.module === 'feedbacks' && key === 'userId' && !isAdminRole()) {
        html += '<input id="m_userId" value="' + esc(me().userId || '') + '" readonly class="readonly">' +
                '<small class="tip">反馈只能以本人身份提交</small>';
    } else if (auto) {
        html += '<input id="m_' + key + '" value="' + esc(auto.initOnAdd || '') + '" readonly class="readonly">' +
                '<small class="tip">' + esc(auto.tip || '') + '</small>';
    } else if (fieldOptions(key) !== null) {
        html += buildSelect(key, def);
    } else if (type === 'select') {
        html += '<select id="m_' + key + '">' + (options || []).map(o =>
            '<option value="' + esc(o) + '">' + esc(o) + '</option>').join('') + '</select>';
    } else if (type === 'textarea') {
        html += '<textarea id="m_' + key + '"></textarea>';
    } else {
        const t = type === 'datetime-local' ? 'datetime-local' : (type === 'number' ? 'number' : 'text');
        html += '<input id="m_' + key + '" type="' + t + '" value="' + esc(def || '') + '">';
    }
    return '<div class="field">' + html + '</div>';
}
function openAdd() {
    const m = MODULES[state.module];
    state.editing = null;
    document.getElementById('modalTitle').textContent = '新增 · ' + m.title;
    document.getElementById('modalBody').innerHTML = m.fields.map(formField).join('') || '<p class="muted">该模块为系统自动记录，无需手工新增</p>';
    document.getElementById('modalMask').classList.remove('hidden');
    bindConflictCheck();
}
function openEdit(id) {
    const m = MODULES[state.module];
    const row = state.rows.find(r => r[m.pk] === id);
    if (!row) return;
    state.editing = id;
    document.getElementById('modalTitle').textContent = '编辑 · ' + m.title;
    document.getElementById('modalBody').innerHTML = m.fields.map(f => {
        const key = f[0];
        const auto = (AUTO_RULES[state.module] || {})[key];
        let html = '<label>' + f[1] + '</label>';
        if (state.module === 'feedbacks' && (key === 'meetingId' || key === 'userId')) {
            const map = key === 'meetingId' ? (window._meetingMap || {}) : (window._userMap || {});
            html += '<input id="m_' + key + '" value="' + esc(map[row[key]] || row[key] || '') + '" readonly class="readonly">' +
                    '<small class="tip">反馈提交后会议与反馈人不可更改，仅可修改评分与意见</small>';
        } else if (state.module === 'participants' && (key === 'meetingId' || key === 'userId')) {
            const map = key === 'meetingId' ? (window._meetingMap || {}) : (window._userMap || {});
            html += '<input id="m_' + key + '" value="' + esc(map[row[key]] || row[key] || '') + '" readonly class="readonly">' +
                    '<small class="tip">编辑时只调整出席状态，会议与用户不可更改</small>';
        } else if (state.module === 'participants' && key === 'attendStatus') {
            html += '<select id="m_attendStatus">' + STATUS_ATTEND.map(o =>
                '<option value="' + o + '"' + (row.attendStatus === o ? ' selected' : '') + '>' + o + '</option>').join('') + '</select>';
        } else if (auto) {
            html += '<input id="m_' + key + '" value="' + esc(row[key] || '') + '" readonly class="readonly">' +
                    '<small class="tip">' + esc(auto.tip || '') + '</small>';
        } else if (fieldOptions(key) !== null) {
            html += buildSelect(key, row[key]);
        } else if (f[2] === 'select') {
            html += '<select id="m_' + key + '">' + (f[3] || []).map(o =>
                '<option value="' + esc(o) + '"' + (String(row[key]) === String(o) ? ' selected' : '') + '>' + esc(o) + '</option>').join('') + '</select>';
        } else if (f[2] === 'textarea') {
            html += '<textarea id="m_' + key + '">' + esc(row[key] || '') + '</textarea>';
        } else {
            let v = row[key] == null ? '' : String(row[key]);
            if (f[2] === 'datetime-local' && v) v = v.replace(' ', 'T').slice(0, 16);
            html += '<input id="m_' + key + '" type="' + (f[2] === 'datetime-local' ? 'datetime-local' : (f[2] === 'number' ? 'number' : 'text')) +
                    '" value="' + esc(v) + '">';
        }
        return '<div class="field">' + html + '</div>';
    }).join('');
    document.getElementById('modalMask').classList.remove('hidden');
    bindConflictCheck();
}
function closeModal() { document.getElementById('modalMask').classList.add('hidden'); }

/* 会议预约表单：会议室/时间变化后实时预检时段冲突，结果直接显示在提示条上 */
function bindConflictCheck() {
    if (state.module !== 'meetings') return;
    const room = document.getElementById('m_roomId');
    const start = document.getElementById('m_startTime');
    const end = document.getElementById('m_endTime');
    if (!room || !start || !end) return;
    const tipId = 'm_conflictTip';
    let tip = document.getElementById(tipId);
    if (!tip) {
        tip = document.createElement('div');
        tip.id = tipId;
        tip.className = 'conflict-tip hidden';
        document.getElementById('modalBody').appendChild(tip);
    }
    let timer = null;
    const run = async () => {
        const q = new URLSearchParams();
        q.set('roomId', room.value);
        q.set('startTime', start.value.replace('T', ' ') + ':00');
        q.set('endTime', end.value.replace('T', ' ') + ':00');
        if (state.editing) q.set('excludeId', state.editing);
        try {
            const reason = await api('/meetings/check-conflict?' + q.toString(), { method: 'POST' });
            if (reason) {
                tip.textContent = '注意：' + reason;
                tip.className = 'conflict-tip bad';
            } else {
                tip.textContent = '该时段会议室可用';
                tip.className = 'conflict-tip ok';
            }
        } catch (e) {
            tip.textContent = '冲突校验失败：' + e.message;
            tip.className = 'conflict-tip bad';
        }
    };
    [room, start, end].forEach(el => el.addEventListener('change', () => {
        clearTimeout(timer);
        timer = setTimeout(() => { if (room.value && start.value && end.value) run(); }, 150);
    }));
}
function collectForm() {
    const m = MODULES[state.module];
    if (state.module === 'participants' && !state.editing) {
        const body = {};
        const midEl = document.getElementById('m_meetingId');
        if (midEl && midEl.value.trim() !== '') body.meetingId = Number(midEl.value.trim());
        const sel = document.getElementById('m_userId');
        body.userIds = sel ? Array.from(sel.selectedOptions).map(o => Number(o.value)) : [];
        return body;
    }
    const body = {};
    m.fields.forEach(([key, , type]) => {
        const auto = (AUTO_RULES[state.module] || {})[key];
        if (state.module === 'participants' && state.editing && (key === 'meetingId' || key === 'userId')) return;
        if (auto && !(state.module === 'participants' && state.editing && key === 'attendStatus')) return;
        const el = document.getElementById('m_' + key);
        if (!el) return;
        let v = el.value.trim();
        if (v === '') return;
        body[key] = (type === 'number') ? Number(v) : v;
    });
    return body;
}
async function saveForm() {
    const m = MODULES[state.module];
    const body = collectForm();
    try {
        let msg;
        if (state.editing) {
            msg = await api(m.path + '/' + state.editing, { method: 'PUT', body: JSON.stringify(body) });
            toast(typeof msg === 'string' ? msg : '更新成功');
        } else if (state.module === 'participants') {
            msg = await api(m.path + '/batch', { method: 'POST', body: JSON.stringify(body) });
            toast(typeof msg === 'string' ? msg : '邀请成功');
        } else {
            msg = await api(m.path, { method: 'POST', body: JSON.stringify(body) });
            toast(typeof msg === 'string' ? msg : '新增成功');
        }
        resetLookups();
        closeModal();
        refreshMessages();
        await loadTable();
    } catch (e) { toast('保存失败：' + e.message); }
}
async function doRemove(id) {
    const m = MODULES[state.module];
    const ask = state.module === 'participants' ? '确认移除该参会人？' : '确认删除该记录？';
    if (!confirm(ask)) return;
    try {
        const msg = await api(m.path + '/' + id, { method: 'DELETE' });
        toast(typeof msg === 'string' ? msg : '删除成功');
        resetLookups();
        refreshMessages();
        await loadTable();
    } catch (e) { toast('删除失败：' + e.message); }
}
async function doAction(id, act, tip) {
    let query = '';
    if (act === 'approve' || act === 'reject') {
        const opinion = window.prompt((act === 'approve' ? '通过' : '驳回') + '意见（可选，最多 200 字）', '');
        if (opinion === null) return;
        if (opinion.trim()) query = '?opinion=' + encodeURIComponent(opinion.trim().slice(0, 200));
    } else if (!confirm(tip || '确认执行该操作？')) {
        return;
    }
    const m = MODULES[state.module];
    try {
        const msg = await api(m.path + '/' + id + '/' + act + query, { method: 'PUT' });
        toast(typeof msg === 'string' ? msg : '操作成功');
        resetLookups();
        refreshMessages();
        await loadTable();
    } catch (e) { toast('操作失败：' + e.message); }
}

/* ---------------- 统计报表 ---------------- */
async function renderReports(el) {
    el.innerHTML = '<div class="panel"><h3>视图与统计报表</h3><div id="reportWrap">加载中…</div></div>';
    try {
        const [room, type, attend, fb] = await Promise.all([
            api('/dashboard/room-usage'), api('/dashboard/type-distribution'),
            api('/dashboard/attend-distribution'), api('/dashboard/feedback-summary')
        ]);
        const wrap = document.getElementById('reportWrap');
        if (!wrap) return;
        wrap.innerHTML =
            '<h4>会议室使用统计（视图 v_room_usage）</h4>' + tableFrom(room, ['roomName', 'capacity', 'meetingCount', 'approvedCount']) +
            '<h4>会议类型分布</h4>' + tableFrom(type, ['meetingType', 'cnt']) +
            '<h4>参会出席情况</h4>' + tableFrom(attend, ['attendStatus', 'cnt']) +
            '<h4>会议反馈汇总</h4>' + tableFrom([fb], ['avgRating', 'cnt']);
    } catch (e) {
        const wrap = document.getElementById('reportWrap');
        if (wrap) wrap.innerHTML = '<div class="error">加载失败：' + esc(e.message) + '</div>';
    }
}
function tableFrom(rows, keys) {
    if (!rows || !rows.length) return '<p class="muted">暂无数据</p>';
    let h = '<table><thead><tr>' + keys.map(k => '<th>' + esc(k) + '</th>').join('') + '</tr></thead><tbody>';
    rows.forEach(r => { h += '<tr>' + keys.map(k => '<td>' + fmt(r[k]) + '</td>').join('') + '</tr>'; });
    return h + '</tbody></table>';
}

/* ---------------- 启动 ---------------- */
(async function init() {
    renderNav();
    const saved = JSON.parse(sessionStorage.getItem('meetingUser') || 'null');
    if (saved && saved.token) {
        renderUserBox(saved);
        document.getElementById('loginMask').classList.add('hidden');
        refreshMessages();
    }
    // 页头显示今天日期
    const now = new Date();
    const week = ['日', '一', '二', '三', '四', '五', '六'][now.getDay()];
    document.getElementById('todayChip').textContent =
        now.getFullYear() + ' 年 ' + (now.getMonth() + 1) + ' 月 ' + now.getDate() + ' 日 · 周' + week;
    await go('calendar');
})();
