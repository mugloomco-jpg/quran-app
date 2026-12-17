"""Print the centre of the first UI node whose content description is exactly a string.

Usage: python3 scripts/find_desc.py EXACT_DESC DUMP_XML

An exact match is what a button needs: "تشغيل" is the row's play button, while the
top bar's label "لم يبدأ التشغيل" also contains the word and is not clickable.
"""
import sys
import xml.etree.ElementTree as ET


def main() -> int:
    if len(sys.argv) != 3:
        print("usage: find_desc.py EXACT_DESC DUMP_XML", file=sys.stderr)
        return 2
    needle, path = sys.argv[1], sys.argv[2]
    try:
        root = ET.parse(path).getroot()
    except Exception:
        return 1
    for node in root.iter("node"):
        if (node.get("content-desc") or "") != needle:
            continue
        bounds = node.get("bounds") or ""
        try:
            first, second = bounds.split("][")
            x1, y1 = (int(v) for v in first.strip("[]").split(","))
            x2, y2 = (int(v) for v in second.strip("[]").split(","))
        except Exception:
            continue
        print((x1 + x2) // 2, (y1 + y2) // 2)
        return 0
    return 1


if __name__ == "__main__":
    sys.exit(main())
