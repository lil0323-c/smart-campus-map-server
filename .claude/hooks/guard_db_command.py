#!/usr/bin/env python3
"""Block AI Bash commands that can bypass Flyway or mutate the database directly."""

import json
import re
import sys

MIGRATION_PATH = "src/main/resources/db/migration"

SQL_CLIENT = re.compile(r"(?i)(^|[\s;&|()])(mysql|mariadb|psql|sqlite3)(?=\s|$)")
EXECUTE_FLAG = re.compile(r"(?i)(^|\s)(-e|--execute)(\s|=|$)")
DYNAMIC_SQL = re.compile(r"(?i)(\$\(cat|\$\(<|\bsource\b)")
FORBIDDEN_SQL = re.compile(
    r"(?i)"
    r"(\balter\s+table\b|\bdrop\s+(table|database|index|user|view)\b|"
    r"\btruncate\s+(table|\w+)\b|\bcreate\s+(database|table|index|user|view)\b|"
    r"\brename\s+table\b|\binsert\s+into\b|\bdelete\s+from\b|"
    r"\bupdate\s+\S+\s+set\b|\breplace\s+into\b|"
    r"\bgrant\s+|\brevoke\s+|\bset\s+global\b|\bflush\s+privileges\b)"
)
MIGRATION_DESTROY = re.compile(
    r"(?i)\b(rm|mv|sed\s+-i|perl\s+-i|truncate|git\s+(rm|checkout|restore))\b"
)
FORCE_PUSH = re.compile(r"(?i)(--force(?!-with-lease)|-f\b)")
FORCE_WITH_LEASE = re.compile(r"(?i)--force-with-lease")
MAIN_REF = re.compile(r"(?i)(^|[\s:])main\b")


def deny(reason):
    print(json.dumps({
        "hookSpecificOutput": {
            "hookEventName": "PreToolUse",
            "permissionDecision": "deny",
            "permissionDecisionReason": reason
        }
    }, ensure_ascii=False))
    sys.exit(0)


def main():
    try:
        data = json.load(sys.stdin)
    except Exception:
        return
    if data.get("tool_name") != "Bash":
        return
    command = (data.get("tool_input") or {}).get("command") or ""
    if not command:
        return

    if MIGRATION_PATH in command and MIGRATION_DESTROY.search(command):
        deny("Flyway 迁移文件不可删除或原地修改；请新增迁移版本。")

    if re.search(r"(?i)\bgit\s+push\b", command):
        if FORCE_PUSH.search(command):
            deny("禁止裸强推（--force/-f）；feature 分支 rebase 后请用 --force-with-lease。")
        # --force-with-lease 放行给 settings.json 的 ask 层逐次确认；main 由 GitHub ruleset 服务端兜底
        if FORCE_WITH_LEASE.search(command) and MAIN_REF.search(command):
            deny("禁止对 main 强推；main 只能通过 PR 合并更新。")

    if re.search(r"(?i)\bmysqladmin\b", command):
        if not re.search(r"(?i)\b(ping|status|version|variables)\b", command):
            deny("AI 只允许执行 mysqladmin ping/status/version/variables。")

    if SQL_CLIENT.search(command):
        if not EXECUTE_FLAG.search(command):
            deny("AI 禁止使用交互式数据库客户端；只允许 mysql -e 'SELECT ...' 形式的只读查询。")
        if DYNAMIC_SQL.search(command):
            deny("无法静态检查动态 SQL；请改用明确的只读查询或迁移脚本。")
        if re.search(r"(?i)flyway_schema_history", command):
            deny("禁止读取或修改 flyway_schema_history；迁移状态只能由 Flyway 维护。")
        if FORBIDDEN_SQL.search(command):
            deny("AI 禁止通过数据库客户端执行 DDL/DML；表结构请新增 Flyway 迁移，数据请通过应用接口或人工确认的脚本处理。")

    if re.search(r"(?i)\bflyway\b", command) and re.search(
        r"(?i)\b(clean|repair|migrate|baseline|undo|run)\b", command
    ):
        deny("禁止通过 Flyway CLI 执行迁移；迁移由应用启动或发布流程执行。")


if __name__ == "__main__":
    main()
