#!/usr/bin/env python3
"""Block edits to Flyway migrations that are already tracked by Git."""

import json
import os
import subprocess
import sys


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
    if data.get("tool_name") not in ("Edit", "Write", "MultiEdit"):
        return

    tool_input = data.get("tool_input") or {}
    file_path = tool_input.get("file_path") or tool_input.get("path")
    if not file_path:
        return

    root = os.environ.get("CLAUDE_PROJECT_DIR") or os.path.abspath(
        os.path.join(os.path.dirname(__file__), "..", "..")
    )
    migration_dir = os.path.realpath(os.path.join(root, "src", "main", "resources", "db", "migration"))
    if not os.path.isabs(file_path):
        file_path = os.path.join(root, file_path)
    real_path = os.path.realpath(file_path)

    if os.path.commonpath([real_path, migration_dir]) != migration_dir:
        return
    if not real_path.endswith(".sql"):
        return

    relative_path = os.path.relpath(real_path, root)
    result = subprocess.run(
        ["git", "-C", root, "ls-files", "--error-unmatch", "--", relative_path],
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL
    )
    if result.returncode == 0:
        deny("已跟踪的 Flyway 迁移文件不可修改；请新增 V{n}__*.sql 版本。")


if __name__ == "__main__":
    main()
