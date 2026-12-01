"""Small ADB UI helper for driving the app during hardware tests."""

from __future__ import annotations

import argparse
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent
REMOTE_XML = "/sdcard/__ui_dump.xml"
LOCAL_XML = ROOT / "__ui_dump.xml"


def adb(*args: str, binary: bool = False) -> str:
    result = subprocess.run(["adb", *args], capture_output=True)
    if result.returncode != 0:
        raise RuntimeError(result.stderr.decode("utf-8", errors="replace"))
    return result.stdout.decode("utf-8", errors="replace")


def nodes() -> list[dict]:
    adb("shell", "uiautomator", "dump", REMOTE_XML)
    adb("pull", REMOTE_XML, str(LOCAL_XML))
    tree = ET.parse(LOCAL_XML)
    result = []
    for node in tree.iter("node"):
        result.append(
            {
                "text": node.get("text", ""),
                "desc": node.get("content-desc", ""),
                "cls": node.get("class", ""),
                "clickable": node.get("clickable") == "true",
                "bounds": node.get("bounds", ""),
                "selected": node.get("selected") == "true",
            }
        )
    return result


def center(bounds: str) -> tuple[int, int]:
    part = bounds.strip("[]").split("][")
    x1, y1 = map(int, part[0].split(","))
    x2, y2 = map(int, part[1].split(","))
    return (x1 + x2) // 2, (y1 + y2) // 2


def find(needle: str) -> dict | None:
    items = nodes()
    for item in items:
        if needle in item["text"] or needle in item["desc"]:
            return item
    return None


def main() -> int:
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest="action", required=True)
    sub.add_parser("list")
    tap = sub.add_parser("tap")
    tap.add_argument("needle")
    tap.add_argument("--index", type=int, default=0)
    shot = sub.add_parser("shot")
    shot.add_argument("name", nargs="?", default="screen")
    sub.add_parser("find").add_argument("needle")
    key = sub.add_parser("key")
    key.add_argument("codes", nargs="+")
    typ = sub.add_parser("type")
    typ.add_argument("text")
    args = parser.parse_args()

    if args.action == "list":
        for item in nodes():
            if item["text"] or item["desc"] or item["clickable"]:
                print(
                    f"{'*[C]*' if item['clickable'] else '     '} "
                    f"text={ascii(item['text'])} desc={ascii(item['desc'])} bounds={item['bounds']}"
                )
    elif args.action == "tap":
        matches = [n for n in nodes() if args.needle in n["text"] or args.needle in n["desc"]]
        if not matches:
            print(f"NOT FOUND: {args.needle}", file=sys.stderr)
            return 1
        item = matches[args.index]
        x, y = center(item["bounds"])
        print(f"tapping {item['text'] or item['desc']!r} at {x},{y}")
        adb("shell", "input", "tap", str(x), str(y))
    elif args.action == "find":
        item = find(args.needle)
        print(item)
    elif args.action == "shot":
        target = ROOT / f"{args.name}.png"
        adb("shell", "screencap", "-p", "/sdcard/__shot.png")
        adb("pull", "/sdcard/__shot.png", str(target))
        print(target)
    elif args.action == "key":
        adb("shell", "input", "keyevent", *args.codes)
    elif args.action == "type":
        adb("shell", "input", "text", args.text)
    return 0


if __name__ == "__main__":
    sys.exit(main())
