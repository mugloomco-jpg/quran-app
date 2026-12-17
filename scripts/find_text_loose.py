"""Print the centre of the first UI node whose text matches, ignoring diacritics.

Usage: python3 scripts/find_text_loose.py NEEDLE DUMP_XML

The surah index prints the name with its tashkeel ("سُورَةُ الأَنْفَالِ"), so an exact
match on "الأنفال" finds nothing. This compares the two with the marks, the dagger alef
and the tatweel removed, and takes the first node that matches either its text or its
content description.
"""
import re
import sys
import xml.etree.ElementTree as ET

MARKS = re.compile('[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640]')


def bare(text: str) -> str:
    return MARKS.sub('', text or '')


def main() -> int:
    if len(sys.argv) != 3:
        print("usage: find_text_loose.py NEEDLE DUMP_XML", file=sys.stderr)
        return 2
    needle = bare(sys.argv[1])
    try:
        root = ET.parse(sys.argv[2]).getroot()
    except Exception:
        return 1
    for node in root.iter("node"):
        for attr in ("text", "content-desc"):
            value = node.get(attr) or ""
            if needle and needle in bare(value):
                bounds = node.get("bounds") or ""
                numbers = [int(n) for n in re.findall(r'-?\d+', bounds)]
                if len(numbers) == 4:
                    x = (numbers[0] + numbers[2]) // 2
                    y = (numbers[1] + numbers[3]) // 2
                    print(f"{x} {y}")
                    return 0
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
