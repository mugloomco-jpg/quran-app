#!/usr/bin/env python3
"""Writes the book's headers, its ayah numbers and its surah openings out as text.

    python3 tools/dump_review.py [outdir]

headers.txt   page, the surah the page's header names, its juz', the ayahs printed on it
openings.txt  the 114 surah openings: surah, name, page, whether a basmala is drawn
"""
import json
import os
import sys


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else 'build/review'
    os.makedirs(out, exist_ok=True)
    pages = json.load(open('app/src/main/assets/quran/pages.json', encoding='utf-8'))['pages']
    quran = json.load(open('app/src/main/assets/quran/quran.json', encoding='utf-8'))['surahs']
    names = {s['number']: s['name'] for s in quran}
    juz = {}
    for s in quran:
        for a in s['ayahs']:
            juz[(s['number'], a['n'])] = a['j']

    headers = ['page\theader surah\tjuz\tayahs on the page']
    openings = []
    opening_rows = ['surah\tsurah name\tpage\tbasmala drawn']
    seen_openings = set()
    for pg in pages:
        n = pg['p']
        markers = []
        for line in pg['l']:
            for tok in line:
                if isinstance(tok, str) and tok.startswith('#'):
                    s, a = tok[1:].split(':')
                    markers.append((int(s), int(a)))
        if not markers:
            headers.append(f'{n}\t-\t-\t-')
            continue
        header_surah = markers[0][0]
        headers.append(
            f"{n}\t{names.get(header_surah, header_surah)}\t{juz.get(markers[0], '')}\t"
            + ' '.join(f'{s}:{a}' for s, a in markers)
        )
        # a surah opening: an ayah 1 whose surah has not been seen yet
        for s, a in markers:
            if a == 1 and s not in seen_openings:
                seen_openings.add(s)
                drawn = s != 9 and n != 1   # At-Tawbah has none; page 1 prints it as ayah 1
                opening_rows.append(f'{s}\t{names.get(s, "")}\t{n}\t{drawn}')

    open(os.path.join(out, 'headers.txt'), 'w', encoding='utf-8').write('\n'.join(headers) + '\n')
    open(os.path.join(out, 'openings.txt'), 'w', encoding='utf-8').write('\n'.join(opening_rows) + '\n')
    print(f'{len(headers) - 1} pages, {len(opening_rows) - 1} openings -> {out}')


if __name__ == '__main__':
    main()
