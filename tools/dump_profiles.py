import json
import html
import re
from pathlib import Path

s = Path(__file__).resolve().parent / "profiles.xml"
m = re.search(r'<string name="profiles">(.*)</string>', s.read_text(encoding="utf-8"), re.S)
data = json.loads(html.unescape(m.group(1)))
for p in data:
    print("PROFILE", p["name"], "landscape=", p["landscape"])
    for c in p["components"]:
        print(
            "  ",
            c["kind"],
            repr(c["label"]),
            "cmd=", repr(c.get("cmd")),
            "long=", repr(c.get("cmdLong")),
            "x=", round(c["x"], 3),
            "y=", round(c["y"], 3),
            "size=", c["size"],
        )
