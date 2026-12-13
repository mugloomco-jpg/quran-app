#!/usr/bin/env python3
"""
Checks the bundled Quran text against the canonical Tanzil Uthmani file.

Usage:  python3 tools/verify_quran_text.py [path-to-tanzil-uthmani.txt]

With no path it downloads the file from tanzil.net. It prints, as numbers:
how many ayat are compared, how many are identical, how many differ only by the
basmala prefix that the app prints separately, and how many differ for any other
reason. Anything in the last number is a defect.
"""
import json, re, sys, urllib.request

TANZIL = ("https://tanzil.net/pub/download/index.php"
          "?quranType=uthmani&outType=txt-2&agree=true")
DIAC = re.compile('[\u0610-\u061A\u064B-\u065F\u06D6-\u06DC\u06DF-\u06E8\u06EA-\u06ED\u08D3-\u08FF\uFEFF]')


def norm(t):
    t = DIAC.sub('', t).replace('\u0670', '').replace('\u0621', '')
    for a, b in (('\u0623', '\u0627'), ('\u0625', '\u0627'), ('\u0622', '\u0627'),
                 ('\u0671', '\u0627'), ('\u0649', '\u064A'), ('\u0626', '\u064A'),
                 ('\u0624', '\u0648'), ('\u0629', '\u0647'), ('\u0640', '')):
        t = t.replace(a, b)
    return re.sub(r'\s+', ' ', t).strip()


def load_canonical(path):
    if not path:
        path = '/tmp/tanzil-uthmani.txt'
        urllib.request.urlretrieve(TANZIL, path)
    canon = {}
    for line in open(path, encoding='utf-8'):
        line = line.rstrip('\n')
        if not line or line.startswith('#'):
            continue
        parts = line.split('|', 2)
        if len(parts) == 3:
            canon[(int(parts[0]), int(parts[1]))] = parts[2]
    return canon


def main():
    canon = load_canonical(sys.argv[1] if len(sys.argv) > 1 else None)
    bundle = json.load(open('app/src/main/assets/quran/quran.json', encoding='utf-8'))
    mine = {}
    for s in bundle['surahs']:
        for a in s['ayahs']:
            mine[(s['number'], a['n'])] = a['t']

    basmala = norm(canon[(1, 1)])
    identical = basmala_only = other = 0
    defects = []
    for key, text in sorted(mine.items()):
        expected = canon.get(key)
        if expected is None:
            defects.append((key, 'not in the canonical file'))
            other += 1
            continue
        if text == expected:
            identical += 1
            continue
        words = expected.split(' ')
        without = ' '.join(words[4:])
        if key[1] == 1 and key[0] != 1 and norm(' '.join(words[:4])) == basmala and text == without:
            basmala_only += 1
        else:
            other += 1
            defects.append((key, expected[:40] + ' | ' + text[:40]))

    missing = sorted(set(canon) - set(mine))
    print(f'ayat in the canonical file : {len(canon)}')
    print(f'ayat in the bundle        : {len(mine)}')
    print(f'missing from the bundle   : {len(missing)}')
    print(f'identical                 : {identical}')
    print(f'differ only by the basmala prefix the app prints separately : {basmala_only}')
    print(f'differ for any other reason : {other}')
    for key, detail in defects[:10]:
        print('   defect', key, detail)
    return 1 if (other or missing) else 0


if __name__ == '__main__':
    sys.exit(main())
