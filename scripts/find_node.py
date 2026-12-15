"""Print the centre of the first UI node whose text or content description contains a needle.

Usage: python3 scripts/find_node.py NEEDLE DUMP_XML
Prints "x y" and exits 0 on a hit; exits 1 when nothing matches.
"""
import sys
import xml.etree.ElementTree as ET


def main() -> int:
    if len(sys.argv) != 3:
        print("usage: find_node.py NEEDLE DUMP_XML", file=sys.stderr)
        return 2
    needle, path = sys.argv[1], sys.argv[2]
    try:
        root = ET.parse(path).getroot()
    except Exception:
        return 1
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
        print((x1 + x2) // 2, (y1 + y2) // 2)
        return 0
    return 1


if __name__ == "__main__":
    sys.exit(main())
