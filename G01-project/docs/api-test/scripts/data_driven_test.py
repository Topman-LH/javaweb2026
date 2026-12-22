# -*- coding: utf-8 -*-
"""数据驱动测试脚本：从 test_data/data_driven_cases.csv 读取用例（登录与会议参数边界共 21 条，演示账号 admin/A001/K003），逐条调用接口并比对业务码与提示关键字。
运行：进入 docs/api-test/scripts 后执行 python data_driven_test.py（需服务已启动，数据库为初始种子数据；用例均为只读或必然失败，不写库）。
结果写入同目录 data_driven_results.json。本脚本是 90 项接口场景测试与 12 项 JUnit 之外的补充。
"""
import csv
import json
import os
import urllib.error
import urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
BASE = 'http://localhost:8083/api'


def call(method, path, body=None, token=None):
    data = json.dumps(body, ensure_ascii=False).encode('utf-8') if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header('Content-Type', 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            return json.loads(r.read().decode('utf-8'))
    except urllib.error.HTTPError as e:
        return json.loads(e.read().decode('utf-8'))


def main():
    login = call('POST', '/auth/login', {'phone': 'A001', 'password': 'A001'})   # 会议参数用例由普通工作人员发起，管理员不参与预约
    token = login['data']['token']
    results = []
    with open(os.path.join(HERE, 'test_data', 'data_driven_cases.csv'), encoding='utf-8-sig', newline='') as f:
        for row in csv.DictReader(f):
            payload = None
            try:
                payload = json.loads(row['payload'])
            except Exception:
                payload = row['payload']      # 非法 JSON 原样发送，验证反序列化异常
            js = call('POST', row['api'], payload, token if row['api'] == '/meetings' else None)
            ok = js.get('code') == int(row['expectedCode']) and row['expectedKeyword'] in (js.get('message') or '')
            results.append({'caseId': row['caseId'], 'api': row['api'], 'expectedCode': int(row['expectedCode']),
                            'actualCode': js.get('code'), 'message': js.get('message'), 'pass': ok})
            print('PASS' if ok else 'FAIL', row['caseId'], row['api'], '->', js.get('code'), js.get('message'))
    passed = sum(1 for r in results if r['pass'])
    out = os.path.join(HERE, 'data_driven_results.json')
    json.dump({'total': len(results), 'pass': passed, 'results': results}, open(out, 'w', encoding='utf-8'),
              ensure_ascii=False, indent=2)
    print('TOTAL', len(results), 'PASS', passed, 'FAIL', len(results) - passed)


if __name__ == '__main__':
    main()
