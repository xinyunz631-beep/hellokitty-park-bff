#!/usr/bin/env python3
"""Add the HelloKitty Feishu release notification trap to a Jenkins freestyle job."""

from __future__ import annotations

import argparse
import shutil
import time
import xml.etree.ElementTree as ET
from pathlib import Path


MARKER = "# BEGIN HELLOKITTY FEISHU RELEASE ALERT"
SNIPPET = """\
# BEGIN HELLOKITTY FEISHU RELEASE ALERT
ALERT_BUILD_STARTED_AT=$(date +%s)
release_notify() {
  rc=$?
  trap - EXIT
  set +e
  DEPLOY_ENV=UAT python3 /opt/hellokitty-park/alerting/jenkins_notify.py \
    --exit-code "$rc" \
    --started-at "$ALERT_BUILD_STARTED_AT" || true
  exit "$rc"
}
trap release_notify EXIT
# END HELLOKITTY FEISHU RELEASE ALERT
"""


def patch(path: Path) -> Path | None:
    tree = ET.parse(path)
    root = tree.getroot()
    command = root.find("./builders/hudson.tasks.Shell/command")
    if command is None or command.text is None:
        raise RuntimeError("Jenkins shell command was not found")
    if MARKER in command.text:
        return None
    anchor = "set -euo pipefail\n"
    if anchor not in command.text:
        raise RuntimeError("Expected shell strict-mode anchor was not found")

    backup = path.with_name(f"{path.name}.bak-{time.strftime('%Y%m%d-%H%M%S')}-feishu-alert")
    shutil.copy2(path, backup)
    command.text = command.text.replace(anchor, f"{anchor}{SNIPPET}", 1)
    tree.write(path, encoding="UTF-8", xml_declaration=True)
    return backup


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("config", type=Path)
    args = parser.parse_args()
    backup = patch(args.config)
    if backup:
        print(f"patched; backup={backup}")
    else:
        print("already-patched")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
