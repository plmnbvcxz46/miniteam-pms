"""
往一个已部署的后端里灌一套演示数据：一个项目、5 个带技能标签的演示成员、16 个任务（有已完成、进行中、逾期、
未分配的），再加几条讨论。用来看概览页的分配建议、关键路径、负载等。

只用标准库，通过接口写数据，用系统管理员账号登录。账号密码从环境变量读，不写在文件里：

    PMS_BASE   后端地址，如 http://47.108.234.233（路径 /api 由脚本补上）
    PMS_USER   系统管理员账号（默认 admin）
    PMS_PASS   系统管理员密码
    DEMO_PASS  演示成员的登录密码（不填就随机生成，结束时打印）

用法：PMS_BASE=... PMS_PASS=... python backend/scripts/seed_demo.py
同名演示项目已存在就直接退出，不会重复写。清理：在系统设置里删掉 demo_ 开头的账号，项目里先删任务再删项目。
"""

import json
import os
import secrets
import sys
import urllib.error
import urllib.request
from datetime import date, timedelta

BASE = os.environ.get("PMS_BASE", "").rstrip("/") + "/api"
PROJECT_NAME = "演示项目 · 校园二手交易平台"
opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))  # 关掉系统代理


def call(method, path, body=None, token=None):
    req = urllib.request.Request(
        BASE + path,
        method=method,
        data=json.dumps(body).encode("utf-8") if body is not None else None,
    )
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        data = json.loads(opener.open(req, timeout=30).read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        data = json.loads(e.read().decode("utf-8") or "{}")
    if data.get("code") != 200:
        sys.exit(f"{method} {path} 失败：{data.get('message')}")
    return data["data"]


MEMBERS = [
    ("demo_lin", "林一", ["Java", "MySQL", "Spring"]),
    ("demo_zhou", "周二", ["React", "TypeScript", "CSS"]),
    ("demo_chen", "陈三", ["测试", "Python", "Selenium"]),
    ("demo_wang", "王四", ["Java", "Redis", "支付"]),
    ("demo_zhao", "赵五", ["Figma", "UI", "CSS"]),
]

# key, 标题, 所需技能, 负责人(None 未分配 / "pm" 项目经理 / 成员账号), 状态, 计划开始距今天数, 工期, 重要度, 紧急度, 工时, 前置
TASKS = [
    ("t1", "需求调研与评审", [], "pm", "DONE", -21, 3, 4, 3, 24, []),
    ("t2", "数据库设计", ["MySQL"], "demo_lin", "DONE", -17, 3, 4, 3, 24, []),
    ("t3", "界面视觉稿", ["Figma", "UI"], "demo_zhao", "DONE", -17, 5, 3, 3, 40, []),
    ("t4", "用户登录接口", ["Java", "Spring"], "demo_lin", "DOING", -10, 4, 5, 4, 32, ["t2"]),
    ("t5", "商品发布页面", ["React", "TypeScript"], "demo_zhou", "DOING", -5, 6, 4, 3, 48, ["t3"]),
    ("t6", "订单服务", ["Java", "MySQL"], "demo_wang", "DOING", -3, 7, 5, 4, 56, ["t2"]),
    ("t7", "支付回调接口", ["Java", "支付"], None, "TODO", 0, 4, 5, 5, 32, ["t6"]),
    ("t8", "订单列表页", ["React"], None, "TODO", 1, 4, 3, 3, 32, ["t5"]),
    ("t9", "消息通知模块", ["Java", "Redis"], None, "TODO", 3, 3, 3, 2, 24, []),
    ("t10", "自动化测试脚本", ["Python", "Selenium"], None, "TODO", 4, 5, 4, 3, 40, ["t4"]),
    ("t11", "海报与图标设计", ["Figma"], None, "TODO", 2, 3, 2, 2, 24, []),
    ("t12", "压力测试", ["测试", "Python"], "demo_chen", "TODO", 8, 3, 4, 3, 24, ["t7"]),
    ("t13", "部署与监控", ["Docker"], None, "TODO", 10, 3, 4, 3, 24, ["t10"]),
    ("t14", "个人中心页面", ["React", "CSS"], "demo_zhou", "TODO", 3, 4, 2, 2, 32, ["t4"]),
    ("t15", "验收与上线", [], "pm", "TODO", 14, 2, 5, 3, 16, ["t12", "t13"]),
]

DISCUSSIONS = [
    ("demo_lin", "登录接口要不要加图形验证码", "目前只有账号密码，建议登录失败 3 次后要求验证码，大家看下。"),
    ("demo_wang", "支付回调的幂等怎么做", "微信会重复回调，我打算用订单号加状态做幂等，有没有更好的办法？"),
    ("pm", "本周五前完成登录接口", "登录接口已经超期，林一优先处理，有阻塞随时在这里说。"),
]


def main():
    if BASE == "/api" or not os.environ.get("PMS_PASS"):
        sys.exit("请先设置环境变量 PMS_BASE 和 PMS_PASS，用法见文件开头")
    admin = call(
        "POST",
        "/auth/login",
        {"username": os.environ.get("PMS_USER", "admin"), "password": os.environ["PMS_PASS"]},
    )["token"]
    if any(p["name"] == PROJECT_NAME for p in call("GET", "/projects", token=admin)):
        sys.exit("演示项目已经存在，没有重复写入")

    demo_pass = os.environ.get("DEMO_PASS") or secrets.token_urlsafe(9)
    role_id = next(r["id"] for r in call("GET", "/roles", token=admin) if r["code"] == "USER")
    today = date.today()
    project = call(
        "POST",
        "/projects",
        {
            "name": PROJECT_NAME,
            "description": "演示用：校园二手交易平台的开发项目，含已完成、进行中、逾期和待分配的任务。",
            "startDate": (today - timedelta(days=21)).isoformat(),
            "planEnd": (today + timedelta(days=24)).isoformat(),
        },
        admin,
    )
    pid = project["id"]

    user_ids = {}
    tokens = {"pm": admin}
    for username, real_name, skills in MEMBERS:
        user = call(
            "POST",
            "/users",
            {
                "username": username,
                "password": demo_pass,
                "realName": real_name,
                "roleId": role_id,
                "skillTags": skills,
                "weeklyCapacity": 40,
            },
            admin,
        )
        user_ids[username] = user["id"]
        call(
            "POST",
            f"/projects/{pid}/members",
            {"userId": user["id"], "projectRole": "TESTER" if username == "demo_chen" else "MEMBER", "canEditTask": False},
            admin,
        )
        tokens[username] = call("POST", "/auth/login", {"username": username, "password": demo_pass})["token"]

    task_ids = {}
    for key, title, skills, who, status, offset, days, imp, urg, hours, preds in TASKS:
        body = {
            "title": title,
            "requiredSkills": skills,
            "status": status,
            "planStart": (today + timedelta(days=offset)).isoformat(),
            "planDays": days,
            "importance": imp,
            "urgency": urg,
            "estHours": hours,
            "predecessorIds": [task_ids[p] for p in preds],
        }
        if who and who != "pm":
            body["assigneeId"] = user_ids[who]
        elif who == "pm":
            body["assigneeId"] = call("GET", "/auth/me", token=admin)["user"]["id"]
        task_ids[key] = call("POST", f"/projects/{pid}/tasks", body, admin)["id"]

    for who, title, content in DISCUSSIONS:
        call("POST", f"/projects/{pid}/discussions", {"title": title, "content": content}, tokens[who])

    print(f"完成：项目 {PROJECT_NAME}（id {pid}），{len(TASKS)} 个任务，{len(MEMBERS)} 个演示成员")
    print(f"演示成员账号 {', '.join(m[0] for m in MEMBERS)}，密码 {demo_pass}")


main()
