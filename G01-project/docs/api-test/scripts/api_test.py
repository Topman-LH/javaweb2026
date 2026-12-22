# -*- coding: utf-8 -*-
"""会议预约与会务平台接口自动化测试：90 项用例，运行前数据库应为 database/schema.sql + database/seed.sql 的初始数据，服务运行在 8083。
运行：进入 docs/api-test/scripts 后执行 python api_test.py，结果写入同目录 api_test_results.json。
"""
import json
import urllib.request
import urllib.error
from urllib.parse import quote

BASE = 'http://localhost:8083/api'
RESULTS = []


def call(method, path, body=None, token=None, scheme='Bearer'):
    data = json.dumps(body, ensure_ascii=False).encode('utf-8') if body is not None else None
    req = urllib.request.Request(BASE + quote(path, safe='/?&=%,:'), data=data, method=method)
    req.add_header('Content-Type', 'application/json')
    if token is not None:
        req.add_header('Authorization', (scheme + ' ' + token) if scheme else token)
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            raw = r.read().decode('utf-8')
            try:
                return r.status, json.loads(raw)
            except Exception:
                return r.status, {'raw': raw[:120]}
    except urllib.error.HTTPError as e:
        raw = e.read().decode('utf-8')
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, {'raw': raw}


def check(cid, name, cond, detail=''):
    RESULTS.append((cid, name, bool(cond), detail))
    print(('PASS' if cond else 'FAIL'), cid, name, '|', detail)


def login(account, password='111111'):
    _, j = call('POST', '/auth/login', {'phone': account, 'password': password})
    return j


# ---------- 登录与令牌 ----------
_, j = call('POST', '/auth/login', {'phone': 'admin', 'password': '111111'})
admin = j['data']['token'] if j.get('code') == 200 else None
check('T01', '管理员登录签发 JWT', j.get('code') == 200 and admin and admin.count('.') == 2
      and j['data'].get('tokenType') == 'Bearer' and j['data'].get('expiresIn') == 7200
      and j['data'].get('userRole') == '管理员', str({k: v for k, v in (j.get('data') or {}).items() if k != 'token'}))

j2 = login('admin', '000000')
check('T02', '密码错误返回 401', j2.get('code') == 401 and '账号或密码错误' in j2.get('message', ''), j2.get('message'))

_, j3 = call('POST', '/auth/login', {'phone': '', 'password': ''})
check('T03', '登录参数为空 @Valid 拦截', j3.get('code') == 400 and any(k in j3.get('message', '') for k in ('不能为空', '密码', '11 位数字')), j3.get('message'))

_, j4 = call('POST', '/auth/login', {'phone': '12345', 'password': '123456'})
check('T04', '手机号格式非法 @Pattern 拦截', j4.get('code') == 400 and '11 位数字' in j4.get('message', ''), j4.get('message'))

_, j5 = call('GET', '/meetings')
check('T05', '不带令牌访问返回 401', j5.get('code') == 401 and '未携带 Token' in j5.get('message', ''), j5.get('message'))

bad = admin[:-3] + ('aaa' if not admin.endswith('aaa') else 'bbb')
_, j6 = call('GET', '/meetings', token=bad)
check('T06', '篡改令牌签名返回 401', j6.get('code') == 401, j6.get('message'))

_, j7 = call('GET', '/meetings', token=admin, scheme='Token')
check('T07', '请求头不是 Bearer 前缀返回 401', j7.get('code') == 401 and 'Bearer' in j7.get('message', ''), j7.get('message'))

user = login('B002', 'B002')['data']['token']   # B002 普通工作人员 id=3
plain = login('B001', 'B001')['data']['token']   # B001 普通工作人员 id=2
sysadmin = login('admin', '111111')['data']['token']  # admin 管理员 id=6

# ---------- 角色与模块权限 ----------
_, j = call('GET', '/users', token=user)
check('T08', '普通工作人员访问用户模块返回 403', j.get('code') == 403, j.get('message'))

_, j = call('POST', '/rooms', {'roomName': '非法新增会议室', 'capacity': 10, 'roomStatus': '可用'}, token=user)
check('T09', '普通工作人员对只读模块 POST 返回 403', j.get('code') == 403 and '只有查看权限' in j.get('message', ''), j.get('message'))

_, j = call('GET', '/logs', token=plain)
check('T10', '普通工作人员访问操作日志返回 403', j.get('code') == 403, j.get('message'))

_, j = call('PUT', '/meetings/3/approve', token=user)
check('T11', '普通工作人员调用审批接口返回 403', j.get('code') == 403 and '管理岗位' in j.get('message', ''), j.get('message'))

_, j = call('GET', '/departments', token=plain)
check('T12', '普通工作人员访问部门模块返回 403', j.get('code') == 403 and '无权访问' in j.get('message', ''), j.get('message'))

# ---------- 查询、分页与动态 SQL ----------
_, jall = call('GET', '/meetings', token=admin)
_, ju = call('GET', '/meetings', token=user)
meetings_u = ju.get('data') or []
uids = sorted(m['meetingId'] for m in meetings_u)
check('T13', '普通工作人员会议列表数据隔离', jall.get('code') == 200 and len(jall['data']) == 22
      and uids == [1, 2, 6, 11, 19, 22]
      and all(m['organizerId'] == 3 or m['meetingId'] in (1, 2, 19) for m in meetings_u)
      and all(m['meetingId'] != 21 for m in meetings_u),
      f"admin={len(jall.get('data') or [])}, user={len(meetings_u)} ids={uids}")

_, j = call('GET', '/meetings/14', token=user)
check('T14', '普通工作人员查看无关会议详情返回 403', j.get('code') == 403, j.get('message'))

_, j = call('GET', '/meetings/page?pageNum=1&pageSize=5', token=admin)
d = j.get('data') or {}
check('T15', 'LambdaQueryWrapper + 分页插件', j.get('code') == 200 and d.get('total') == 22 and d.get('pages') == 5
      and d.get('current') == 1 and len(d.get('records') or []) == 5, f"total={d.get('total')}, pages={d.get('pages')}")

_, j = call('GET', '/meetings/byOptions?roomId=6&status=待审批', token=admin)
lst = j.get('data') or []
check('T16', 'XML where/if 动态 SQL 多条件查询', j.get('code') == 200 and len(lst) == 1 and lst[0]['meetingId'] == 21,
      str([m['meetingId'] for m in lst]))

_, j = call('GET', '/meetings/byOptions?keyword=评审', token=admin)
lst = j.get('data') or []
check('T17', 'XML 动态 SQL 标题关键字 LIKE', j.get('code') == 200 and len(lst) >= 2 and all('评审' in m['title'] for m in lst),
      str([m['title'] for m in lst]))

_, j = call('GET', '/meetings/byStatusList?statusList=待审批,已驳回', token=admin)
lst = j.get('data') or []
check('T18', 'XML foreach 集合查询', j.get('code') == 200 and len(lst) == 10
      and all(m['meetingStatus'] in ('待审批', '已驳回') for m in lst), f"count={len(lst)}")

# ---------- @Valid 与业务校验 ----------
_, j = call('POST', '/meetings', {'meetingType': '部门会议', 'roomId': 1, 'startTime': '2027-01-15T10:00:00',
                                  'endTime': '2027-01-15T11:00:00', 'expectNum': 10}, token=user)
check('T19', '会议主题缺失触发 @NotBlank', j.get('code') == 400 and '会议主题不能为空' in j.get('message', ''), j.get('message'))

_, j = call('POST', '/meetings', {'title': '校验测试', 'meetingType': '部门会议', 'roomId': 1,
                                  'startTime': '2027-01-15T10:00:00', 'endTime': '2027-01-15T11:00:00', 'expectNum': 0}, token=user)
check('T20', '预计人数 0 触发 @Min', j.get('code') == 400 and '至少为 1' in j.get('message', ''), j.get('message'))

_, j = call('POST', '/meetings', {'title': '时间倒置测试', 'meetingType': '部门会议', 'roomId': 1,
                                  'startTime': '2027-01-15T11:00:00', 'endTime': '2027-01-15T10:00:00', 'expectNum': 5}, token=user)
check('T21', '结束时间早于开始时间返回 400', j.get('code') == 400 and '结束时间必须晚于' in j.get('message', ''), j.get('message'))

_, j = call('POST', '/meetings', {'title': '容量超限测试', 'meetingType': '部门会议', 'roomId': 1,
                                  'startTime': '2027-01-16T10:00:00', 'endTime': '2027-01-16T11:00:00', 'expectNum': 31}, token=user)
check('T22', '预计人数超过会议室容量返回 400', j.get('code') == 400 and '超过会议室容量 30' in j.get('message', ''), j.get('message'))

_, j = call('POST', '/meetings', {'title': '时间冲突测试', 'meetingType': '部门会议', 'roomId': 1,
                                  'startTime': '2026-12-06T15:00:00', 'endTime': '2026-12-06T17:00:00', 'expectNum': 10}, token=user)
check('T23', '同一会议室时间重叠返回 400', j.get('code') == 400 and '已被预约' in j.get('message', ''), j.get('message'))

call('PUT', '/rooms/18', {'roomStatus': '停用'}, token=admin)
_, j = call('POST', '/meetings', {'title': '停用会议室测试', 'meetingType': '部门会议', 'roomId': 18,
                                  'startTime': '2027-01-17T10:00:00', 'endTime': '2027-01-17T11:00:00', 'expectNum': 5}, token=user)
check('T24', '停用会议室不可预约', j.get('code') == 400 and '不可预约' in j.get('message', ''), j.get('message'))
call('PUT', '/rooms/18', {'roomStatus': '可用'}, token=admin)

# ---------- 正常预约 -> 审批 -> 通知 -> 审批记录 ----------
_, j = call('POST', '/meetings', {'title': '2027 年一季度项目评审', 'meetingType': '项目会议', 'roomId': 1,
                                  'startTime': '2027-01-15T10:00:00', 'endTime': '2027-01-15T11:00:00',
                                  'expectNum': 10, 'remark': '接口自动化测试创建'}, token=user)
_, jadm = call('POST', '/meetings', {'title': '管理员违规预约', 'meetingType': '项目会议', 'roomId': 1,
                                     'startTime': '2027-01-19T10:00:00', 'endTime': '2027-01-19T11:00:00',
                                     'expectNum': 10}, token=admin)
check('T25', '普通工作人员创建会议成功（服务端置待审批），管理员不可发起预约', j.get('code') == 200
      and jadm.get('code') == 403 and '管理员' in jadm.get('message', ''),
      j.get('message') + ' / ' + str(jadm.get('message')))

_, jnew = call('GET', '/meetings/byOptions?keyword=2027 年一季度项目评审', token=admin)
new_meeting = (jnew.get('data') or [{}])[0]
nid = new_meeting.get('meetingId')
check('T26', '新会议状态为待审批且发起人为当前用户', new_meeting.get('meetingStatus') == '待审批'
      and new_meeting.get('organizerId') == 3, str({k: new_meeting.get(k) for k in ('meetingId', 'meetingStatus', 'organizerId')}))

_, j = call('PUT', f'/meetings/{nid}', {'title': '2027 年一季度项目评审（改期）', 'meetingType': '项目会议', 'roomId': 2,
                                        'startTime': '2027-01-15T14:00:00', 'endTime': '2027-01-15T15:00:00',
                                        'expectNum': 8, 'remark': '改到第二会议室'}, token=user)
check('T27', '发起人编辑待审批会议成功', j.get('code') == 200, j.get('message'))

_, j = call('PUT', f'/meetings/{nid}/approve?opinion=同意，请提前调试设备', token=admin)
check('T28', '管理员审批成功', j.get('code') == 200 and '审批通过成功' in str(j.get('data', '')), str(j.get('data')))

_, j = call('GET', f'/meetings/{nid}', token=admin)
check('T29', '审批后会议状态为已通过', (j.get('data') or {}).get('meetingStatus') == '已通过', str((j.get('data') or {}).get('meetingStatus')))

_, j = call('GET', f'/notices?filterId={nid}', token=admin)
lst = [x for x in (j.get('data') or []) if x.get('meetingId') == nid]
check('T30', '审批通过触发器自动写入会议通知', len(lst) >= 1 and lst[0].get('noticeType') == '会议通知', f"notices={len(lst)}")

_, j = call('GET', f'/approvals?filterId={nid}', token=admin)
lst = [x for x in (j.get('data') or []) if x.get('meetingId') == nid]
check('T31', '审批记录包含审批人、结论与意见', len(lst) == 1 and lst[0].get('approverId') == 6
      and lst[0].get('approvalResult') == '通过' and '同意' in (lst[0].get('opinion') or ''), str(lst[:1]))

_, j = call('PUT', f'/meetings/{nid}/approve', token=admin)
check('T32', '非待审批会议重复审批返回 400', j.get('code') == 400 and '只有待审批' in j.get('message', ''), j.get('message'))

_, j = call('PUT', f'/meetings/{nid}', {'title': '已通过会议再改', 'meetingType': '项目会议', 'roomId': 1,
                                        'startTime': '2027-01-15T10:00:00', 'endTime': '2027-01-15T11:00:00', 'expectNum': 5}, token=admin)
check('T33', '已通过会议不可修改', j.get('code') == 400, j.get('message'))

other = login('C001', 'C001')['data']['token']
_, j = call('PUT', f'/meetings/{nid}/cancel', token=other)
check('T34', '非发起人普通工作人员取消会议返回 403', j.get('code') == 403 and '本人发起' in j.get('message', ''), j.get('message'))

# 驳回分支
_, j = call('POST', '/meetings', {'title': '驳回分支测试会议', 'meetingType': '培训', 'roomId': 3,
                                  'startTime': '2027-01-18T09:00:00', 'endTime': '2027-01-18T10:00:00', 'expectNum': 10}, token=user)
_, jb = call('GET', '/meetings/byOptions?keyword=驳回分支测试会议', token=admin)
rid = (jb.get('data') or [{}])[0].get('meetingId')
_, j = call('PUT', f'/meetings/{rid}/reject?opinion=时间与全员会冲突', token=admin)
_, jn = call('GET', f'/notices?filterId={rid}', token=admin)
_, jd = call('GET', f'/meetings/{rid}', token=admin)
check('T35', '驳回流程写入驳回状态且不发通知', j.get('code') == 200 and jd['data']['meetingStatus'] == '已驳回'
      and len([x for x in (jn.get('data') or []) if x.get('meetingId') == rid]) == 0, j.get('message'))

# ---------- 参会邀请、签到联动 ----------
_, j = call('POST', '/participants', {'meetingId': nid, 'userId': 10}, token=admin)
_, jadm = call('POST', '/participants', {'meetingId': nid, 'userId': 6}, token=admin)
check('T36', '邀请普通工作人员成功，管理员账号不可被邀请', j.get('code') == 200 and '已发送' in str(j.get('data', ''))
      and jadm.get('code') == 400 and '管理员' in jadm.get('message', ''),
      str(j.get('data')) + ' / ' + str(jadm.get('message')))

_, j = call('POST', '/participants', {'meetingId': nid, 'userId': 10}, token=admin)
check('T37', '重复邀请返回 400', j.get('code') == 400 and '已在参会名单' in j.get('message', ''), j.get('message'))

_, j = call('POST', '/participants', {'meetingId': nid}, token=admin)
check('T38', '邀请缺少用户编号 @NotNull 拦截', j.get('code') == 400 and '参会用户不能为空' in j.get('message', ''), j.get('message'))

_, jp = call('GET', f'/participants?meetingId={nid}&userId=10', token=admin)
pid = (jp.get('data') or [{}])[0].get('participantId')
_, j = call('PUT', f'/participants/{pid}/checkin', token=user)
check('T39', '普通工作人员替他人签到返回 403', j.get('code') == 403 and '本人签到' in j.get('message', ''), j.get('message'))

_, j = call('PUT', f'/participants/{pid}/checkin', token=admin)
_, jp2 = call('GET', f'/participants/{pid}', token=admin)
pd = jp2.get('data') or {}
_, jc = call('GET', f'/checkins?filterId={nid}', token=admin)
check('T40', '签到写流水且触发器自动确认参会', j.get('code') == 200 and pd.get('attendStatus') == '已确认'
      and pd.get('checkinTime') is not None and any(c.get('userId') == 10 and c.get('meetingId') == nid for c in (jc.get('data') or [])),
      f"status={pd.get('attendStatus')}, checkinTime={pd.get('checkinTime')}")

_, j = call('PUT', f'/participants/{pid}/checkin', token=admin)
check('T41', '同一参会人重复签到返回 400', j.get('code') == 400 and '已签到' in j.get('message', ''), j.get('message'))

# ---------- 反馈 @Valid 与唯一约束 ----------
ten = login('F002', 'F002')['data']['token']   # F002 普通工作人员，已被邀请参会并签到
_, j = call('POST', '/feedbacks', {'meetingId': nid, 'userId': 10, 'rating': 6, 'comment': '评分超范围'}, token=ten)
check('T42', '反馈评分 6 触发 @Max', j.get('code') == 400 and '最高为 5' in j.get('message', ''), j.get('message'))

_, j = call('POST', '/feedbacks', {'meetingId': nid, 'userId': 10, 'rating': 5, 'comment': '组织有序'}, token=ten)
_, j2 = call('POST', '/feedbacks', {'meetingId': nid, 'userId': 10, 'rating': 4, 'comment': '重复提交'}, token=ten)
_, jadm = call('POST', '/feedbacks', {'meetingId': nid, 'userId': 10, 'rating': 5, 'comment': '管理员代评'}, token=admin)
check('T43', '反馈新增成功与唯一约束拦截，管理员不可代提交反馈', j.get('code') == 200 and j2.get('code') == 400
      and '唯一约束' in j2.get('message', '') and jadm.get('code') == 403 and '管理员' in jadm.get('message', ''),
      f"{j.get('message')} / {j2.get('message')} / {jadm.get('message')}")

# ---------- 用户 BCrypt ----------
_, j = call('POST', '/users', {'userName': '接口测试员', 'userPhone': '13899990099', 'userRole': '普通工作人员',
                               'deptId': 1, 'userEmail': 'tester@example.com'}, token=sysadmin)
_, jl = call('POST', '/auth/login', {'phone': '13899990099', 'password': '123456'})
check('T44', '新增用户默认密码 123456 以 BCrypt 入库并可登录', j.get('code') == 200 and jl.get('code') == 200, jl.get('message'))

_, j = call('GET', '/users?', token=sysadmin)
u99 = [u for u in (j.get('data') or []) if u.get('userPhone') == '13899990099']
check('T45', '用户查询接口不返回密码哈希', len(u99) == 1 and 'userPWD' not in u99[0], str(list(u99[0].keys()) if u99 else []))

_, j = call('PUT', f"/users/{u99[0]['userId']}" if u99 else '/users/0',
            {'userName': '接口测试员', 'userPhone': '13899990099', 'userRole': '普通工作人员', 'deptId': 1,
             'userEmail': 'tester@example.com', 'userPWD': 'abc12345'}, token=sysadmin)
_, jl2 = call('POST', '/auth/login', {'phone': '13899990099', 'password': 'abc12345'})
check('T46', '修改密码后新密码可登录', j.get('code') == 200 and jl2.get('code') == 200, jl2.get('message'))

_, j = call('POST', '/users', {'userName': '非法角色', 'userPhone': '13800000098', 'userRole': '超级管理员',
                               'deptId': 1}, token=sysadmin)
check('T47', '用户角色不合法触发 @Pattern', j.get('code') == 400 and '角色取值不合法' in j.get('message', ''), j.get('message'))

# ---------- 数据库约束与异常处理 ----------
_, j = call('DELETE', '/departments/1', token=sysadmin)
check('T48', '外键 RESTRICT 拦截删除有用户的部门', j.get('code') == 400 and ('关联' in j.get('message', '') or '约束' in j.get('message', '')), j.get('message'))

_, j = call('POST', '/rooms', {'roomName': '零容量测试会议室', 'building': '行政楼', 'floor': '1楼', 'capacity': 0,
                               'equipment': '白板', 'roomStatus': '可用'}, token=admin)
check('T49', 'CHECK 约束拦截容量为 0 的会议室', j.get('code') == 400 and 'CHECK' in j.get('message', ''), j.get('message'))

_, j = call('POST', '/departments', {'deptName': '行政部', 'deptDesc': '重复部门'}, token=sysadmin)
check('T50', '唯一约束拦截重复部门名称', j.get('code') == 400 and '唯一约束' in j.get('message', ''), j.get('message'))

_, j = call('GET', '/meetings/abc', token=admin)
check('T51', '路径参数类型不匹配返回 400', j.get('code') == 400 and '类型不正确' in j.get('message', ''), j.get('message'))

_, j = call('GET', '/meetings/page?pageNum=1&pageSize=5', token=admin)
_, j2 = call('GET', '/meetings/page?pageNum=2&pageSize=5', token=admin)
ids1 = [x['meetingId'] for x in (j.get('data') or {}).get('records', [])]
ids2 = [x['meetingId'] for x in (j2.get('data') or {}).get('records', [])]
check('T52', '分页第二页数据不重复', len(set(ids1) & set(ids2)) == 0 and len(ids2) == 5, f"{ids1} / {ids2}")

# ---------- 统计与视图 ----------
_, j = call('GET', '/dashboard/overview', token=admin)
d = j.get('data') or {}
check('T53', '总览统计接口', j.get('code') == 200 and d.get('meetingTotal', 0) >= 20 and d.get('roomTotal') == 18
      and d.get('userTotal', 0) >= 31, str(d))

_, j = call('GET', '/dashboard/room-usage', token=admin)
check('T54', '视图 v_room_usage 统计', j.get('code') == 200 and len(j.get('data') or []) > 0, str((j.get('data') or [])[:1]))

_, j = call('GET', '/dashboard/attend-distribution', token=admin)
check('T55', '参会状态分布统计', j.get('code') == 200 and len(j.get('data') or []) >= 2, str(j.get('data')))

_, j = call('GET', '/doc.html')
check('T56', 'Knife4j 文档页面可访问', j is not None and (isinstance(j, dict) and 'raw' in j), 'knife4j')

# ---------- 健康检查、注册与 VO 查询 ----------
_, j = call('GET', '/health')
check('T57', '健康检查接口免登录可访问', j.get('code') == 200 and (j.get('data') or {}).get('status') == 'UP'
      and (j.get('data') or {}).get('database') == 'UP', str(j.get('data')))

_, j = call('POST', '/auth/register', {'userName': '注册测试员', 'phone': '13899990088',
                                        'password': 'reg12345', 'deptId': 2, 'userEmail': 'reg88@example.com'})
_, jreg = call('POST', '/auth/login', {'phone': '13899990088', 'password': 'reg12345'})
check('T58', '注册成功且密码 BCrypt 入库后可登录', j.get('code') == 200 and jreg.get('code') == 200
      and (jreg.get('data') or {}).get('userRole') == '普通工作人员', str(j.get('message')))

_, j = call('POST', '/auth/register', {'userName': '重复手机号', 'phone': '13899990088',
                                        'password': 'reg12345', 'deptId': 2})
check('T59', '重复手机号注册返回 400', j.get('code') == 400 and '已注册' in j.get('message', ''), j.get('message'))

_, j = call('POST', '/auth/register', {'userName': '弱密码', 'phone': '13899990087',
                                        'password': '123', 'deptId': 2})
check('T60', '注册密码过短触发 @Size', j.get('code') == 400 and '6~32' in j.get('message', ''), j.get('message'))

_, j = call('GET', '/users', token=sysadmin)
u88 = [u for u in (j.get('data') or []) if u.get('userPhone') == '13899990088']
check('T61', '注册用户入库且列表不返回密码哈希', len(u88) == 1 and u88[0].get('userRole') == '普通工作人员'
      and 'userPWD' not in u88[0], str(u88[0] if u88 else None))

_, j = call('GET', '/meetings/1/detail', token=admin)
d = j.get('data') or {}
check('T62', '会议详情 VO 多表关联查询', j.get('code') == 200 and d.get('roomName') == '第三会议室'
      and d.get('organizerName') == 'A001' and d.get('deptName') == '行政部' and d.get('capacity') == 100,
      str({k: d.get(k) for k in ('meetingId', 'roomName', 'organizerName', 'deptName', 'capacity')}))

_, j = call('GET', '/meetings/2/detail', token=user)
d2 = j.get('data') or {}
check('T63', '普通工作人员可查看本人参与的会议详情 VO', j.get('code') == 200 and d2.get('roomName') == '第一会议室'
      and d2.get('organizerName') == 'B001', str(d2.get('roomName')))

_, j = call('GET', '/meetings/14/detail', token=user)
check('T64', '普通工作人员查看无关会议详情 VO 返回 403', j.get('code') == 403, j.get('message'))

_, j = call('GET', '/meetings/1/status-logs', token=admin)
logs = j.get('data') or []
check('T65', '状态变更日志记录处理人、时间与备注', j.get('code') == 200 and len(logs) >= 2
      and logs[0]['fromStatus'] is None and logs[0]['toStatus'] == '待审批'
      and logs[0]['operatorName'] == 'A001' and logs[0]['operTime']
      and logs[1]['toStatus'] == '已通过' and logs[1]['operatorName'] == 'admin'
      and '同意' in (logs[1].get('remark') or ''), str(logs[:1]))

_, j = call('GET', '/meetings/13/status-logs', token=admin)
logs13 = j.get('data') or []
check('T66', '取消分支写入状态日志', j.get('code') == 200 and len(logs13) == 2
      and logs13[-1]['toStatus'] == '已取消' and logs13[-1]['operatorName'] == 'J001', str(logs13[-1] if logs13 else None))

_, j = call('GET', '/participants/detail?meetingId=1', token=admin)
pv = j.get('data') or []
check('T67', '参会明细 VO 视图联表查询', j.get('code') == 200 and len(pv) >= 3 and pv[0].get('title') == '2026 年度工作总结会'
      and pv[0].get('userName') and pv[0].get('userPhone')
      and any(x.get('hasCheckin') in (True, 1, '1') for x in pv), str(pv[:1]))

_, j = call('GET', '/approvals/detail?meetingId=1', token=admin)
av = j.get('data') or []
check('T68', '审批明细 VO 视图联表查询', j.get('code') == 200 and len(av) == 1 and av[0].get('title') == '2026 年度工作总结会'
      and av[0].get('approverName') == 'admin' and av[0].get('approvalResult') == '通过', str(av[:1]))

_, j = call('GET', '/dashboard/room-usage', token=admin)
rv = j.get('data') or []
check('T69', '会议室使用统计返回 RoomUsageVO', j.get('code') == 200 and len(rv) == 18
      and all(k in rv[0] for k in ('roomId', 'roomName', 'capacity', 'meetingCount', 'approvedCount')), str(rv[:1]))

# ---------- 状态流转：结束、取消与非法流转 ----------
_, j = call('GET', f'/meetings/{nid}/status-logs', token=admin)
nlogs = j.get('data') or []
check('T70', '新建并审批的会议有完整状态轨迹', len(nlogs) == 2 and nlogs[0]['toStatus'] == '待审批'
      and nlogs[1]['toStatus'] == '已通过' and nlogs[1]['remark'] == '同意，请提前调试设备', str(nlogs))

_, j = call('PUT', f'/meetings/{nid}/finish', token=admin)
_, jd = call('GET', f'/meetings/{nid}', token=admin)
_, jl = call('GET', f'/meetings/{nid}/status-logs', token=admin)
last = (jl.get('data') or [])[-1]
check('T71', '已通过会议结束变为已结束并记录日志', j.get('code') == 200 and (jd.get('data') or {}).get('meetingStatus') == '已结束'
      and last.get('fromStatus') == '已通过' and last.get('toStatus') == '已结束' and last.get('operatorName') == 'admin', j.get('message'))

_, j = call('PUT', '/meetings/3/finish', token=admin)
check('T72', '待审批会议不能直接结束', j.get('code') == 400 and '只有已通过' in j.get('message', ''), j.get('message'))

_, j = call('PUT', '/meetings/12/cancel', token=sysadmin)
check('T73', '已驳回会议不能取消', j.get('code') == 400 and '待审批或已通过' in j.get('message', ''), j.get('message'))

_, j = call('PUT', f'/meetings/{nid}/cancel', token=admin)
check('T74', '已结束会议不能取消', j.get('code') == 400 and '已结束或已取消' in j.get('message', ''), j.get('message'))

_, j = call('POST', '/meetings', {'title': '结束权限测试会议', 'meetingType': '部门会议', 'roomId': 4,
                                  'startTime': '2027-03-01T10:00:00', 'endTime': '2027-03-01T11:00:00', 'expectNum': 4}, token=other)
_, jq = call('GET', '/meetings/byOptions?keyword=结束权限测试会议', token=admin)
fid = (jq.get('data') or [{}])[0].get('meetingId')
call('PUT', f'/meetings/{fid}/approve', token=admin)
_, j = call('PUT', f'/meetings/{fid}/finish', token=user)
check('T75', '普通工作人员不能结束他人发起的会议', j.get('code') == 403 and '本人发起' in j.get('message', ''), j.get('message'))

# 取消本人待审批会议，触发器发取消通知
_, j = call('POST', '/meetings', {'title': '待取消的测试会议', 'meetingType': '部门会议', 'roomId': 4,
                                  'startTime': '2027-02-05T09:00:00', 'endTime': '2027-02-05T10:00:00', 'expectNum': 4}, token=user)
_, jq = call('GET', '/meetings/byOptions?keyword=待取消的测试会议', token=admin)
cid = (jq.get('data') or [{}])[0].get('meetingId')
_, j = call('PUT', f'/meetings/{cid}/cancel', token=user)
_, jd = call('GET', f'/meetings/{cid}', token=admin)
_, jn = call('GET', f'/notices?filterId={cid}', token=admin)
_, jl = call('GET', f'/meetings/{cid}/status-logs', token=admin)
clogs = jl.get('data') or []
check('T76', '取消流程写入状态日志并触发取消通知', j.get('code') == 200 and (jd.get('data') or {}).get('meetingStatus') == '已取消'
      and any(x.get('noticeType') == '取消通知' for x in (jn.get('data') or []))
      and len(clogs) == 2 and clogs[-1]['toStatus'] == '已取消', str(clogs))

# ---------- 并发预约：同一会议室同一时段同时提交 ----------
import threading
barrier = threading.Barrier(2)
conc_result = []
def conc_create(title):
    barrier.wait()
    code, resp = call('POST', '/meetings', {'title': title, 'meetingType': '项目会议', 'roomId': 10,
                                             'startTime': '2027-02-10T10:00:00', 'endTime': '2027-02-10T11:00:00',
                                             'expectNum': 6}, token=user)
    conc_result.append((code, resp.get('code'), resp.get('message')))
threads = [threading.Thread(target=conc_create, args=(f'并发预约测试{i}',)) for i in (1, 2)]
for t in threads:
    t.start()
for t in threads:
    t.join()
_, jq = call('GET', '/meetings/byOptions?keyword=并发预约测试', token=admin)
saved = jq.get('data') or []
codes = sorted([r[1] for r in conc_result])
check('T77', '并发预约同一会议室仅一笔成功', codes == [200, 400] and len(saved) == 1
      and any('已被预约' in (r[2] or '') for r in conc_result), f"{conc_result} saved={len(saved)}")

# ---------- 导出 CSV ----------
def raw_get(path, token=None):
    req = urllib.request.Request(BASE + path, method='GET')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            return r.status, r.headers.get('Content-Type', ''), r.read().decode('utf-8-sig')
    except urllib.error.HTTPError as e:
        return e.code, '', e.read().decode('utf-8', errors='ignore')

_, jc = call('GET', '/meetings', token=admin)
st, ctype, body = raw_get('/meetings/export', token=admin)
lines = [x for x in body.splitlines() if x.strip()]
check('T78', '会议列表导出 CSV 且与查询结果一致', st == 200 and 'text/csv' in ctype
      and lines[0].startswith('meetingId,title,meetingType')
      and len(lines) - 1 == len(jc.get('data') or []) and '2026 年度工作总结会' in body,
      f"status={st} rows={len(lines) - 1}")

st, _, body = raw_get('/meetings/export')
check('T79', '未登录导出被拦截返回 401', st == 200 and '401' in body and '未携带 Token' in body, body[:80])

# ---------- 我的消息：参会邀请在本人消息中确认与签到 ----------
_, j = call('POST', '/meetings', {'title': '消息确认闭环测试会议', 'meetingType': '部门会议', 'roomId': 11,
                                  'startTime': '2027-06-01T10:00:00', 'endTime': '2027-06-01T11:00:00',
                                  'expectNum': 5}, token=user)
_, jq = call('GET', '/meetings/byOptions?keyword=消息确认闭环测试会议', token=admin)
mid2 = (jq.get('data') or [{}])[0].get('meetingId')
call('PUT', f'/meetings/{mid2}/approve', token=admin)
call('POST', '/participants', {'meetingId': mid2, 'userId': 8}, token=user)
seven = login('E001', 'E001')['data']['token']
_, jm = call('GET', '/messages', token=seven)
inv = [m for m in (jm.get('data') or []) if m.get('messageType') == '参会邀请' and m.get('meetingId') == mid2]
im = inv[0] if inv else {}
check('T80', '被邀请人消息中可见参会邀请及待确认状态与会议状态', jm.get('code') == 200 and len(inv) == 1
      and im.get('attendStatus') == '待确认' and im.get('meetingStatus') == '已通过'
      and im.get('participantId') is not None and im.get('isRead') in (0, '0')
      and '铃铛' in (im.get('content') or ''), str(im))

_, j = call('PUT', f"/messages/{im.get('messageId')}/confirm", token=other)
check('T81', '非本人不能操作他人的参会邀请消息', j.get('code') == 403 and '本人的消息' in j.get('message', ''), j.get('message'))

_, j = call('PUT', f"/messages/{im.get('messageId')}/confirm", token=seven)
_, jm2 = call('GET', '/messages', token=seven)
im2 = [m for m in (jm2.get('data') or []) if m.get('messageId') == im.get('messageId')][0]
check('T82', '在消息中确认出席并自动标为已读', j.get('code') == 200 and im2.get('attendStatus') == '已确认'
      and im2.get('isRead') in (1, '1'), f"{j.get('message')} / {im2.get('attendStatus')}")

_, j = call('PUT', f"/messages/{im.get('messageId')}/checkin", token=seven)
_, jm3 = call('GET', '/messages', token=seven)
im3 = [m for m in (jm3.get('data') or []) if m.get('messageId') == im.get('messageId')][0]
_, j2 = call('PUT', f"/messages/{im.get('messageId')}/checkin", token=seven)
check('T83', '在消息中现场签到并回填签到时间，重复签到被拦截', j.get('code') == 200
      and im3.get('checkinTime') is not None and j2.get('code') == 400 and '已签到' in j2.get('message', ''),
      f"{im3.get('checkinTime')} / {j2.get('message')}")

_, jp7 = call('GET', '/participants?pageSize=200', token=seven)
rows7 = jp7.get('data') or []
_, jp1 = call('GET', '/participants?pageSize=200', token=user)
rows1 = jp1.get('data') or []
pid2 = im3.get('participantId')
_, jd = call('GET', f'/participants/{pid2}', token=seven)
check('T84', '参会人员按“我邀请的人”隔离：被邀请人看不到别人的邀请列表，发起人可见且状态已确认',
      not any(x.get('meetingId') == mid2 and x.get('userId') == 8 for x in rows7)
      and any(x.get('meetingId') == mid2 and x.get('userId') == 8 and x.get('attendStatus') == '已确认' for x in rows1)
      and jd.get('code') == 403 and '本人发起' in jd.get('message', ''),
      f"007own={any(x.get('meetingId') == mid2 for x in rows7)}, detail={jd.get('message')}")

_, jmAdmin = call('GET', '/messages', token=admin)
_, jcAdmin = call('GET', '/messages/unread-count', token=admin)
check('T85', '管理员不接收会议消息，消息接口返回 403', jmAdmin.get('code') == 403 and jcAdmin.get('code') == 403
      and '管理员' in jmAdmin.get('message', ''), f"{jmAdmin.get('message')} / {jcAdmin.get('message')}")

# ---------- 三种角色：部门管理员 ----------
one = login('A001', 'A001')['data']['token']
dept1 = login('AAA', 'AAA')['data']['token']
dept2 = login('BBB', 'BBB')['data']['token']

_, j = call('POST', '/meetings', {'title': '部门管理员审批测试会议', 'meetingType': '部门会议', 'roomId': 2,
                                  'startTime': '2027-07-01T10:00:00', 'endTime': '2027-07-01T11:00:00',
                                  'expectNum': 8}, token=one)
_, jq = call('GET', '/meetings/byOptions?keyword=部门管理员审批测试会议', token=admin)
mid3 = (jq.get('data') or [{}])[0].get('meetingId')
_, ja = call('PUT', f'/meetings/{mid3}/approve', token=dept1)
_, jad = call('GET', f'/meetings/{mid3}', token=admin)
check('T86', '部门管理员可以审批本部门成员发起的会议',
      ja.get('code') == 200 and (jad.get('data') or {}).get('meetingStatus') == '已通过',
      f"{ja.get('message')} / {(jad.get('data') or {}).get('meetingStatus')}")

_, j = call('POST', '/meetings', {'title': '部门管理员越权预约', 'meetingType': '部门会议', 'roomId': 2,
                                  'startTime': '2027-07-02T10:00:00', 'endTime': '2027-07-02T11:00:00',
                                  'expectNum': 8}, token=dept1)
check('T87', '部门管理员不能发起会议预约', j.get('code') == 403 and '只读' in j.get('message', ''), j.get('message'))

_, j = call('POST', '/meetings', {'title': '跨部门审批测试会议', 'meetingType': '部门会议', 'roomId': 7,
                                  'startTime': '2027-07-03T10:00:00', 'endTime': '2027-07-03T11:00:00',
                                  'expectNum': 8}, token=login('B001', 'B001')['data']['token'])
_, jq = call('GET', '/meetings/byOptions?keyword=跨部门审批测试会议', token=admin)
mid4 = (jq.get('data') or [{}])[0].get('meetingId')
_, jx = call('PUT', f'/meetings/{mid4}/approve', token=dept1)
check('T88', '部门管理员不能审批其他部门发起的会议', jx.get('code') == 403 and '本部门' in jx.get('message', ''),
      jx.get('message'))

_, ju1 = call('GET', '/users', token=dept1)
_, jd1 = call('GET', '/departments', token=dept1)
check('T89', '部门管理员只能查看本部门用户与部门',
      ju1.get('code') == 200 and len(ju1.get('data') or []) > 0
      and all(u.get('deptId') == 1 for u in (ju1.get('data') or []))
      and jd1.get('code') == 200 and len(jd1.get('data') or []) == 1,
      f"users={len(ju1.get('data') or [])}, depts={len(jd1.get('data') or [])}")

_, jm1 = call('GET', '/messages', token=dept1)
_, jl1 = call('GET', '/logs', token=dept1)
_, jp1 = call('GET', '/meetings', token=dept1)
pm = jp1.get('data') or []
check('T90', '部门管理员不接收会议消息、无操作日志权限，会议列表按本部门隔离',
      jm1.get('code') == 403 and jl1.get('code') == 403
      and jp1.get('code') == 200 and any(m.get('meetingId') == mid3 for m in pm)
      and any(m.get('meetingId') == 21 for m in pm)
      and not any(m.get('meetingId') in (22, mid4) for m in pm),
      f"msg={jm1.get('message')}, log={jl1.get('message')}, meetings={len(pm)}")

# 汇总
failed = [r for r in RESULTS if not r[2]]
print('\nTOTAL', len(RESULTS), 'PASS', len(RESULTS) - len(failed), 'FAIL', len(failed))
if failed:
    for f in failed:
        print('FAILED:', f)
import os
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'api_test_results.json')
json.dump([{'id': c, 'name': n, 'pass': p, 'detail': d} for c, n, p, d in RESULTS],
          open(OUT, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
