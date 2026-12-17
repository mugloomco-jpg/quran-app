"""Print the centre of the Nth UI node whose text or content description contains a needle.

Usage: python3 scripts/find_nth.py NEEDLE N DUMP_XML
N is 0-based. Prints "x y" and exits 0 on a hit; exits 1 when there is no such node.
"""
import sys
import xml.etree.ElementTree as ET


def main() -> int:
    if len(sys.argv) != 4:
        print("usage: find_nth.py NEEDLE N DUMP_XML", file=sys.stderr)
        return 2
    needle, index, path = sys.argv[1], int(sys.argv[2]), sys.argv[3]
    try:
        root = ET.parse(path).getroot()
    except Exception:
        return 1
    seen = 0
    for node in root.iter("node"):
        label = (node.get("text") or "") + " " + (node.get("content-desc") or "")
        if needle not in label:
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
