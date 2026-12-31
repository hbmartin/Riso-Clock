"""Verify identity on repeat runs. The template generator has been removed."""
import argparse
import hashlib
import json
import os
import sys
from pathlib import Path

parser = argparse.ArgumentParser()
if sys.argv[1:] == ["--rollback"]:
    backup = Path(".riso-init/before/scripts/init_project.py")
    if (not backup.is_file() or backup.resolve() != backup.absolute()
            or hashlib.sha256(backup.read_bytes()).hexdigest() != "294d50dc4de670012fcc69e92674a500a6be4bd52aed5070f3ec0da16b17c3ce"):
        parser.error("No intact interrupted initialization to roll back.")
    os.execv(sys.executable, [sys.executable, "-I", "-B", str(backup), "--rollback"])

parser.add_argument("--name", required=True)
parser.add_argument("--package", required=True)
parser.add_argument("--sample", choices=["empty"])
parser.add_argument("--dry-run", action="store_true")
args = parser.parse_args()
saved = json.loads(Path(".riso.json").read_text(encoding="utf-8"))
if (args.name, args.package) != (saved["name"], saved["package"]):
    parser.error("Already initialized with a different identity. No files changed.")
print("Already initialized")
