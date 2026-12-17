"""Print the centre of the first UI node whose content description is exactly a string.

Usage: python3 scripts/find_desc.py EXACT_DESC [N] DUMP_XML

N is 0-based and optional: the second surah row's play button is N=1.

An exact match is what a button needs: "تشغيل" is the row's play button, while the
top bar's label "لم يبدأ التشغيل" also contains the word and is not clickable.
"""
import sys
import xml.etree.ElementTree as ET


def main() -> int:
    if len(sys.argv) not in (3, 4):
        print("usage: find_desc.py EXACT_DESC DUMP_XML", file=sys.stderr)
        return 2
    needle = sys.argv[1]
    index = int(sys.argv[2]) if len(sys.argv) == 4 else 0
    path = sys.argv[-1]
    try:
        root = ET.parse(path).getroot()
    except Exception:
        return 1
    seen = 0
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
        if seen == index:
            print((x1 + x2) // 2, (y1 + y2) // 2)
            return 0
        seen += 1
    return 1


if __name__ == "__main__":
    sys.exit(main())
