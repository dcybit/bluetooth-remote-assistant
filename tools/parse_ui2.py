import re
import xml.etree.ElementTree as ET
import sys

if len(sys.argv) < 2:
    print("Usage: python parse_ui2.py <ui_xml>")
    sys.exit(1)

with open(sys.argv[1], 'r', encoding='utf-8', errors='replace') as f:
    content = f.read()

root = ET.fromstring(content)
print(f"{'TEXT':<40} {'CLICK':<7} {'FOCUS':<7} {'BOUNDS'}")
print("-" * 100)
for node in root.iter():
    text = node.get('text', '')
    clickable = node.get('clickable', '')
    focusable = node.get('focusable', '')
    bounds = node.get('bounds', '')
    cls = node.get('class', '')
    if bounds == '[0,0][0,0]':
        continue
    if clickable == 'true' or (text and len(text) > 0 and 'android.view.View' not in cls):
        print(f"'{text}'<40 | click={clickable:<6} | focus={focusable:<6} | {bounds:<20} | {cls}")
