import re
import xml.etree.ElementTree as ET
import sys

if len(sys.argv) < 2:
    print("Usage: python parse_ui.py <ui_xml>")
    sys.exit(1)

with open(sys.argv[1], 'r', encoding='utf-8', errors='replace') as f:
    content = f.read()

root = ET.fromstring(content)
for node in root.iter():
    text = node.get('text', '')
    clickable = node.get('clickable', '') == 'true'
    bounds = node.get('bounds', '')
    cls = node.get('class', '')
    if text and len(text) > 0:
        print(f"text='{text}' clickable={clickable} bounds={bounds} class={cls}")
