#!/usr/bin/env python3
"""
Looks for broken sentences in the texts of the game (development time only):

    python3 -I scripts/qa/text_lint.py native-android/app/build/page-texts.txt [examples per check]

Input: one text a line, "where<TAB>text" (a line break inside a text is written as ⏎). `LinkAuditTest` (UEM_LINKS=1) writes
every text its pages show to app/build/page-texts.txt, `LinkWordsProbe` (UEM_WORDS=<save folder>) every news item, message
and post of a career to app/build/career-texts.txt. Prints what looks wrong: values that were not filled in, doubled words
or punctuation, "1 games", "4 of 2 games", "0.0–0.0", ids where a name belongs. Real names may be odd: read the examples.
"""
import collections
import re
import sys

NOUNS = "days years games weeks wins losses titles seasons months players points kills maps times goals teams places deaths assists events stars trophies leagues clubs finals sessions rounds appearances matches bans picks countries"
CHECKS = [
    ("not filled in", r"\bnull\b|undefined|\bNaN\b|\{\w*\}|\$\{|%[sdf]\b|kotlin\.|dev\.uem|@[0-9a-f]{6,}"),
    ("double space", r"\S  +\S"),
    ("space before punctuation", r"\w ([,;:!?]|\.(?=\s|$))"),
    ("empty brackets", r"\(\s*\)|\[\s*\]|\(\s*[,·;]|[,·;]\s*\)"),
    ("double punctuation", r",\s*,|;\s*;|:\s*:|·\s*·|,\s*\.(?!\d)|:\s*\.|;\s*\.|—\s*—"),
    ("ends open", r"(,|·|;|—|\b(and|or|the|of|to|with|for|by|in|at|a|an))\s*$"),
    ("starts with punctuation", r"^\s*[,.;:)](?!\d)"),
    ("doubled word", r"\b([A-Za-z]{2,}) \1\b"),
    ("one of many", r"(?<![\d.,–:/-])(?<!\w )\b1 (" + "|".join(NOUNS.split()) + r")\b|(?<=[a-z·+] )1 (" + "|".join(NOUNS.split()) + r")\b"),
    ("ordinals", r"\b(\d*[02-9])?1th\b|\b(\d*[02-9])?2th\b|\b(\d*[02-9])?3th\b|\b\d*1[123](st|nd|rd)\b"),
    ("ids", r"\b(wildrift|dota2|cs2|mlbb|hok|valorant)\b|\b[a-z]+[-_][a-z]+[-_][a-z]+\b(?=:|$)"),
    ("minus nothing", r"(?<![\w.])-0(\.0+)?\b(?!\d)|\+-|-\+"),
]


def main():
    path = sys.argv[1]
    top = int(sys.argv[2]) if len(sys.argv) > 2 else 8
    rows = [line.rstrip("\n").split("\t", 1) for line in open(path, encoding="utf-8")]
    rows = [r for r in rows if len(r) == 2]
    print(f"{len(rows)} texts")
    for name, rx in CHECKS:
        rx = re.compile(rx)
        seen, example = collections.Counter(), {}
        for where, text in rows:
            for line in text.split("⏎"):
                for m in rx.finditer(line):
                    key = re.sub(r"\d+", "#", m.group(0).lower())[:30]
                    seen[key] += 1
                    example.setdefault(key, f"{where}: {line[max(0, m.start() - 50):m.end() + 50]}")
        print(f"== {name}: {sum(seen.values())}")
        for key, n in seen.most_common(top):
            print(f"   {n:5d}  {key!r}  {example[key]}")
    more = [(w, l[max(0, m.start() - 50):m.end() + 50]) for w, t in rows for l in t.split("⏎")
            for m in re.finditer(r"(?<![\d.,:–-])(\d+) of (?:the |their |its )?(\d+)(?![\d.,]*\d)", l) if int(m.group(1)) > int(m.group(2)) and not 1900 < int(m.group(2)) < 2100]
    print("== more than all (\"4 of 2 games\"):", len(more))
    for w, l in more[:top]:
        print(f"          {w}: {l}")
    print("== brackets that do not close:", end=" ")
    odd = [(w, l) for w, t in rows for l in t.split("⏎") if l.count("(") != l.count(")")]
    print(len(odd))
    for w, l in odd[:top]:
        print(f"          {w}: {l[:120]}")


main()
