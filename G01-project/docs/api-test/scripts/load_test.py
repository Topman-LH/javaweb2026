# -*- coding: utf-8 -*-
"""并发与性能测试脚本：服务需已启动在 8083，数据库为初始数据。

做三件事：
1. 读接口压测：20、50 并发下请求会议列表、参会明细、房间使用统计、状态日志、会议详情，统计 QPS、平均/95 分位/最大耗时与错误数。
2. 并发预约冲突：20 个线程同时对同一会议室同一时段发起预约，应该只成功 1 个，其余 19 个返回业务码 400“时间冲突”。
3. N+1 对比：旧做法（拉参会列表后逐个查用户）与新做法（一次调用 /participants/detail 视图 VO）的耗时对比。
结果输出到同目录 load_test_results.json。
运行：进入 docs/api-test/scripts 后执行 python load_test.py
"""
import concurrent.futures as cf
import json
import os
import statistics
import time
import urllib.error
import urllib.request
from urllib.parse import quote

BASE = 'http://localhost:8083/api'
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'load_test_results.json')


def call(method, path, body=None, token=None, timeout=20):
    data = json.dumps(body, ensure_ascii=False).encode('utf-8') if body is not None else None
    req = urllib.request.Request(BASE + quote(path, safe='/?&=%,:'), data=data, method=method)
    req.add_header('Content-Type', 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    t0 = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            raw = r.read().decode('utf-8')
            code = r.status
    except urllib.error.HTTPError as e:
        raw = e.read().decode('utf-8')
        code = e.code
    ms = (time.perf_counter() - t0) * 1000
    try:
        js = json.loads(raw)
    except Exception:
        js = {'raw': raw[:100]}
    return code, js, ms


def login(account, password='111111'):
    _, j, _ = call('POST', '/auth/login', {'phone': account, 'password': password})
    return j['data']['token']


def percentile(values, p):
    s = sorted(values)
    k = max(0, min(len(s) - 1, int(round(p * (len(s) - 1)))))
    return s[k]


def load_test(name, path, token, concurrency, total):
    # 预热，避免把 JIT 与连接建立的耗时算进结果
    for _ in range(10):
        call('GET', path, token=token)
    lat, errors, bad_code = [], 0, 0
    t0 = time.perf_counter()
    with cf.ThreadPoolExecutor(max_workers=concurrency) as ex:
        futs = [ex.submit(call, 'GET', path, None, token) for _ in range(total)]
        for f in cf.as_completed(futs):
            code, js, ms = f.result()
            lat.append(ms)
            if code != 200 or not isinstance(js, dict):
                errors += 1
            elif 'code' in js and js.get('code') != 200:
                bad_code += 1
    wall = time.perf_counter() - t0
    row = {
        'name': name, 'path': path, 'concurrency': concurrency, 'requests': total,
        'wall_s': round(wall, 3), 'qps': round(total / wall, 1),
        'avg_ms': round(statistics.mean(lat), 1), 'p95_ms': round(percentile(lat, 0.95), 1),
        'max_ms': round(max(lat), 1), 'http_errors': errors, 'biz_errors': bad_code,
    }
    print(json.dumps(row, ensure_ascii=False))
    return row


def conflict_test(admin, user, n=20):
    payload = {'title': '并发冲突验证', 'meetingType': '部门会议', 'roomId': 2,
               'startTime': '2027-12-26T09:00:00', 'endTime': '2027-12-26T10:00:00',
               'expectNum': 5, 'remark': 'load_test 并发冲突'}
    ok, conflict, other = [], [], []
    with cf.ThreadPoolExecutor(max_workers=n) as ex:
        futs = [ex.submit(call, 'POST', '/meetings', payload, user) for _ in range(n)]
        created_ids = []
        for f in cf.as_completed(futs):
            code, js, ms = f.result()
            if js.get('code') == 200:
                ok.append(ms)
            elif js.get('code') == 400 and ('冲突' in js.get('message', '') or '已被预约' in js.get('message', '')):
                conflict.append(ms)
            else:
                other.append((js.get('code'), js.get('message')))
    # 清理：按标题找到本次创建的会议并删除（状态日志随外键级联删除），恢复初始数据
    _, lst, _ = call('GET', '/meetings?status=' + quote('待审批'), token=admin)
    for m in (lst.get('data') or []):
        if m.get('title') == payload['title']:
            created_ids.append(m['meetingId'])
            call('DELETE', '/meetings/%d' % m['meetingId'], token=admin)
    res = {'concurrency': n, 'success': len(ok), 'conflict_400': len(conflict), 'other': other,
           'created_ids': created_ids, 'avg_ms_success': round(statistics.mean(ok), 1) if ok else None,
           'avg_ms_conflict': round(statistics.mean(conflict), 1) if conflict else None}
    print(json.dumps(res, ensure_ascii=False))
    return res


def n_plus_one(admin, rounds=20):
    # 旧做法：/participants?meetingId=1 取列表，再逐条 /users/{userId} 查姓名与部门
    old_lat, old_calls = [], 0
    for _ in range(rounds):
        t0 = time.perf_counter()
        _, js, _ = call('GET', '/participants?meetingId=1', token=admin)
        old_calls += 1
        rows = js.get('data') or []
        for r in rows:
            call('GET', '/users/%d' % r['userId'], token=admin)
            old_calls += 1
        old_lat.append((time.perf_counter() - t0) * 1000)
    # 新做法：一次 /participants/detail?meetingId=1，由视图 v_participant_detail 关联会议、用户与签到
    new_lat = []
    for _ in range(rounds):
        t0 = time.perf_counter()
        _, js, _ = call('GET', '/participants/detail?meetingId=1', token=admin)
        new_lat.append((time.perf_counter() - t0) * 1000)
    rows = len(rows)
    res = {
        'rows': rows,
        'rounds': rounds,
        'old_calls_per_round': old_calls // rounds,
        'old_avg_ms': round(statistics.mean(old_lat), 1),
        'new_calls_per_round': 1,
        'new_avg_ms': round(statistics.mean(new_lat), 1),
    }
    res['speedup'] = round(res['old_avg_ms'] / res['new_avg_ms'], 1)
    print(json.dumps(res, ensure_ascii=False))
    return res


if __name__ == '__main__':
    admin = login('admin', '111111')
    user = login('B002', 'B002')         # B002 普通工作人员，可发起预约
    report = {'time': time.strftime('%Y-%m-%d %H:%M:%S'), 'reads': [], 'conflict': None, 'n_plus_one': None}
    cases = [
        ('会议列表分页', '/meetings/page?page=1&pageSize=10'),
        ('会议列表条件筛选', '/meetings?status=' + quote('已通过')),
        ('参会明细视图 VO', '/participants/detail?page=1&pageSize=20'),
        ('房间使用统计视图', '/dashboard/room-usage'),
        ('会议状态日志', '/meetings/1/status-logs'),
        ('会议详情视图', '/meetings/1/detail'),
        ('会议导出 CSV', '/meetings/export'),
    ]
    for conc, total in ((20, 600), (50, 1000)):
        print('==== 并发 %d，每场景 %d 次请求 ====' % (conc, total))
        for name, path in cases:
            report['reads'].append(load_test(name, path, admin, conc, total))
    print('==== 并发预约冲突 ====')
    report['conflict'] = conflict_test(admin, user, 20)
    print('==== N+1 对比 ====')
    report['n_plus_one'] = n_plus_one(admin, 20)
    with open(OUT, 'w', encoding='utf-8') as f:
        json.dump(report, f, ensure_ascii=False, indent=2)
    print('saved', OUT)
