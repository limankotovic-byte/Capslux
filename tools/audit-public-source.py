#!/usr/bin/env python3
"""Conservative public snapshot checks, not a complete secret scanner."""
import re
import subprocess
from pathlib import Path

root = Path(__file__).resolve().parents[1]
tracked = subprocess.check_output(["git", "ls-files", "-z"], cwd=root).decode().split("\0")
forbidden = re.compile(r"(^|/)(keystore\.properties|\.env(?:\..*)?|.*\.(?:jks|keystore|p12|pfx|pem|key|apk|aab|log))$", re.I)
private = re.compile(r"-----BEGIN (?:RSA |EC |OPENSSH |ENCRYPTED )?PRIVATE KEY-----|(?:ghp_|github_pat_)[A-Za-z0-9_]{20,}|https://github\.com/limankotovic-byte/kapslux(?:/|[\"'\s]|$)")
errors = []
for name in filter(None, tracked):
    if forbidden.search(name) or name.startswith("service/accessories/"):
        errors.append(f"Restricted path: {name}")
    if name == "tools/audit-public-source.py":
        continue
    path = root / name
    if path.suffix in {".kt", ".kts", ".xml", ".md", ".yml", ".yaml", ".py", ".sh", ".toml", ".properties", ".txt"}:
        if private.search(path.read_text(encoding="utf-8", errors="replace")):
            errors.append(f"Potential private link or credential in {name}")
for error in errors:
    print("ERROR:", error)
print(f"Checked {len(tracked) - 1} tracked paths; {len(errors)} findings.")
raise SystemExit(bool(errors))
